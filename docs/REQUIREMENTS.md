# Requirements and acceptance checklist

This document translates the official Inito assignment into testable requirements. The official specification is the source of truth: [Crash Report Categoriser assignment](https://github.com/Inito-Team/hiring-assignments/blob/main/crash-report-categoriser/README.md).

## 1. Inputs

The supplied sample ZIP contains:

| File                  | Required use                                          |
| --------------------- | ----------------------------------------------------- |
| `reports-week1.txt`   | First weekly import                                   |
| `reports-week2.txt`   | Second weekly import                                  |
| `reports-week3.txt`   | Third weekly import                                   |
| `reports-week4.txt`   | Fourth weekly import                                  |
| `labelled-sample.txt` | 500 labelled Week 1 reports used to evaluate grouping |

The solution must support any file following the documented format. Do not hardcode sample filenames, IDs, messages, releases or group assignments.

## 2. Report format and validation

Each report block begins with:

```text
=== report <ID> ===
time: 2026-11-02T09:23:00Z
release: 4.1.0
user: u_93961
device: Pixel 8 (Android 15)
crashed: yes

java.lang.IllegalArgumentException: Cannot round NaN value.
    at com.example.MoodChart.drawAverage(MoodChart.kt:102)
```

Required fields:

- A valid `=== report <ID> ===` header.
- `time`.
- `release`.
- `device`.
- `crashed`.
- A non-empty stack trace.

Rules:

- `user` is optional and may be missing.
- `crashed: no` is valid and means the app caught the error and continued running.
- Invalid reports must not be associated with issues.
- A valid report whose ID has already been accepted in the current file or an earlier file is a duplicate.
- A report with no user ID increments report counts but not user counts.
- Messy input must not crash processing of the rest of the file.

## 3. Functional requirements

### R1 — Import files

- Accept a weekly text file.
- Record each import as a batch.
- Keep state between imports.
- Process weekly files in chronological order.
- Provide a reset operation that clears imported application state.

### R2 — Parse and validate

- Split the file into report blocks.
- Preserve the complete multiline stack trace.
- Parse metadata and timestamp correctly.
- Count invalid blocks and continue processing valid blocks.

### R3 — Deduplicate

- Exclude duplicate report IDs within the current file.
- Exclude report IDs already accepted in earlier files.
- Use a database uniqueness constraint as a final protection against concurrent duplicate writes.

### R4 — Group reports into issues

- Each accepted report belongs to exactly one issue.
- Matching must work when line numbers change.
- Consider changed messages, renamed/moved code and wrapped exceptions.
- Keep unrelated bugs in separate issues.
- Give new issues stable IDs that never change.
- Do not use the labelled file's `issue_id` field in production grouping.

### R5 — Track issue lifecycle

After each weekly file, update **every issue**, including issues with no reports in the current file.

| Status    | Exact rule                                                                                                        |
| --------- | ----------------------------------------------------------------------------------------------------------------- |
| `NEW`     | Has reports in current file, but none in any earlier file.                                                        |
| `ONGOING` | Has reports in current file and in the immediately previous successfully processed file.                          |
| `BACK`    | Has reports in current file and an earlier file, but not in the immediately previous successfully processed file. |
| `QUIET`   | Has reports in an earlier file but none in the current file.                                                      |

A failed batch must not become the “previous successfully processed file.” Do not assume sequence numbers are contiguous.

### R6 — Issue details and cumulative statistics

For every issue, expose:

- Stable unique ID.
- Meaningful developer-readable title.
- Current status.
- Cumulative number of reports.
- Cumulative number of distinct non-null users.
- First and last report timestamps across all imports.
- All affected releases.
- An example stack trace.
- A way to inspect all associated reports.

The status is based on the latest processed file; the other listed statistics are cumulative.

### R7 — Prioritise issues

Rank issues so that those affecting the most people **right now** appear first. The assignment lets the implementation choose the formula, but the formula must be deterministic, explainable and documented. Lifetime totals alone are not sufficient evidence of current impact.

### R8 — Import summary

For each file, report:

- Reports added to issues.
- Duplicate reports.
- Invalid reports.

Counts must be consistent and understandable. In particular, define whether “total reports” means report blocks successfully identified by the parser.

### R9 — Robustness

- Read arbitrary compatible files, not just samples.
- A malformed report must not bring down the whole import.
- Do not lose accepted data silently.
- Expose a useful failed-batch status and error reason.

## 4. Submission requirements

The public repository must contain:

- Complete source code and tests.
- `README.md`: prerequisites, OS used, install/build/run instructions, AI-tool usage and assumptions.
- `DESIGN.md` (two pages or less), answering:
  1. How do you decide two reports are from the same issue? What did you choose/reject, and what evidence supports it?
  2. How do you measure which issues hurt the most people right now?
  3. How does issue identity survive moved/renamed code across releases?
  4. What breaks first if report volume grows 1,000x?
- A short screen recording showing at least two consecutive weekly imports, statuses after each import, and details of one issue.
- Submission of the public repository link through the hiring team's Google Form.

## 5. Evaluation order

The assignment explicitly ranks evaluation criteria as follows:

1. Grouping accuracy.
2. Stable issue identity and correct lifecycle.
3. Completeness and correctness.
4. Prioritisation.
5. Design reasoning.
6. Tests.
7. Code quality.

## 6. Acceptance checklist

### Input and import

- [ ] Upload each of the four weekly sample files.
- [x] Record batch status, filename, sequence and processing summary.
- [x] Process batches sequentially.
- [ ] Reset all imported state and successfully replay the files.

### Parsing and cleaning

- [x] Parse multiple reports per file.
- [x] Preserve full stack traces.
- [x] Accept missing `user`.
- [x] Accept `crashed: no`.
- [x] Reject missing ID, time, release, device, crashed flag or stack trace.
- [x] Continue after malformed report blocks.
- [x] Detect duplicates within one file and across previous imports.

### Grouping and lifecycle

- [x] Same underlying bugs are grouped despite line-number changes.
- [x] Different bugs remain separate.
- [x] Renames/moved frames and wrapped exceptions are tested.
- [x] Existing issue IDs never change.
- [x] Test `NEW → ONGOING → QUIET → BACK`.
- [x] Test issues that remain `QUIET`.
- [ ] A failed batch does not affect previous-successful-batch semantics.

### Output and evaluation

- [x] Issue details expose all required fields and associated reports.
- [x] Counts/users/releases/timestamps are cumulative.
- [x] Ranking uses current impact and is deterministic.
- [ ] Precision and recall (or a confusion matrix) are calculated on the labelled sample.
- [x] Tests and docs explain known limitations honestly.
- [ ] Demo recording and Google Form submission are completed.
