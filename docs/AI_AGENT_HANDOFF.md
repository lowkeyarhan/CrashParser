# AI coding-agent handoff

## Mission

Continue the Inito Software Internship take-home project in this repository. Do not restart from scratch. Inspect the code first, preserve working behavior and implement the missing requirements in small, testable steps.

Repository: https://github.com/lowkeyarhan/CrashParser  
Backend directory: `server/`  
Official brief: https://github.com/Inito-Team/hiring-assignments/blob/main/crash-report-categoriser/README.md

## Explain the product in one sentence

CrashParser reads weekly text files containing mobile-app error reports, groups reports from the same underlying bug, tracks the bugs across weeks, and ranks the bugs affecting the most people.

For a child: It is like sorting thousands of notes saying “something broke” into folders, where each folder represents one real problem.

## Do not violate these assignment rules

- Input is plain-text `.txt`, with multiple report blocks per file.
- Required report fields: valid report header/ID, timestamp, release, device, crashed flag and non-empty stack trace.
- User ID is optional.
- `crashed: no` is valid.
- Invalid and duplicate reports must not be linked to issues.
- Duplicate IDs are global across accepted reports from all previous imports and the current file.
- Grouping is the most heavily weighted evaluation criterion.
- Same underlying bug can have changed line numbers/messages, renamed or moved code, and wrapped exceptions.
- Issue IDs must be stable.
- Update every issue's status after each whole batch.
- The previous batch for status purposes is the previous successfully completed import, not necessarily sequence minus one.
- `QUIET` does not mean fixed.
- Issue statistics are cumulative; status is current/latest batch.
- Rank issues by how many people are affected right now.
- Support reset.
- The labelled file's `issue_id` values are for evaluation only. Never use them in production grouping.
- Final README must explain setup, OS, AI usage and assumptions.
- `DESIGN.md` is limited to two pages and must answer the four design questions in the official brief.
- Demo must show at least two consecutive weekly imports, statuses and one issue's details.

## Existing code: keep and improve

The current main branch already contains:

- `modules/ingestion`: `IngestionController`, `IngestionService`, `IngestionWorker`, `IngestionRepo`, batch model/status and response DTO.
- `modules/reports`: parser, validator, deduplication, parsed-report/result DTOs, report entity and repository.
- `modules/issues`: issue model/status/repository, grouping service, matching service, issue service and fingerprint service.
- `config/AsyncConfig.java`: one-thread `importExecutor`.
- Unit tests for ingestion, parsing, validation, deduplication, fingerprinting, matching and grouping.

Read [CURRENT_STATE_AUDIT.md](CURRENT_STATE_AUDIT.md) before making changes. The static audit found important gaps and edge cases. The code was not built or run during that audit.

## Agreed architecture

Keep a simple modular monolith:
- One Spring Boot app.
- One PostgreSQL DB.
- Feature packages: ingestion, reports, issues.
- Keep DTOs near the module that owns them.
- No microservices, no Redis, BullMQ, Kafka or RabbitMQ for initial scope.
- Use the current single-thread Spring async worker to preserve batch ordering. Add restart recovery for persisted QUEUED/PROCESSING batches rather than assuming in-memory task submission is durable.

## Existing end-to-end path

`POST /api/imports → save file → create ImportBatch → @Async worker → parse → validate → deduplicate → IssueGroupingService → persist Issue and CrashReport`

Do not break working upload/list/get import behavior.

## Highest-priority problems to solve

### P0: Complete required behavior
1. Add issue status recalculation after the complete batch, for every issue.
2. Add issue list and issue detail APIs returning DTOs, not JPA entities.
3. Add priority ranking based on current-batch distinct users and report count; quiet issues must rank below currently active issues.
4. Add reset that safely handles batch state and deletes dependent rows/files.
5. Add an evaluation harness for `labelled-sample.txt` reporting precision, recall and F1/confusion counts. Keep labels out of production grouping.

### P1: Fix grouping quality
6. The current IssueGroupingService compares a report with each Issue's single `Issue.fingerprint`. But CrashReport also stores a fingerprint. Query historical report fingerprints and match against signatures already associated with an issue, while keeping the Issue UUID stable.
7. Avoid loading/scanning every issue for every report. Add candidate generation/indexes before detailed similarity.
8. Preserve useful frame order information; current Jaccard set similarity discards order.
9. Preserve fully qualified exception names if available; current code keeps only short names.
10. Tune weights and thresholds using labelled data. Add both false-positive and false-negative tests.

### P1: Reliability and parser robustness
11. Ensure issue save + report association + aggregate update are transactionally consistent per report or per safe chunk.
12. Define failed-batch recovery semantics. Do not silently leave partial state or counters at zero.
13. Add startup recovery for stale QUEUED/PROCESSING batches, or document a safe operational policy.
14. Improve parser: stream large files, strictly validate report headers, count malformed blocks, only recognise known metadata keys before stack trace, handle empty/orphan input, preserve exception header lines.
15. Batch-load existing report IDs to avoid one duplicate query per report.
16. Add PostgreSQL integration tests. Static/unit tests alone do not prove transactional import correctness.

### P2: Operational/documentation cleanup
17. Add Flyway migrations; use Hibernate schema validation after migration.
18. Move repository access out of controllers and use constructor injection.
19. Standardise inconsistent package names/subpackages without introducing unnecessary abstractions.
20. Add sensible upload size validation and upload-file retention/cleanup.
21. Run the full weekly dataset and record the required demo.

## Status algorithm to implement

Track issue's batch presence by associated CrashReport.importBatch.sequenceNumber (or reliable persisted batch membership).

For current successful batch C and immediately previous successfully completed batch P:

- If issue present in C and never in any earlier successful batch → NEW.
- If present in C and P → ONGOING.
- If present in C and any earlier batch but not P → BACK.
- If absent in C but present historically → QUIET.

Be careful: a failed sequence between two successful batches does not become P.

## Priority formula suggestion

Keep the formula simple and documented. A reasonable initial ordering:
1. Current-batch unique non-null users, descending.
2. Current-batch report count, descending.
3. Last current-batch report timestamp, descending.
4. Quiet issues last.

Lifetime totals remain visible, but current impact determines ranking.

## Transaction and processing guidance

A good initial strategy:
- Keep parsing/validation outside DB transactions.
- For each accepted report, perform issue match/create + CrashReport insert + issue aggregate update in one transaction boundary.
- Recalculate statuses after the entire batch.
- Persist batch summary and final status reliably.
- Make retry idempotent using unique report IDs and safe grouping.
- If whole-batch atomicity is chosen instead, explain the cost for large imports and ensure a failed batch cannot partially leak issue state.

## Required tests

- Parser: multiple blocks, multiline stack trace, optional user, crashed=no, extra field, malformed header, simple exception header, missing fields, empty/orphan file.
- Validation: every required field missing independently.
- Dedup: duplicate in same file, earlier file, invalid first occurrence followed by valid occurrence.
- Fingerprint: line number change, numeric message change, wrapped exception, renamed method, different root cause.
- Matching: same-label reports merge, different-label reports do not merge, historical alternate signature joins same issue.
- Lifecycle: NEW, ONGOING, QUIET, BACK, long quiet, failed-batch gap.
- Counts: missing user excluded, same user counted once, releases and first/last timestamps cumulative.
- Priority: currently high-impact issue beats historically large but quiet issue.
- Reset: state cleared; reimport sample files works.
- Integration: process Week 1 then Week 2 in order and inspect DB/results.

## Work style

- Make small commits with clear messages.
- Do not replace the architecture wholesale.
- Do not add dependencies without explaining why they are needed.
- Do not claim performance/accuracy without measurements.
- Do not use labelled issue IDs during normal processing.
- Run `./mvnw test` from `server/` after meaningful changes and report the actual result.
- If a test cannot run due to environment, say so rather than claiming it passed.
- Update README, DESIGN.md and docs when implementation decisions change.
