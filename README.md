# Inito Crash Report Categoriser — Agent Handoff

> **Purpose of this document:** Give an AI coding agent enough context to implement the Inito take-home assignment without having to reconstruct decisions from the chat.

## 1. Assignment at a glance

Inito has asked us to build a program that reads weekly mobile-app crash/error report files, groups reports that come from the same underlying bug, tracks those bugs across weekly imports, and ranks the issues by impact.

This is **not** an app that generates crashes and it is not a crash-reporting SDK. It is a small crash analytics / issue-tracking system, conceptually similar to a simplified Crashlytics issue dashboard.

- **Official assignment:** https://github.com/Inito-Team/hiring-assignments/blob/main/crash-report-categoriser/README.md
- **Submission form:** https://forms.gle/PbDkSX23V1nXdjKd8
- **Email received:** 18 December 2026
- **Deadline stated in email:** 20 December 2026 (Sunday)
- **Important:** Submission through the Google Form is mandatory. A completed GitHub repository that is not submitted through the form will not be considered.

Read the official assignment before implementation. This handoff summarises it and records the architecture agreed in the planning discussion; the official specification takes precedence if anything conflicts.

## 2. Input files

The assignment's `sample-data.zip` contains:

| File                  | What it contains                                  | How to use it                                                                     |
| --------------------- | ------------------------------------------------- | --------------------------------------------------------------------------------- |
| `reports-week1.txt`   | Week 1 report blocks                              | Import first                                                                      |
| `reports-week2.txt`   | Week 2 report blocks                              | Import second                                                                     |
| `reports-week3.txt`   | Week 3 report blocks                              | Import third                                                                      |
| `reports-week4.txt`   | Week 4 report blocks                              | Import fourth                                                                     |
| `labelled-sample.txt` | 500 week-1 reports with an extra `issue_id` label | Use to evaluate grouping accuracy; do not depend on labels in production grouping |

These are **plain-text `.txt` files**. Each file contains multiple report blocks. The solution must work with any file that follows the documented format, not just the supplied sample files. Do not hardcode filenames, report IDs, releases, stack traces, or expected issue groups.

### 2.1 Report format

A report looks broadly like this:

```text
=== report r_166d8905 ===
time: 2026-11-02T09:23:00Z
release: 4.1.0
user: u_93961
device: Pixel 8 (Android 15)
crashed: yes

java.lang.IllegalArgumentException: Cannot round NaN value.
    at kotlin.math.MathKt.roundToInt(MathJVM.kt:1166)
    at com.driftwood.journal.insights.MoodChart.drawAverage(MoodChart.kt:102)
    at com.driftwood.journal.insights.MoodChart.onDraw(MoodChart.kt:61)
```

A valid report must contain:

- Header: `=== report <ID> ===`
- `time`
- `release`
- `device`
- `crashed`
- A non-empty stack trace

Additional rules:

- `user` is optional and may be absent.
- `crashed: no` is valid. It means the app caught an error and continued running.
- A report ID already processed in the current file or any earlier file is a duplicate.
- Invalid and duplicate reports must not be added to any issue.
- Reports without a user ID contribute to report counts, but not affected-user counts.
- The parser must tolerate messy input and malformed blocks without crashing the whole application.
- Parse the timestamp as an ISO-8601 instant (the sample uses a UTC `Z` suffix).
- Ignore extra fields that are not part of the required format. The `issue_id` field in the labelled evaluation file is a label for evaluation, not a production grouping signal.

## 3. What the program must do

### 3.1 Ingest and clean

1. Accept a weekly `.txt` file.
2. Split it into individual report blocks.
3. Parse report metadata and the complete multiline stack trace.
4. Validate required fields.
5. Reject malformed reports as invalid.
6. Reject report IDs already present in the database as duplicates, including IDs from previous imports.

### 3.2 Group reports into issues

An **issue** represents one underlying bug. Many crash reports can belong to one issue.

This is the most important and difficult part of the assignment. Reports from the same bug may have:

- Different line numbers.
- Slightly different exception messages or changing values in messages.
- Renamed or moved classes/methods.
- Different stack traces because code changed between releases.
- An underlying exception wrapped by another exception.

Do not group by exact stack-trace string equality. Build a normalisation/fingerprinting and matching approach that can match related reports while keeping different bugs separate. Every accepted report must be assigned to exactly one issue. If no suitable existing issue matches, create a new issue with a new stable ID.

A useful starting approach is to extract and normalise the exception type/message and ordered application stack frames, remove volatile line-number information, and then use a documented similarity score for non-exact matches. Treat framework/runtime frames carefully; do not remove so much information that unrelated bugs collapse together. The final algorithm is an implementation decision and must be backed by tests against `labelled-sample.txt`.

**Important model decision:** Store a normalised `fingerprint` on each `CrashReport`, not just one fingerprint on `Issue`. One issue may have several different report signatures across releases. The grouping engine can compare an incoming report with the known signatures associated with candidate issues.

### 3.3 Maintain issue history across imports

State must survive successive file imports in the same application session. Since we are using PostgreSQL, the implementation should also naturally persist state across application restarts.

After each weekly file is processed, update the status of **every** known issue:

| Status    | Exact meaning                                                                                          |
| --------- | ------------------------------------------------------------------------------------------------------ |
| `NEW`     | Has accepted reports in the current file and had no reports in an earlier file                         |
| `ONGOING` | Has accepted reports in both the current file and the immediately previous successfully processed file |
| `BACK`    | Has accepted reports in the current file and an earlier file, but not in the immediately previous file |
| `QUIET`   | Had reports in an earlier file but has no accepted reports in the current file                         |

`QUIET` does not mean fixed/resolved/closed. It only means the latest imported file had no accepted reports for that issue.

Import weekly files in chronological order. Process imports sequentially so Week 2 cannot update issue state before Week 1 finishes. The status service should compare an issue's `lastSeenBatchSequence` with the sequence number of the **previous successfully completed import batch**. Do not assume that the previous successful sequence is always `currentSequence - 1`, because a failed import may create a gap.

### 3.4 Display issues and their details

After every import, show issues ordered by importance. The issue list must include:

- Stable issue ID that never changes once created.
- Meaningful developer-readable title.
- Current status.
- Cumulative total report count.
- Cumulative distinct affected-user count.
- First and last report timestamps.
- Affected releases.
- An example stack trace.
- A way to inspect all reports belonging to the issue.

Issue-level counts, releases and timestamps are cumulative across all processed files. Status reflects the latest processed file.

For affected users, count distinct non-null user IDs per issue. A report with no user ID increments report count only.

Affected releases and example stack trace can be derived from the associated `CrashReport` records; do not store redundant copies unless there is a clear performance reason.

### 3.5 Prioritise issues

The specification says issues hurting the most people **right now** should rank first. Choose a deterministic, explainable priority calculation. A reasonable starting point is to rank using unique users affected in the latest imported file, then current-file report volume, with recency as a tie-breaker. Keep lifetime counts visible separately. Quiet issues should not outrank currently active high-impact issues merely because they accumulated many reports historically.

The exact formula is a design choice. Document it in `DESIGN.md` and test it.

### 3.6 Show an import summary and support reset

For each imported file, show:

- Number of reports added to issues.
- Number of duplicate reports.
- Number of invalid reports.

Provide a reset operation that clears the application's imported state so the evaluator can start again with their own datasets.

## 4. Evaluation and required submission

The evaluator will follow the README to run the app on the supplied weekly files. After reset, they will run it on internal datasets from other apps. The program must process every compatible input file without crashing.

Evaluation criteria, in descending order of weight:

1. Grouping accuracy: same underlying issue together; different issues kept separate.
2. Stable issue identity and correct lifecycle/status transitions.
3. Completeness and correctness of required output.
4. Prioritisation.
5. Quality of decisions and evidence in `DESIGN.md`.
6. Tests that substantiate the implementation's claims.
7. Code quality and readability.

The public GitHub repository must contain:

- Complete source code and tests.
- `README.md` with install/build/run instructions, OS used, AI-tool usage and assumptions.
- `DESIGN.md`, maximum two pages, answering:
  1. How does the program decide two reports are from the same issue? What was chosen/rejected and why? What evidence supports it?
  2. How is issue impact/importance measured? What was chosen/rejected and why?
  3. How does issue identity survive moved or renamed code across releases?
  4. What breaks first if report volume grows 1,000x?
- A short screen recording (a few minutes) showing at least two weekly imports in sequence, issue statuses after each import, and details of one issue.

Submit the public repository URL using the Google Form linked above.

## 5. Agreed technology and architecture

### 5.1 Stack

- Java 21.
- Spring Boot, Maven.
- Spring Web for REST APIs and multipart upload.
- Spring Data JPA / Hibernate.
- PostgreSQL.
- Bean Validation.
- Flyway for database migrations.
- Spring Boot Starter Test for tests.
- Optional: DevTools, Actuator, Lombok. The model code in this handoff does **not** require Lombok.
- Optional frontend: a small React dashboard. The assignment allows a CLI, web app, mobile app or another interface. Prioritise backend correctness and grouping accuracy over UI polish.

### 5.2 Keep it a simple modular monolith

One Spring Boot application, one PostgreSQL database, one deployable unit. Do not split this into microservices.

Use simple feature-based packages. Avoid extra layers, factories, interfaces or abstractions unless the implementation genuinely needs them.

```text
com.inito.crashcategorizer/
│
├── ingestion/
│   ├── ImportController.java
│   ├── ImportService.java
│   ├── ImportWorker.java
│   ├── ImportBatch.java
│   ├── ImportBatchRepository.java
│   ├── ImportStatus.java
│   └── dto/
│
├── reports/
│   ├── CrashReport.java
│   ├── CrashReportRepository.java
│   ├── ReportParser.java
│   ├── ReportValidator.java
│   ├── DeduplicationService.java
│   └── dto/
│
├── issues/
│   ├── IssueController.java
│   ├── Issue.java
│   ├── IssueRepository.java
│   ├── IssueStatus.java
│   ├── IssueService.java
│   ├── IssueGroupingService.java
│   ├── IssueStatusService.java
│   ├── IssuePriorityService.java
│   └── dto/
│
├── config/
│   └── AsyncConfig.java
│
├── exception/
│   └── GlobalExceptionHandler.java
│
└── CrashCategorizerApplication.java
```

Keep DTOs inside the feature that owns them. Do not return JPA entities directly from controllers. Use DTOs for API responses.

### 5.3 Asynchronous ingestion, without extra infrastructure

We discussed BullMQ, but BullMQ is a Node.js/Redis job queue and is not the natural choice for this Spring Boot application. RabbitMQ/Kafka/Redis would add infrastructure that the assignment does not require.

Use Spring's async execution with a dedicated **single-thread** `ThreadPoolTaskExecutor` initially:

1. The upload endpoint saves the uploaded file to a configured local upload directory.
2. Create and persist an `ImportBatch` with status `QUEUED`, a sequence number and the saved file path.
3. Submit the batch ID to a background `ImportWorker` using `@Async("importExecutor")`.
4. The worker processes one batch at a time in queue order.
5. Update the batch to `PROCESSING`, then `COMPLETED` or `FAILED` and store the counts/error.
6. Frontend polls the batch endpoint to show progress/results.

Do not pass a `MultipartFile` object to the background thread. Save it first and pass the persisted batch ID/file path. Keep the single worker because issue lifecycle depends on chronological weekly imports. A durable broker can be considered later only if there is a real need; it is not part of the initial scope.

## 6. Domain model agreed for the first implementation

The initial database has three entities:

### 6.1 `Issue`

Represents one underlying bug. Fields in the supplied code:

- `id`: UUID, stable public/internal issue identifier.
- `title`: readable issue title.
- `status`: `NEW`, `ONGOING`, `BACK`, `QUIET`.
- `totalReports`: cumulative number of accepted reports.
- `affectedUsers`: cumulative distinct user count (non-null user IDs only).
- `firstSeen`, `lastSeen`: earliest/latest report timestamps.
- `lastSeenBatchSequence`: sequence number of most recent batch containing the issue.
- `createdAt`, `updatedAt`.

The issue ID must never change after creation. Do not use a regenerated fingerprint as the issue ID.

### 6.2 `CrashReport`

Represents one accepted, non-duplicate report:

- `id`: internal UUID.
- `reportId`: external report ID from the file, globally unique.
- `issue`: many-to-one association to `Issue`.
- `importBatch`: many-to-one association to `ImportBatch`.
- `occurredAt`, `appRelease`, `userId`, `device`, `crashed`, `stackTrace`.
- `fingerprint`: normalised signature for this report, used by grouping.
- `createdAt`.

The database unique constraint on `reportId` is a final safety net for deduplication.

### 6.3 `ImportBatch`

Represents one uploaded weekly input file:

- `id`: UUID.
- `originalFilename`.
- `storedFilePath`: file saved on disk so the async worker can read it after the request returns.
- `sequenceNumber`: import order.
- `status`: `QUEUED`, `PROCESSING`, `COMPLETED`, `FAILED`.
- `totalReports`, `addedReports`, `duplicateReports`, `invalidReports`.
- `uploadedAt`, `processingStartedAt`, `completedAt`.
- `errorMessage` for failures.

`totalReports` means the number of report blocks found/considered in the input. The summary counts should reconcile as far as the parser can identify blocks: added + duplicate + invalid.

### 6.4 Why three entities?

- `Issue` is the grouped bug and its cumulative summary.
- `CrashReport` preserves every individual report and its link to the issue, which is required to inspect reports and derive releases/examples.
- `ImportBatch` records which file produced each report and stores per-file processing status and summary counts.

Relationship: one `Issue` has many `CrashReport` records; one `ImportBatch` has many `CrashReport` records.

The Java entities use a many-to-one relationship from `CrashReport` to `Issue` and `ImportBatch`. Do not add bidirectional report collections unless a real use case needs them. Query reports through `CrashReportRepository`.

## 7. Services and responsibilities

Keep service responsibilities clear, but do not create classes just to wrap one line of code.

| Component              | Responsibility                                                                                |
| ---------------------- | --------------------------------------------------------------------------------------------- |
| `ImportService`        | Accept upload, save file, create batch, enqueue worker, return batch ID                       |
| `ImportWorker`         | Run the batch asynchronously and orchestrate processing                                       |
| `ReportParser`         | Split the text file into blocks and parse fields/stack trace                                  |
| `ReportValidator`      | Enforce required fields and report validity                                                   |
| `DeduplicationService` | Check report IDs against all previously accepted reports                                      |
| `IssueGroupingService` | Compute report fingerprint, find a matching existing issue or create one, persist association |
| `IssueStatusService`   | After the full batch, update statuses for every issue                                         |
| `IssuePriorityService` | Compute deterministic ordering from current impact                                            |
| `IssueService`         | Read/list issue details and associated reports for API responses                              |

`ImportWorker` should call parser → validator → deduplication → grouping/persistence, then update statuses and finish the batch summary. Status must be recalculated after the whole file has been processed, not after every individual report.

## 8. Suggested API surface

The exact routes may be adjusted, but keep the API small:

| Method | Route                    | Purpose                                                         |
| ------ | ------------------------ | --------------------------------------------------------------- |
| `POST` | `/api/imports`           | Upload a weekly `.txt` file; return `202 Accepted` and batch ID |
| `GET`  | `/api/imports`           | List import history                                             |
| `GET`  | `/api/imports/{batchId}` | Get batch state and processing summary                          |
| `GET`  | `/api/issues`            | List issues ranked by priority; optionally filter by status     |
| `GET`  | `/api/issues/{issueId}`  | Issue details and its associated reports                        |
| `POST` | `/api/reset`             | Clear imported application state for a fresh evaluation run     |

Use response DTOs. For the issue list, include lifetime report/user counts and current-impact fields/priority score. For issue detail, include releases, timestamps, one example stack trace, and paginated or bounded access to all associated reports.

## 9. Processing workflow, end to end

For each file:

1. Save the uploaded file to disk and create an `ImportBatch` (`QUEUED`).
2. Background worker picks the batch in FIFO order and marks it `PROCESSING`.
3. Parse report blocks from the `.txt` file.
4. Mark malformed/incomplete blocks invalid.
5. For each valid block, check whether `reportId` has already been stored. If yes, count as duplicate and skip it.
6. For a new report, normalise its exception and stack trace and calculate a fingerprint.
7. Match it to an existing issue using exact fingerprint first and a carefully tested similarity strategy second. If no issue matches, create a new issue with a stable UUID and readable title.
8. Save the `CrashReport` with its issue and import batch.
9. Update the issue's cumulative report count, distinct user count, first/last timestamps.
10. Once all reports are handled, update every issue's status using the current batch and the previous successfully completed batch. Issues not seen in the current batch become `QUIET`.
11. Store the batch counts and mark it `COMPLETED`.
12. Refresh the dashboard/list API.

If a user ID is missing, save the report normally but do not increment affected users. If multiple reports for the same user belong to the same issue, count that user once for that issue.

## 10. Testing strategy

Tests are important because grouping accuracy dominates the grading.

Minimum test coverage:

- Parser handles multiple reports, multiline stack traces, optional user, `crashed: no`, missing required fields, malformed headers and extra fields.
- Validation rejects invalid reports without aborting the file.
- Duplicate detection works within the same file and across different files.
- Grouping merges known variants of the same bug and keeps known different bugs separate.
- Line-number changes do not automatically create a new issue.
- Stable issue IDs remain unchanged when later reports match an existing issue.
- Status transitions cover NEW → ONGOING → QUIET → BACK, plus issues that remain quiet.
- Reports without user IDs do not increase affected-user counts.
- Counts/releases/first-last timestamps remain cumulative across imports.
- Reset clears all state and allows the sample files to be replayed.
- A bad report or malformed file does not crash processing of the remaining valid reports/files.

Use `labelled-sample.txt` to calculate at least precision and recall (or an equivalent confusion matrix) for the grouping approach. Explain the evaluation method and known limitations in `DESIGN.md`. Do not read `issue_id` as an input to the production grouping algorithm.

## 11. Implementation order

Work in this order to avoid polishing a UI before the algorithm works:

1. Confirm Spring Boot/Maven project and PostgreSQL connection.
2. Add the three entities and two enums provided in this handoff; add Flyway migrations and repositories.
3. Implement parser and validator with unit tests using the supplied file format.
4. Implement global duplicate detection.
5. Implement fingerprinting and issue matching; evaluate against `labelled-sample.txt` and iterate.
6. Implement cumulative statistics and status lifecycle across Week 1 → Week 4.
7. Implement import batch tracking and sequential asynchronous worker.
8. Add REST endpoints and a minimal UI (or CLI if that is faster and clearer).
9. Implement reset, integration tests, README run instructions and `DESIGN.md`.
10. Record the required demo showing at least two consecutive weekly imports.

## 12. Important implementation guardrails

- Do not hardcode the supplied sample reports or their expected issue IDs.
- Do not use exact full-stack-trace equality as the only grouping rule.
- Do not regenerate an issue ID when new reports match it.
- Do not count missing user IDs as users.
- Do not treat `QUIET` as resolved/closed.
- Do not update statuses report-by-report; update them after the file finishes.
- Do not process weekly files concurrently or out of order.
- Do not return JPA entities directly from REST controllers.
- Do not introduce Kafka, RabbitMQ, Redis or BullMQ for the initial implementation.
- Do not spend disproportionate time on frontend styling; grouping accuracy and tests matter more.
- Document actual AI-tool usage honestly in the final project README, as Inito explicitly asks for it.

---

## 13. Provided model source files

The following Java files are included alongside this README:

```text
src/main/java/com/inito/crashcategorizer/
├── ingestion/
│   ├── ImportBatch.java
│   └── ImportStatus.java
├── reports/
│   └── CrashReport.java
└── issues/
    ├── Issue.java
    └── IssueStatus.java
```

They use standard Jakarta Persistence annotations and **do not require Lombok**. They assume Spring Boot 3+ (or a compatible newer version) with `jakarta.persistence` and a PostgreSQL database. Add Flyway migrations that match the entity table/column names and foreign keys.

A note about issue status: `Issue.markPresentInBatch(currentSequence, previousCompletedSequence)` takes the immediately preceding **successfully completed** batch sequence as an argument. This avoids assuming that sequence numbers are contiguous when a previous import failed.
