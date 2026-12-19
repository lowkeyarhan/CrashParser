# Design decisions

## 1. How are reports grouped into the same issue?

The first implementation builds a normalized signature from exception types, a normalized message and application stack frames. Source line numbers are removed because they often change between releases. Exact signatures are matched first. When they differ, a weighted similarity score compares exception type, message tokens and stack frames.

We chose deterministic fingerprints and similarity rather than an LLM or an external crash analytics API. This keeps results explainable, repeatable, local and inexpensive. We rejected exact full-stack-trace equality because it splits the same bug when line numbers or messages change.

The current implementation uses weights of 40% exception overlap, 20% message overlap and 40% frame overlap, with a threshold of 70. This is a baseline, not a proven optimal threshold. We will measure precision, recall and F1 against the 500 labelled reports and tune it. We will also add tests for wrapped exceptions, renamed methods and unrelated bugs. One known weakness is that the current matcher compares only the issue's first fingerprint; the improved design compares historical signatures linked to the issue while preserving its UUID.

## 2. How is impact measured?

The ranking reflects who is affected in the latest processed file, not only the issue's lifetime volume. The implemented formula sorts by distinct non-null users in the latest completed batch, then report count in that batch, then last occurrence time. Quiet issues appear below active issues. Lifetime report/user totals remain visible as context.

We rejected ranking only by lifetime report count because an old issue may have accumulated many reports but be quiet now. This formula is deterministic and easy for a reviewer to understand.

## 3. How does issue identity survive code moves or renames?

An Issue receives a UUID when first created. That UUID is permanent and is never derived from the fingerprint. New reports are matched against the issue's stored signature history: each accepted CrashReport stores the signature observed for that report, and matching compares against all of an issue's past signatures, allowing later releases to add alternate signatures to the same issue. Matching can therefore use older signatures even if a method or class is renamed. If a code change is too large for reliable automatic matching, the system should prefer creating a separate issue over a confident but incorrect merge.

## 4. What breaks first at 1,000× volume?

The current parser uses `Files.readAllLines`, so memory usage grows with file size. The current fuzzy matcher scans every issue for each report, and duplicate detection makes one database lookup per report. These create memory, CPU and database round-trip bottlenecks.

We would first stream report blocks, batch duplicate-ID lookups and writes, and use indexed fingerprint/token candidate generation so detailed similarity compares only a small candidate set. We would measure throughput and memory before adding more workers. Weekly ordering must remain guaranteed; any future parallelism should parallelize work within a batch or use ordered batch completion, not process Week 3 before Week 2.
