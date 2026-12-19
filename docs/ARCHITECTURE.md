# Architecture

One Spring Boot app + PostgreSQL, organised as a modular monolith: **ingestion** (upload, queue, background processing), **reports** (parse, validate, deduplicate), **issues** (fingerprint, group, rank).

**Flow:** upload → save + queue batch → worker → parse → validate → deduplicate → fingerprint/match → save report → update statuses → ranked APIs.

## `com.inito.crashParser/`

### `CrashParserApplication.java` — app entry point

- `main` — starts application

## `config/`

### `AsyncConfig.java` — background thread pool

- `importExecutor` — creates one-thread pool

### `OpenApiConfig.java` — Swagger UI info

- `crashParserOpenApi` — sets API title

## `modules/ingestion/`

### `IngestionController.java` — import HTTP endpoints

- `upload` — accepts `.txt`, returns 202
- `list` — returns batch list
- `get` — returns one batch

### `IngestionRepo.java` — batch database access

- `findMaxSequenceNumber` — highest sequence used
- `findAllByOrderBySequenceNumberDesc` — all batches, newest first
- `findTopByStatusOrderBySequenceNumberDesc` — latest batch by status
- `findTopByStatusAndSequenceNumberLessThanOrderBySequenceNumberDesc` — previous completed batch

### `ResetController.java` — reset HTTP endpoint

- `reset` — clears all state, 204

### `dto/ImportBatchResponse.java` — batch API response

- `ImportBatchResponse` — copies batch fields

### `model/ImportBatch.java` — uploaded file record

### `model/ImportStatus.java` — batch status values

### `service/IngestionService.java` — upload, listing, reset logic

- `upload` — stores file, queues batch
- `listBatches` — lists batches, newest first
- `getBatch` — finds one batch
- `reset` — deletes files and rows
- `deleteUploadedFiles` — clears upload folder
- `storeFile` — writes file to disk
- `createQueuedBatch` — saves QUEUED batch row
- `safeFileName` — strips folder path

### `service/IngestionWorker.java` — background batch processing

- `process` — runs batch, marks completed/failed
- `processReports` — parses, validates, deduplicates, groups

## `modules/reports/`

### `CrashReportRepository.java` — report database access

- `existsByReportId` — checks id exists
- `findByIssue_IdOrderByTimestampAsc` — issue reports, chronological
- `existsByIssue_IdAndImportBatch_SequenceNumber` — issue present in batch
- `countByIssue_IdAndImportBatch_SequenceNumber` — issue reports in batch
- `countDistinctUsersInBatch` — distinct users in batch
- `countDistinctUsersByIssueId` — distinct users overall
- `findDistinctReleasesByIssueId` — issue's affected releases
- `findByIssue_Id` — one page of reports

### `dto/ParsedCrashReportDTO.java` — one parsed report

### `dto/ReportProcessingResultDTO.java` — processing counts holder

### `model/CrashReport.java` — saved report record

### `service/DeduplicationService.java` — finds duplicate ids

- `isDuplicate` — checks current file, database

### `service/ReportParserService.java` — splits text reports

- `parse` — splits file into reports
- `finishReport` — attaches collected stack trace
- `extractReportId` — reads id from header
- `isFieldLine` — detects metadata lines
- `setField` — stores one field value

### `service/ReportValidationService.java` — checks required fields

- `isValid` — runs annotation checks

## `modules/issues/`

### `Issue.java` — one bug record

### `IssueController.java` — issue HTTP endpoints

- `list` — ranked issues, optional filter
- `get` — one issue detail

### `IssueRepository.java` — issue database access

- `findByFingerprint` — exact fingerprint lookup
- `findByStatus` — issues by status

### `IssueStatus.java` — issue status values

### `dto/CrashReportResponseDTO.java` — report API response

- `CrashReportResponseDTO` — copies report fields

### `dto/IssueDetailDTO.java` — issue detail response

- `IssueDetailDTO` — copies detail fields

### `dto/IssueResponseDTO.java` — issue list item

- `IssueResponseDTO` — copies issue fields

### `service/IssueGroupingService.java` — assigns reports to issues

- `group` — matches or creates issue
- `findMatchingIssue` — exact, then best similarity

### `service/IssueMatchingService.java` — scores fingerprint similarity

- `similarity` — scores fingerprints 0–100
- `isMatch` — score reaches 70
- `part` — gets fingerprint segment
- `exceptionsMatch` — shared exception check
- `messageSimilarity` — message word overlap
- `frameSimilarity` — frame overlap
- `overlapScore` — common divided by total
- `wordsOf` — splits into word set

### `service/IssuePriorityService.java` — ranks by current impact

- `currentBatchSequence` — latest completed sequence
- `sortByCurrentImpact` — sorts issues in place
- `comesFirst` — compares two issues

### `service/IssueService.java` — creates issues, queries issues

- `createIssue` — creates new issue
- `saveReport` — saves linked report
- `updateIssueAfterReport` — updates counts and times
- `listIssues` — ranked issues, optional filter
- `getIssueDetail` — detail with reports page
- `titleFor` — builds readable title
- `part` — gets fingerprint segment

### `service/IssueStatusService.java` — updates issue statuses

- `updateAllStatuses` — updates every issue
- `statusFor` — decides one status

### `service/StackTraceFingerprintService.java` — builds report fingerprints

- `fingerprintFor` — builds normalized fingerprint
- `extractFrame` — strips file and line
- `exceptionType` — simple exception name
- `exceptionMessage` — normalized message text
- `normalizeMessage` — lowercases, collapses numbers
- `isFrameworkFrame` — detects framework frames
- `join` — joins parts with separator

## Resources

### `application.yaml` — upload folder config

### `pom.xml` — build and dependencies
