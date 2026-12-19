# CrashParser — explained simply

## What is this project?

CrashParser reads text files containing reports of errors from a mobile app. A single bug can generate hundreds or thousands of reports. Instead of asking a developer to inspect every report one by one, CrashParser groups reports that appear to come from the same bug.

Think of a classroom where many children say, “The classroom light is broken.” Some write it differently or report it on different days. The teacher groups those notes into one problem: “Broken classroom light.” CrashParser does the same thing with app errors.

## What goes into the system?

The input is a plain-text `.txt` file. It contains many report blocks. A report includes:

- A unique report ID.
- When the error happened.
- Which app release was running.
- Which device was used.
- Whether the app crashed or caught the error.
- An optional anonymous user ID.
- The stack trace, which is the technical trail showing where the error happened.

The assignment supplies four weekly files and one labelled evaluation file:

- `reports-week1.txt` through `reports-week4.txt`: import these in chronological order.
- `labelled-sample.txt`: 500 reports with known issue labels. Use this to measure the grouping algorithm. The labels must never be used by the production grouping logic.

## What happens to a file?

1. **Upload:** The user uploads a weekly `.txt` file.
2. **Queue:** CrashParser records an import batch and schedules background processing.
3. **Read:** The parser separates the file into individual report blocks.
4. **Check:** Validation rejects malformed reports. Deduplication skips report IDs already accepted in this or an earlier file.
5. **Group:** Fingerprinting and similarity matching decide which existing bug an accepted report belongs to. If no issue matches, a new issue is created.
6. **Remember:** Each accepted report is stored and linked to its issue and import batch.
7. **Update:** After the whole weekly file is processed, every issue gets its new weekly status.
8. **Show:** Developers can inspect ranked issues, their details, their reports and the import summary.

## What is an issue?

An issue is the system's record of one underlying bug. For example, 350 reports may all belong to one issue called “Mood chart cannot round NaN value.”

The reports stay separate because each one contains useful evidence such as its timestamp, release, device and user ID. The issue groups those reports together and summarises them.

## What do the four statuses mean?

| Status    | Plain meaning                                                                                  |
| --------- | ---------------------------------------------------------------------------------------------- |
| `NEW`     | This issue appeared in the current file and did not appear in an earlier processed file.       |
| `ONGOING` | It appeared in both the current file and the immediately previous successfully processed file. |
| `BACK`    | It appeared before, skipped the previous successfully processed file, and appeared again now.  |
| `QUIET`   | It appeared in an earlier file but has no accepted reports in the current file.                |

**QUIET does not mean fixed.** It only means the latest imported file did not contain this issue.

## What should the developer see?

For each issue:

- A permanent issue ID and readable title.
- Its current status.
- Total reports across all imports.
- Number of distinct users (reports with no user ID do not add a user).
- First and last occurrence timestamps.
- All affected releases.
- An example stack trace.
- Access to the reports grouped under it.

After each file, show how many reports were added, were duplicates, and were invalid.

## What makes this difficult?

Two reports from the same bug may look different because a developer changed a line number, renamed a method, moved code, changed a value in the error message or wrapped an exception inside another exception.

The grouping engine must recognise meaningful similarities without combining unrelated bugs. That is the most important part of the assignment.

## What this project is not

- It does not generate crashes.
- It is not a mobile crash-reporting SDK.
- It is not required to be a microservice system.
- It should not use the labelled `issue_id` as a production grouping hint.

## One-sentence summary

**CrashParser turns thousands of raw app-error reports into a smaller, ranked list of underlying bugs that developers can understand and investigate.**
