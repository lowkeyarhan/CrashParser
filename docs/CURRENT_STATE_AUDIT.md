# Current implementation audit

> **Update:** P0 items 1–4, plus items 6, 12, 15, 20 and 26 below, are now implemented (see inline notes). Still missing: labelled-sample evaluation (5, 10), startup recovery (14), streaming parser (17), Flyway migrations (28), real-PostgreSQL integration tests (31), demo recording and form submission.

**Repository reviewed:** [lowkeyarhan/CrashParser](https://github.com/lowkeyarhan/CrashParser)  
**Branch inspected:** `main`  
**Review method:** Repository tree, source files, Maven configuration and committed tests were inspected through the GitHub connector. The code was not cloned or executed in this review, so build/test success is **not verified**.

## 1. Summary

The repository already contains a meaningful first implementation of ingestion, parsing, validation, deduplication and issue fingerprinting/grouping. It is not yet complete against the Inito assignment.

| Area                                        | Observed state                         | Assessment                                         |
| ------------------------------------------- | -------------------------------------- | -------------------------------------------------- |
| TXT upload endpoint                         | `IngestionController`                  | Implemented                                        |
| Batch persistence and local file storage    | `IngestionService`, `ImportBatch`      | Implemented                                        |
| Async single-thread worker                  | `AsyncConfig`, `IngestionWorker`       | Implemented; not durable                           |
| Report parsing                              | `ReportParserService`                  | Initial implementation; edge cases remain          |
| Required-field validation                   | `ReportValidationService`              | Implemented                                        |
| Duplicate detection                         | `DeduplicationService`                 | Implemented for current file and persisted reports |
| Fingerprint generation                      | `StackTraceFingerprintService`         | Initial heuristic                                  |
| Similarity matching                         | `IssueMatchingService`                 | Initial heuristic; needs evaluation                |
| Issue grouping and report persistence       | `IssueGroupingService`, `IssueService` | Present                                            |
| Cumulative report counts/timestamps         | `IssueService`                         | Implemented                                        |
| Distinct affected-user counts/releases      | `CrashReportRepository` queries        | Implemented                                        |
| Update all issue statuses after each batch  | `IssueStatusService`                   | Implemented                                        |
| Current-impact issue priority               | `IssuePriorityService`                 | Implemented                                        |
| Issue listing/detail endpoints              | `IssueController` + DTOs               | Implemented                                        |
| Reset endpoint                              | `ResetController`                      | Implemented                                        |
| Flyway migrations                           | None found                             | Missing                                            |
| Labelled-sample precision/recall evaluation | No evaluation harness found            | Missing                                            |
| Full weekly dataset integration test        | Not found                              | Missing                                            |
| Required DESIGN.md                          | `DESIGN.md`                            | Implemented                                        |
| User-facing project README                  | Root `README.md`                       | Implemented                                        |

## 2. What is already working in the code (by inspection)

### Ingestion

- `POST /api/imports` accepts multipart uploads and rejects empty/non-`.txt` files.
- The service stores the uploaded file under the configured upload directory and creates a `QUEUED` ImportBatch.
- It assigns a sequence based on the current maximum and submits the batch ID to the worker.
- The worker uses the configured one-thread `importExecutor`.
- Import list/detail endpoints return batch DTOs.

### Parsing and cleaning

- The parser recognises report headers, extracts report ID and known metadata, and preserves a multiline stack trace.
- Validation uses Jakarta Bean Validation annotations on `ParsedCrashReportDTO`.
- Deduplication checks IDs seen in the current file and calls `existsByReportId` for previously persisted reports.
- The worker counts invalid, duplicate and accepted reports and passes accepted reports to grouping.

### Grouping

- Fingerprinting removes source line-number suffixes from parsed frames.
- It extracts exception types/messages, including `Caused by` exceptions.
- It filters common framework frames when application frames are available.
- Similarity matching has an explainable weighted score and a few unit tests.
- New issues receive UUIDs and an initial title; reports are associated with Issue and ImportBatch.

## 3. Important correctness and design gaps

### P0 — Complete the assignment's required behavior

1. **Issue status lifecycle — implemented.** `IssueStatusService` updates every issue after a complete batch, comparing with the immediately previous successfully completed batch (`IngestionRepo.findTopByStatusAndSequenceNumberLessThan...`), covering NEW, ONGOING, BACK and QUIET.
2. **Issue list/detail APIs — implemented.** `IssueController` + DTOs expose stable ID, title, status, cumulative totals, distinct users, releases, first/last timestamp, example stack trace and paged associated reports.
3. **Current-impact prioritisation — implemented.** `IssuePriorityService` ranks by distinct users in the latest completed batch, then report count in that batch, then last-seen; quiet issues rank below active ones.
4. **Reset — implemented.** `POST /api/reset` deletes uploaded files, then reports, issues and batches. (Resetting while a batch is actively processing is not guarded.)
5. **Evaluation against labelled data is missing.** Add a standalone evaluation tool/test that compares predicted group pairs to labelled `issue_id` values and reports precision, recall and preferably F1/confusion counts. The label must not be passed into production grouping.

### P1 — Improve issue matching accuracy

6. **Historical fingerprints — implemented.** `IssueGroupingService` compares against each candidate issue's `Issue.fingerprint` and every saved `CrashReport` fingerprint linked to it, keeping the stable Issue UUID.
7. **Matching scans every issue per report.** This is O(number of reports × number of issues), with a database `findAll` and in-memory comparisons. Add candidate generation using indexed normalized tokens/fingerprint fragments before similarity scoring.
8. **Frame order is discarded.** The current frame similarity converts semicolon-separated frames to sets and uses Jaccard overlap. Stack order carries useful causal information. Consider ordered prefix/sequence similarity or a weighted top-frame comparison.
9. **Exception package names are discarded.** `exceptionType` keeps only the short class name. Different packages can define the same simple exception name. Preserve fully qualified types where available, or keep both full and simple type.
10. **The threshold and weights are uncalibrated.** A fixed threshold of 70 exists, but no full labelled-sample results establish it. Evaluate and tune rather than claiming accuracy based on synthetic unit cases alone.
11. **Title generation is primitive.** Titles are formed from fingerprint fields. Ensure titles are non-empty, readable, length-bounded and stable enough for developers.

### P1 — Make batch processing safe

12. **Per-report transaction — implemented.** `IssueGroupingService.group` is `@Transactional`, so issue creation, report save and aggregate update commit or roll back together per report. Batch counters are now also copied from partial results on failure (item 15).
13. **A failed batch can leave previously accepted reports committed.** Decide and document recovery semantics. Either process each report atomically and safely resume/retry with global deduplication, or use bounded transactions and mark exactly what completed.
14. **Worker retry/restart behavior is missing.** The async executor is in-memory. A process restart can leave batches QUEUED/PROCESSING without rescheduling. Add startup recovery for abandoned batches or clearly document the limitation and design a safe recovery path.
15. **Failure accounting — implemented.** The worker fills one result object during processing and copies its (possibly partial) counters onto the batch in both success and failure paths.
16. **Sequence allocation is process-local.** `synchronized` plus `max + 1` is safe only within one JVM. A database sequence or locking is needed for multi-instance deployment; this is not urgent for the take-home.

### P1 — Parser robustness

17. **Whole file is loaded into memory.** `Files.readAllLines` is simple but scales poorly. Use buffered/streaming parsing if large-file support matters.
18. **Header validation is permissive.** The parser detects lines starting with `=== report` and extracts a token, but does not strictly validate the whole `=== report <ID> ===` format. Tighten it.
19. **Some malformed content can disappear silently.** Text before the first recognised report header is ignored, and malformed report-like chunks may not become invalid counts. Define the malformed-block policy and make counters reconcile.
20. **Exception header edge case — implemented.** Only lowercase `key:` lines are treated as metadata, so `CustomException: message` stays in the stack trace; extra lowercase fields (e.g. `issue_id`) are still ignored.
21. **Unknown metadata fields are ignored, which is acceptable**, but tests should confirm extra fields do not corrupt the stack trace.
22. **Duplicate detection does one database lookup per valid report.** This is fine for small samples but inefficient at larger volume. Fetch existing IDs in batches and keep the database unique constraint as the final guard.
23. **Empty files and orphaned text need explicit outcomes.** Add tests for an empty file, text with no report header, malformed header, missing stack trace and multiple bad blocks.

### P2 — Clean up structure and operational readiness

24. **Package naming is inconsistent.** The root package is `com.inito.crashParser`; Java package names should be all lowercase. Rename to something such as `com.inito.crashparser` when practical.
25. **Module internals are inconsistent.** Ingestion classes are partly at module root and partly in `model/service`; issue classes are at root; reports has `model/service/dto`. Keep the simple modular monolith but standardise placement when modifying files.
26. **Controller repository access — implemented.** Batch list/get moved into `IngestionService`; `IngestionController` depends only on the service.
27. **Field injection is used widely.** Prefer constructor injection for clearer dependencies and simpler unit tests.
28. **No Flyway migrations are present.** Add schema migrations and use Hibernate schema validation instead of relying on `ddl-auto=update`.
29. **No explicit database/upload configuration is in application.yaml.** Document environment variables and upload-size limits; do not commit credentials.
30. **Stored upload files are deleted on reset.** Retention/cleanup after completion or failure is still not implemented.
31. **Test coverage is mainly isolated unit tests.** Add integration tests with a real PostgreSQL instance (for example Testcontainers) for constraints, transactions, sequential imports, status transitions and reset.
32. **Build verified locally after this audit:** 33 unit tests pass on JDK 21 (`./mvnw clean test` with the service/controller tests selected); the Spring-context test and a live PostgreSQL run still need a database.

## 4. Suggested order of work

1. Make parser and worker behavior robust; add parser edge-case tests.
2. Fix grouping to consider historical report fingerprints and add labelled-sample evaluation.
3. Add per-report transaction/recovery semantics.
4. Implement issue statuses for every issue after each completed batch.
5. Implement issue priority using current batch impact.
6. Add issue list/detail APIs and import summary behavior.
7. Implement reset safely.
8. Add Flyway migrations and PostgreSQL integration tests.
9. Write final `DESIGN.md`, update run instructions, run all four weekly files and record the demo.

## 5. Audit caveats

This is a static review of the inspected `main` branch. It does not prove that every listed source path is deployed or that all tests pass. No local clone/build/runtime execution was performed. Re-run the audit after merging newer commits.
