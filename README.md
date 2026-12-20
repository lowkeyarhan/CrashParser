# CrashParser — Inito Crash Report Categoriser

A small crash-analytics system that reads weekly mobile-app error reports, groups reports caused by the same underlying bug, tracks those bugs over time, and ranks the issues that affect the most users.

**Plain-English explanation:** Imagine thousands of pieces of paper saying an app broke. CrashParser sorts those papers into folders so developers can see which actual bugs are causing the trouble.

> **Project status:** Backend implemented end to end (ingestion, parsing/validation/deduplication, fingerprint grouping, lifecycle statuses, priority ranking, issue APIs, reset). Still outstanding: measured precision/recall on `labelled-sample.txt`, a live PostgreSQL run, the demo recording, and form submission.

## Assignment

- [Official Inito assignment](https://github.com/Inito-Team/hiring-assignments/blob/main/crash-report-categoriser/README.md)
- [Submission form](https://forms.gle/PbDkSX23V1nXdjKd8)

The supplied ZIP contains `reports-week1.txt` through `reports-week4.txt` and `labelled-sample.txt`. The first four are imported in order. The labelled file contains 500 Week 1 reports with ground-truth `issue_id` labels and is for evaluating grouping accuracy only. Never use those labels to group reports in the production flow.

## What it does

1. Accept a weekly `.txt` file.
2. Split it into report blocks and extract the metadata and multiline stack trace.
3. Reject invalid reports and duplicate report IDs.
4. Match each accepted report to an existing issue or create a new stable issue.
5. Track issue activity across imported weeks.
6. Show ranked issues, issue details, and a per-file processing summary.

The report ID, timestamp, release, device, crashed flag, and a non-empty stack trace are required. The user ID is optional. `crashed: no` is valid.

## Current implementation

| Area                                                                  | Current state                                               |
| --------------------------------------------------------------------- | ----------------------------------------------------------- |
| Upload `.txt` files                                                   | Implemented                                                 |
| Persist import batches and local file paths                           | Implemented                                                 |
| Single-thread asynchronous worker                                     | Implemented                                                 |
| Parse report blocks and multiline stack traces                        | Implemented                                                 |
| Validate required fields                                              | Implemented                                                 |
| Detect duplicates in current and earlier imports                      | Implemented                                                 |
| Generate normalized stack-trace fingerprints                          | Implemented                                                 |
| Exact and fuzzy issue matching                                        | Initial implementation present; needs accuracy improvements |
| Update NEW / ONGOING / BACK / QUIET for every issue after each batch  | Implemented                                                 |
| Current-impact priority ranking                                       | Implemented                                                 |
| Issue list/detail APIs                                                | Implemented                                                 |
| Reset imported state                                                  | Implemented                                                 |
| Evaluation against all 500 labelled reports and the four weekly files | Not yet evidenced in the repository                         |

See [the current-state audit](docs/CURRENT_STATE_AUDIT.md) for concrete code-level findings and priorities.

## Architecture

This is a **modular monolith**: one Spring Boot application, one PostgreSQL database, and separate feature packages.

- `ingestion`: upload endpoints, batch records, and background import worker.
- `reports`: parser, validator, deduplication, report entity and repository.
- `issues`: issue entity, fingerprinting, similarity matching and grouping.
- `config`: async executor configuration.

The current processing path is:

`Upload → ImportBatch → Background Worker → Parse → Validate → Deduplicate → Group → Save Issue + CrashReport`

See [the architecture and trade-offs](docs/ARCHITECTURE.md).

## Technology

- Java 27 (see `java.version` in `server/pom.xml`).
- Spring Boot and Maven.
- Spring Web MVC, Spring Data JPA, Jakarta Validation, SpringDoc/Swagger UI.
- PostgreSQL.
- A single-thread Spring async executor for sequential imports.

No Redis, BullMQ, RabbitMQ or Kafka is required for the current scope. A single worker keeps weekly imports in order, which is necessary for correct issue lifecycle transitions.

## Run locally

### Prerequisites

- Java 27 JDK.
- PostgreSQL.
- A terminal with the Maven wrapper available.

### Configure PostgreSQL

Create an empty database, for example `crashparser`, then set:

```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/crashparser
export SPRING_DATASOURCE_USERNAME=postgres
export SPRING_DATASOURCE_PASSWORD=your_password
export SPRING_JPA_HIBERNATE_DDL_AUTO=update
```

`ddl-auto=update` is a local-development convenience only. The repository does not yet include Flyway migrations; add migrations and use schema validation before treating the project as production-ready.

### Quick local demo without PostgreSQL

If PostgreSQL is not installed, run the backend with the local H2 profile (file database under `server/data/`):

```bash
cd server
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

### Run tests and start the server with PostgreSQL

```bash
cd server
./mvnw test
./mvnw spring-boot:run
```

Tests use an in-memory H2 database, so `./mvnw test` works without PostgreSQL.

The API uses the default Spring Boot port, `8080`. Interactive API documentation (Swagger UI) is available at `http://localhost:8080/swagger-ui.html` once the server is running.

### Start the React frontend

```bash
cd client
npm install
npm run dev
```

Open `http://localhost:5173`. The Vite dev server proxies `/api` requests to the backend on port `8080`. The page lets you upload weekly `.txt` files, watch batch progress, browse ranked issues by status, inspect an issue's details and reports, and reset all data.

Security notes and fixes are listed in [docs/SECURITY_AUDIT.md](docs/SECURITY_AUDIT.md).

### Upload a file

```bash
curl -X POST http://localhost:8080/api/imports \
  -F "file=@/path/to/reports-week1.txt"
```

The upload endpoint returns HTTP `202 Accepted` with an import batch. Check progress using:

```bash
curl http://localhost:8080/api/imports
curl http://localhost:8080/api/imports/<batch-id>
```

Import the weekly files **in chronological order**. The single-thread worker serializes jobs submitted by this application instance.

## Documentation

- [Overview for a first-time reader](docs/OVERVIEW.md)
- [Assignment requirements and acceptance checklist](docs/REQUIREMENTS.md)
- [Architecture, data flow and trade-offs](docs/ARCHITECTURE.md)
- [Current implementation audit and missing work](docs/CURRENT_STATE_AUDIT.md)
- [Security audit and fixes](docs/SECURITY_AUDIT.md)
- [AI coding-agent handoff](docs/AI_AGENT_HANDOFF.md)
- [Design decisions for the Inito evaluation](DESIGN.md)

## AI assistance and development environment

AI coding assistants were used during development, under human direction and review: ChatGPT for planning, architecture discussion and documentation drafting, and OpenCode (Muse) for implementation and testing. Grouping decisions and trade-offs are documented in [DESIGN.md](DESIGN.md).

**Development OS:** macOS 27.3 (Apple Silicon/arm64), JDK 27.
