# Architecture

CrashParser is one Spring Boot app backed by PostgreSQL, organised as a modular monolith with three modules: **ingestion** (upload + background processing), **reports** (parse/validate/deduplicate) and **issues** (fingerprint, group, rank).

**Flow:** upload `.txt` → save file + create `QUEUED` batch → single-thread worker → parse → validate → deduplicate → fingerprint → match or create issue → save report → update statuses → serve ranked issue APIs.

## Files

| File | Purpose |
|---|---|
| `CrashParserApplication.java` | App entry point |
| `application.yaml` | Upload folder config |
| `pom.xml` | Build and dependencies |
| `config/AsyncConfig.java` | Background thread pool |
| `IngestionController.java` | Import HTTP endpoints |
| `ResetController.java` | Reset HTTP endpoint |
| `IngestionService.java` | Upload, listing, reset logic |
| `IngestionWorker.java` | Background batch processing |
| `IngestionRepo.java` | Batch database access |
| `ImportBatch.java` | Uploaded file record |
| `ImportStatus.java` | Batch status values |
| `ImportBatchResponse.java` | Batch API response |
| `CrashReportRepository.java` | Report database access |
| `ParsedCrashReportDTO.java` | One parsed report |
| `ReportProcessingResultDTO.java` | Processing counts holder |
| `CrashReport.java` | Saved report record |
| `ReportParserService.java` | Splits text reports |
| `ReportValidationService.java` | Checks required fields |
| `DeduplicationService.java` | Finds duplicate ids |
| `Issue.java` | One bug record |
| `IssueStatus.java` | Issue status values |
| `IssueRepository.java` | Issue database access |
| `IssueController.java` | Issue HTTP endpoints |
| `IssueResponseDTO.java` | Issue list item |
| `IssueDetailDTO.java` | Issue detail response |
| `CrashReportResponseDTO.java` | Report API response |
| `StackTraceFingerprintService.java` | Builds report fingerprints |
| `IssueMatchingService.java` | Scores fingerprint similarity |
| `IssueGroupingService.java` | Assigns reports to issues |
| `IssueService.java` | Creates issues, queries issues |
| `IssueStatusService.java` | Updates issue statuses |
| `IssuePriorityService.java` | Ranks by current impact |

## Functions

### IngestionService

| Function | Does |
|---|---|
| `upload` | Stores file, queues batch |
| `listBatches` | Lists batches, newest first |
| `getBatch` | Finds one batch |
| `reset` | Deletes files and rows |
| `deleteUploadedFiles` | Clears upload folder |
| `storeFile` | Writes file to disk |
| `createQueuedBatch` | Saves QUEUED batch row |
| `safeFileName` | Strips folder path |

### IngestionWorker

| Function | Does |
|---|---|
| `process` | Runs batch, marks completed/failed |
| `processReports` | Parses, validates, deduplicates, groups |

### IngestionController / ResetController

| Function | Does |
|---|---|
| `upload` | Accepts `.txt`, returns 202 |
| `list` | Returns batch list |
| `get` | Returns one batch |
| `reset` | Clears all state, 204 |

### IngestionRepo

| Function | Does |
|---|---|
| `findMaxSequenceNumber` | Highest sequence used |
| `findAllByOrderBySequenceNumberDesc` | All batches, newest first |
| `findTopByStatusOrderBySequenceNumberDesc` | Latest batch by status |
| `findTopByStatusAndSequenceNumberLessThanOrderBySequenceNumberDesc` | Previous completed batch |

### ReportParserService

| Function | Does |
|---|---|
| `parse` | Splits file into reports |
| `finishReport` | Attaches collected stack trace |
| `extractReportId` | Reads id from header |
| `isFieldLine` | Detects metadata lines |
| `setField` | Stores one field value |

### ReportValidationService

| Function | Does |
|---|---|
| `isValid` | Runs annotation checks |

### DeduplicationService

| Function | Does |
|---|---|
| `isDuplicate` | Checks current file, database |

### CrashReportRepository

| Function | Does |
|---|---|
| `existsByReportId` | Checks id exists |
| `findByIssue_IdOrderByTimestampAsc` | Issue reports, chronological |
| `existsByIssue_IdAndImportBatch_SequenceNumber` | Issue present in batch |
| `countByIssue_IdAndImportBatch_SequenceNumber` | Issue reports in batch |
| `countDistinctUsersInBatch` | Distinct users in batch |
| `countDistinctUsersByIssueId` | Distinct users overall |
| `findDistinctReleasesByIssueId` | Issue's affected releases |
| `findByIssue_Id` | One page of reports |

### StackTraceFingerprintService

| Function | Does |
|---|---|
| `fingerprintFor` | Builds normalized fingerprint |
| `extractFrame` | Strips file and line |
| `exceptionType` | Simple exception name |
| `exceptionMessage` | Normalized message text |
| `normalizeMessage` | Lowercases, collapses numbers |
| `isFrameworkFrame` | Detects framework frames |
| `join` | Joins parts with separator |

### IssueMatchingService

| Function | Does |
|---|---|
| `similarity` | Scores fingerprints 0–100 |
| `isMatch` | Score reaches 70 |
| `part` | Gets fingerprint segment |
| `exceptionsMatch` | Shared exception check |
| `messageSimilarity` | Message word overlap |
| `frameSimilarity` | Frame overlap |
| `overlapScore` | Common divided by total |
| `wordsOf` | Splits into word set |

### IssueGroupingService

| Function | Does |
|---|---|
| `group` | Matches or creates issue |
| `findMatchingIssue` | Exact, then best similarity |

### IssueService

| Function | Does |
|---|---|
| `createIssue` | Creates new issue |
| `saveReport` | Saves linked report |
| `updateIssueAfterReport` | Updates counts and times |
| `listIssues` | Ranked issues, optional filter |
| `getIssueDetail` | Detail with reports page |
| `titleFor` | Builds readable title |
| `part` | Gets fingerprint segment |

### IssueStatusService

| Function | Does |
|---|---|
| `updateAllStatuses` | Updates every issue |
| `statusFor` | Decides one status |

### IssuePriorityService

| Function | Does |
|---|---|
| `currentBatchSequence` | Latest completed sequence |
| `sortByCurrentImpact` | Sorts issues in place |
| `comesFirst` | Compares two issues |

### IssueController

| Function | Does |
|---|---|
| `list` | Ranked issues, optional filter |
| `get` | One issue detail |

### IssueRepository

| Function | Does |
|---|---|
| `findByFingerprint` | Exact fingerprint lookup |
| `findByStatus` | Issues by status |

### Config / DTOs / App

| Function | Does |
|---|---|
| `main` | Starts application |
| `importExecutor` | Creates one-thread pool |
| `ImportBatchResponse` | Copies batch fields |
| `IssueResponseDTO` | Copies issue fields |
| `IssueDetailDTO` | Copies detail fields |
| `CrashReportResponseDTO` | Copies report fields |
