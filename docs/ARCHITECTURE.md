# Architecture and design trade-offs

## 1. Architecture choice: simple modular monolith

CrashParser is one Spring Boot application with one PostgreSQL database. It is organised by feature, not split into independently deployed services.

```text
com.inito.crashParser
├── modules/
│   ├── ingestion/     # Upload endpoint, ImportBatch, background worker
│   ├── reports/       # CrashReport, parsing, validation, deduplication
│   └── issues/        # Issue, fingerprinting, matching, lifecycle, ranking
├── config/            # Async executor and application configuration
└── exception/         # Shared API exception handling
```

The current repository uses this general structure, although some classes currently sit in inconsistent subpackages. Keep it simple; standardise package placement when touching those files rather than introducing many layers.

## 2. High-level components

| Component | Responsibility |
|---|---|
| Ingestion controller | Accept upload and expose batch status/history. |
| Ingestion service | Store file, create batch, allocate sequence and enqueue work. |
| Ingestion worker | Process one batch in the background. |
| Parser | Split text into report blocks and extract fields. |
| Validator | Reject invalid reports. |
| Deduplication service | Detect IDs accepted previously or earlier in the current file. |
| Fingerprint service | Normalize exception data and application frames. |
| Matching service | Compare an incoming report signature with known issue signatures. |
| Grouping service | Assign each accepted report to an issue or create a new issue. |
| Status service | Recalculate lifecycle after a complete batch. |
| Priority service | Rank issues by current impact. |
| Query/API layer | Return issue lists, issue details and import summaries. |

## 3. End-to-end data flow

```mermaid
flowchart TD
    A[Upload weekly TXT] --> B[Save file and create ImportBatch]
    B --> C[Single-thread background worker]
    C --> D[Parse report blocks]
    D --> E[Validate required fields]
    E -->|Invalid| I[Increment invalid count]
    E -->|Valid| F[Deduplicate report ID]
    F -->|Duplicate| J[Increment duplicate count]
    F -->|New report| G[Fingerprint and match issue]
    G -->|Match| H[Associate with existing issue]
    G -->|No match| K[Create stable issue ID]
    H --> L[Persist CrashReport]
    K --> L
    L --> M[Update cumulative issue statistics]
    I --> N[Finish batch summary]
    J --> N
    M --> N
    N --> O[Recalculate all issue statuses]
    O --> P[Mark batch completed]
    P --> Q[Issue APIs and dashboard]
```

The actual worker currently invokes grouping inside the valid-report loop. Status calculation and query APIs have not yet been implemented.

## 4. Data model

Three core entities:

### Issue
One underlying bug. It has a stable UUID, readable title, status, cumulative report count, first/last occurrence timestamps, and the latest batch sequence in which it was seen. The current entity stores one primary fingerprint.

### CrashReport
One individual accepted report. It contains the external report ID, timestamp, release, optional user ID, device, crashed flag, original stack trace, its normalized fingerprint, and foreign keys to Issue and ImportBatch.

### ImportBatch
One uploaded weekly file. It records filename, stored file path, sequence, processing status, timestamps, counters and any failure message.

Relationships:

- One Issue has many CrashReports.
- One ImportBatch has many CrashReports.
- Every accepted CrashReport belongs to one Issue and one ImportBatch.

Do not store redundant aggregates without a reason. Distinct affected users and releases can be queried from CrashReport rows. If performance later requires cached aggregates, update them transactionally and test reconciliation.

## 5. Asynchronous processing and ordering

The upload request should only save the file, create the batch and enqueue the batch ID. The worker reads the stored file path; do not pass a request-scoped `MultipartFile` to a background thread.

The current implementation uses Spring `@Async` with a one-thread `ThreadPoolTaskExecutor`. This is intentionally simpler than adding a broker. A single worker serializes jobs within one application process, which protects weekly lifecycle ordering.

**Trade-off:** This is not a durable queue. If the application stops while jobs are queued, in-memory tasks can be lost and batches can remain `QUEUED` or `PROCESSING`. A startup recovery routine should safely requeue or mark abandoned batches. A durable broker is a later option, not an assignment prerequisite.

Sequence allocation currently uses `max(sequenceNumber) + 1`. This is protected by a synchronized upload method only within one JVM. If multiple application instances are ever run, use a database sequence/locking strategy.

## 6. Grouping design

The first implementation creates a normalized fingerprint from:
- Exception type(s), including causes.
- Normalized exception message.
- Ordered application stack frames with source line numbers removed.

The matching service currently applies a weighted score:
- Exception-type overlap: 40 points.
- Message token Jaccard similarity: up to 20 points.
- Frame-set Jaccard similarity: up to 40 points.
- Match threshold: 70.

Exact fingerprints match immediately.

This is a useful baseline, not a proven production algorithm. Important limitations:
- Current issue lookup compares against only `Issue.fingerprint`, the first stored signature. Later report fingerprints are saved on CrashReport but are not searched as alternate signatures for the same issue.
- Every fuzzy lookup scans every issue. Cost grows roughly with reports × issues.
- Jaccard treats frame lists as sets, losing stack-frame order.
- Exception short names discard package names and can collide.
- Aggressive number normalization may merge messages whose numeric values are meaningful.
- The current algorithm has not yet been demonstrated against the full labelled sample.

Recommended improvement: compare an incoming signature with multiple historical CrashReport fingerprints belonging to candidate issues, while preserving the Issue UUID. Add candidate filtering so not every report scans every issue. Tune weights/threshold using precision and recall on the labelled sample, and include tests for both false merges and missed matches.

## 7. Lifecycle semantics

After the entire batch finishes, update every issue once:

- Present in current batch, never before → `NEW`.
- Present in current and previous successfully completed batch → `ONGOING`.
- Present now and in older batch(es), but not previous successful batch → `BACK`.
- Not present now, but present historically → `QUIET`.

Use the previous **successfully completed** batch, not simply sequence minus one. A failed import may leave a sequence gap. `QUIET` is not a resolved state.

## 8. Prioritisation

The requirement is “issues hurting the most people right now.” A simple explainable first version:

1. Rank by distinct user IDs in the latest successfully processed batch (descending).
2. Tie-break by report count in that batch (descending).
3. Tie-break by most recent report timestamp (descending).
4. Put quiet issues below issues with current reports.

Keep lifetime counts visible, but do not use lifetime count alone for “right now” ranking. Document the exact formula and test it.

## 9. Main trade-offs

| Decision | Why it fits this assignment | Cost / limitation |
|---|---|---|
| Modular monolith | Simple to run and review; clear feature ownership. | Less independent scaling than separate services, which is unnecessary here. |
| PostgreSQL | Durable state, unique constraints, indexed lookups and relational links. | Requires a local database setup. |
| Spring single-thread async executor | Keeps HTTP upload responsive and weekly imports ordered. | In-memory queue is not durable; only one batch runs at a time. |
| Text parser | Matches the provided input format directly. | Must be defensive about malformed blocks and large files. |
| Deterministic fingerprint + similarity | Explainable, testable and no model/API dependency. | Needs careful tuning; cannot always infer a renamed code path. |
| Store raw stack trace per report | Supports detail views and future reprocessing. | Uses more database storage. |
| Derive release/user aggregates from reports | Avoids stale duplicated counters. | Queries become more expensive as data grows. |

## 10. What happens at 1,000× volume?

Likely first bottlenecks in the current design:

1. **Memory:** `Files.readAllLines` loads the whole file; switch to streaming line-by-line parsing.
2. **Matching CPU:** scanning every issue for every report is expensive; use fingerprint/token indexes to narrow candidates.
3. **Database round trips:** one duplicate-existence query per report and per-report saves create many queries; batch lookups and carefully sized writes.
4. **Transaction scope:** protect each report's Issue + CrashReport write atomically; use controlled batch/chunk boundaries so a partial batch is recoverable.
5. **Single worker throughput:** one worker preserves order but limits throughput. Preserve ordering at the batch level if parallelism is introduced.
6. **Local file storage:** it is tied to one machine; use shared/object storage if deploying multiple instances.

Do not add distributed infrastructure until measurements show it is necessary.
