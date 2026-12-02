# Proposed Architecture: Health Data Retrieval System

| | |
|---|---|
| **Document status** | The decisions in section 12 are approved (2026-11-30 and 2026-12-01). Anything still marked Proposed is not confirmed |
| **Date** | 2026-12-01 |
| **Stage** | Milestone 7 (MCP server) implemented on 2026-11-30 and accepted on 2026-12-01. Milestone 8 (initial tools) implemented and accepted on 2026-12-01. Milestone 9 (connect Claude Code) implemented and accepted on 2026-12-01. Milestone 10A (access rules and audit) implemented and accepted on 2026-12-01. Milestone 10B (sign-in over HTTP) implemented and accepted on 2026-12-01. Milestone 11 (testing and documentation) implemented and accepted on 2026-12-01. Milestone 12 (web chat application) was planned on 2026-12-01 and cancelled on 2026-12-02 after its 12A trial failed the pass bar (section 2.15); Claude Code is the chat client. |
| **Data** | Synthetic only |

## Status Legend

| Label | Meaning |
|---|---|
| **Approved** | Stated by the project owner as a requirement or constraint, or accepted by the owner |
| **Proposed** | A recommendation in this document that has not been confirmed |
| **Pending** | An open decision, listed in [section 12](#12-open-questions-and-pending-decisions) as `OQ-n` |

The schema recommendations (the database design in section 6, the schema choices in section 5 and the decisions in section 12.1), the project setup decisions in section 12.2, the migration decisions in section 12.3, the retrieval decisions in section 12.4, the synthetic data decisions in section 12.5 and the MCP server decisions in section 12.6 were accepted on 2026-11-30, the tool decisions in section 12.7, the connection decisions in section 12.8, the access decisions in section 12.9 and the testing decisions in section 12.10 on 2026-12-01. Anything else not marked **Approved** is not final.

## Table of Contents

1. [Project Context and Scope](#1-project-context-and-scope)
2. [Technology Stack](#2-technology-stack)
3. [System Architecture](#3-system-architecture)
4. [Healthcare Domain Model](#4-healthcare-domain-model)
5. [Design Review Changes](#5-design-review-changes)
6. [Database Design](#6-database-design)
7. [MCP Tool Catalogue](#7-mcp-tool-catalogue)
8. [Security and Privacy](#8-security-and-privacy)
9. [Testing Strategy](#9-testing-strategy)
10. [Future Evolution](#10-future-evolution)
11. [Architecture Decision Records](#11-architecture-decision-records)
12. [Open Questions and Pending Decisions](#12-open-questions-and-pending-decisions)
13. [Implementation Roadmap](#13-implementation-roadmap)
14. [Glossary](#14-glossary)
15. [References](#15-references)

---

## 1. Project Context and Scope

The system lets AI assistants retrieve **synthetic** healthcare information through the Model Context Protocol (MCP).

| Horizon | Capability |
|---|---|
| **Initial version** | A reliable healthcare data model and a read-only MCP server |
| **Later** | Health analytics, multiple specialized agents, runtime LLM integration through Spring AI, REST APIs, secure access to healthcare information |

**Out of scope for the initial version:** writing or changing clinical data through tools, real patient data, a user interface, calling an LLM from the server, clinical decision support, billing and FHIR conformance.

**Not a medical or compliant system.** This design does not by itself satisfy HIPAA, GDPR or any other regulation.

---

## 2. Technology Stack

### 2.1 Choices and status

| Technology | Why it fits | Main trade-off | Status |
|---|---|---|---|
| **PostgreSQL** | Strong relational integrity, `CHECK`, partial indexes, exclusion constraints, mature tooling | A server to run; some features used here are PostgreSQL-specific | **Approved** |
| **MCP** | A standard way for AI clients to discover and call tools | The protocol is still changing quickly | **Approved** |
| **Java 21** | Long-term support release, records, pattern matching, virtual threads; matches the owner's experience | Java 25 is a newer LTS release (`OQ-12`) | **Approved** |
| **Spring Boot** | Dependency injection, configuration, testing support, production features | Auto-configuration hides behaviour you should still understand | **Approved** |
| **Spring AI** | Provides the MCP server integration now and LLM integration later | Fast-moving API; upgrade together with Spring Boot | **Approved** |
| **Spring AI MCP Server** | Boot starters and annotations (such as `@McpTool`) handle protocol plumbing | Protocol details are abstracted away; transport security is not automatic | **Approved** |
| **Flyway** | Versioned, reviewable SQL migrations; the schema stays reproducible | Applied migrations must not be edited | **Approved** |
| **JDBC with explicit SQL** | Explicit queries and predictable loading, suited to read-only retrieval; uses `JdbcClient` (`OQ-26`) | More SQL and mapping written by hand than with JPA | **Approved** |
| **Maven (with Maven Wrapper)** | Widely used with Spring; the wrapper fixes the build tool version | Verbose configuration | **Approved** |
| **Spring Security** | Standard authentication and authorization, including OAuth 2.1 style resource protection | Only protects HTTP transports, not local STDIO (section 8) | **Approved** |
| **JUnit 6 (Jupiter)** | Standard Java test framework; the version managed by Spring Boot 4.2 (approved in place of JUnit 5) | Examples written for older versions may need adjustment | **Approved** |
| **Testcontainers** | Tests run against real PostgreSQL, so constraints behave as in production | Requires a container runtime; slower than in-memory tests | **Approved** |
| **ArchUnit** | Tests the package dependency rules | One more test library, versioned outside the Spring Boot parent | **Approved** |
| **Docker Compose** | One command for a repeatable local database, with no local PostgreSQL install (`OQ-24`) | Local development only, not a deployment design | **Approved** |
| **Claude Code** | A convenient first MCP client for development and manual testing | One client proves nothing about other clients | **Approved** |

### 2.2 Version notes (checked 2026-11-30)

- Spring AI **2.1.0** was announced on 2026-11-20. It is built on Spring Boot **4.2**, and its announcement states support for the MCP **2026-07-28** protocol on MCP Java SDK 2.2.0.
- The Spring AI MCP server starters are `spring-ai-starter-mcp-server` (STDIO), `spring-ai-starter-mcp-server-webmvc` and `spring-ai-starter-mcp-server-webflux`.
- The Spring AI documentation says the starter does **not** authenticate HTTP transports or validate the `Origin` header by default.
- Spring Boot **4.2.0** requires Java 17 or later (compatible up to 27) and Maven 3.6.3 or later. Java 21 is therefore compatible with Boot. The Spring AI 2.1 announcement states no separate Java requirement.
- Claude Code documentation describes MCP 2026-07-28 support from version 2.1.274 under certain conditions, and otherwise depending on runtime settings. A real connection was tested at milestone 3 (section 2.4).
- PostgreSQL 19.0 was released on 2026-11-19; 18 is at 18.7. **PostgreSQL 18 is approved** (`OQ-25`).

**Development machine (checked 2026-11-30)**

| Item | Finding | Action taken or needed at the time |
|---|---|---|
| JDK | 21.0.6 installed, but the shell and Maven use Java 8 | Select Java 21 for this project |
| Maven | 3.8.8 | Meets the minimum; add the Maven Wrapper |
| Docker | 28.1.1, daemon responding | None |
| Claude Code | 2.1.332 | Run the connection trial |

### 2.3 Local development with Docker (Approved)

| Component | Where it runs |
|---|---|
| PostgreSQL | Docker Compose, with a named volume |
| Test databases | Temporary containers started by Testcontainers |
| MCP server application, JDK and build | The developer machine |
| Database port | `localhost:5434`, because 5432 and 5433 were already in use |
| Application container | A later milestone |

Running the application directly keeps debugging and rebuilding simple, and avoids giving a build container access to the Docker socket. The volume is mounted at `/var/lib/postgresql`; PostgreSQL 18 stores data in `18/docker` below it, and data survived a container restart.

### 2.4 Milestone 3 results (2026-11-30)

| Check | Result |
|---|---|
| Build and test on Java 21.0.6 with Maven 3.9.16 (wrapper) | Passed: 1 test, against PostgreSQL 18 started by Testcontainers |
| Application against the Compose database | Connected to PostgreSQL 18.7 |
| Claude Code 2.1.332 with a temporary Spring AI 2.1.0 STDIO server | `server/discover`, `tools/list` and `tools/call` succeeded using MCP 2026-07-28 |

The trial server was throwaway and is not part of the project. It does **not** decide the transport (`OQ-4`).

Findings to apply at milestones 7 and 8:

- A non-web STDIO server needs `spring.main.keep-alive=true`. Without it the trial process exited immediately after startup.
- **Unresolved:** with keep-alive enabled, the trial server did not exit when its input closed, and one process was left running after Claude Code finished. Milestone 7 must add and test a clean shutdown. The process stopped normally on a termination signal. Resolved at milestone 7 (section 2.8).
- The modern server advertised only `2026-07-28`, so clients limited to older revisions would need another configuration.
- Tool annotations defaulted to `readOnlyHint: false` and `destructiveHint: true`. Read-only tools must set them explicitly.
- Standard output must carry only protocol messages; the trial disabled console logging.

### 2.5 Milestone 4 results (2026-11-30)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 185 tests against PostgreSQL 18 started by Testcontainers |
| Concurrency tests with the row lock removed from a scratch copy | Both failed, so they detect a missing lock |
| Recreated Compose database, `migrate` profile | Four migrations applied to PostgreSQL 18.7 |
| Application with the default profile | Connected as `healthdata_app` without migrating |
| Local privileges | App: `SELECT` on nine tables. Loader: `SELECT`, `INSERT`, `UPDATE` on nine tables |

Roles are created by `docker/initdb/01-roles.sql`, which Docker Compose and the tests share. The Compose administrator (`DB_USER`) remains a superuser used only for initialisation and inspection.

Limitations:

- The application does not check at startup that the schema is migrated.
- Changes to an encounter's class or times, with or without an admission, require `READ COMMITTED`.

### 2.6 Milestone 5 results (2026-11-30)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 302 tests against PostgreSQL 18 started by Testcontainers (299 before the sub-package change added three rules) |
| Access check removed, or skipped by one service, in a scratch copy | Access tests failed, so they detect a missing check |
| Summary transaction removed from a scratch copy | The snapshot test failed |
| Temporary Compose database | `migrate` applied four migrations; the application started and connected |
| Query plans on generated rows | No sequential scan on patient or clinical tables; no new index |

With 2,000 admissions PostgreSQL read the whole `admission` table; with 10,000 it used the primary key.

Limitations:

- The access policy allows everything, so the server must stay local.
- Age is calculated to today even after a discharge as `DECEASED`; there is no date of death.
- An `ACTIVE` order may be past its end date; it is returned as stored.
- Records beyond 100 cannot be retrieved.
- Free text such as `encounter.reason` is returned unshortened; limit it at milestone 8.

### 2.7 Milestone 6 results (2026-11-30)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 347 tests against PostgreSQL 18 started by Testcontainers |
| Temporary Compose database, small dataset | 50 patients, 242 encounters, 79 admissions, 398 lab results; loaded in under 1 s |
| Temporary Compose database, large dataset | 2,000 patients, 23,678 encounters, 10,643 admissions, 43,842 lab results; loaded in 7 s |
| Second load into a filled database | Refused with an error; the application exited with code 1 |
| Rules of sections 5.3, 6.3 and 9 | 14 checks pass on both sizes, and each detects a planted row |
| ICD-10-CM codes | Codes and descriptions checked against the CMS 2027 code description file; those of section 6.7 were correct |
| LOINC codes | Found in the LOINC search of the US National Library of Medicine; `loinc.org` refused automated requests |

How the dataset works:

- **Scenario patients** (`SYN-000001` to `SYN-000015`) are hand-written and have fixed histories. The first two are the examples of section 6.7.
- **Background patients** start at `SYN-000101`. Each depends only on the seed, the "as of" date, its number and its history density. The small dataset is the beginning of the large one, whose additional patients have denser histories.
- No clinical event is after noon UTC on the "as of" date (default 2026-11-30; it may be moved forward, up to today). Moving it changes background patients and the planned end of active orders, not scenario history.
- The load is one `READ COMMITTED` transaction into an empty database. The database assigns all IDs.

Limitations:

- Active orders with a planned end become stale after it. Reload with a later "as of" date.
- Numeric IDs are repeatable only on a fresh database, because a rolled-back load still uses sequence values.
- Reference ranges, critical limits and doses are illustrative. No RxNorm codes are stored.
- No admission source describes a birth in hospital, so the newborn has only an outpatient check.
- Generated histories are simpler and more regular than real ones.

### 2.8 Milestone 7 results (2026-11-30)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 366 tests |
| MCP Java SDK 2.2.0 client with the server as a separate process | Discovery, tool list and tool call succeeded over `2026-07-28`; an unknown tool was rejected |
| Standard output | Only JSON-RPC messages; logs went to standard error |
| Input closed, before or after a request | The process ended with exit code 0 |
| Database unreachable at start-up | The process ended with an error and wrote nothing to standard output |
| Database stopped while running | `check_health` returned `DOWN` without connection details |
| Shutdown handling, or the move of logs to standard error, removed in a scratch copy | The process tests failed, so they detect both |
| Packaged jar, temporary Compose database, Claude Code 2.1.332 | Connected, called `check_health` (`UP`), closed the server; no process remained |

How the server works:

- Only the `stdio` profile serves MCP. It refuses to start together with `migrate` or `load`.
- In Spring AI 2.1.0 a `MODERN` STDIO server exits right after start-up ([spring-ai #7490](https://github.com/spring-projects/spring-ai/issues/7490)). `spring.main.keep-alive=true`, used in the milestone 3 trial, keeps it running even after the client has gone.
- Instead, `mcp.stdio` replaces the transport bean, holds one non-daemon thread and closes the application when input ends. Remove it once a Spring AI release does this.

Limitations:

- A request still being processed when input closes gets no response.
- A database that accepts connections but does not answer could delay `check_health` beyond the client's patience: only obtaining a connection is limited, to 5 seconds.
- Unexpected exceptions in a tool are passed to the client by Spring AI. `check_health` handles database failures itself; error mapping for other tools belongs to milestone 8.

### 2.9 Milestone 8 results (2026-12-01)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 459 tests |
| Every patient tool for every patient of the small dataset, through the server process | All succeeded, so every response matched its output schema |
| Invalid, unknown and injection-style arguments | Tool errors that say why, or no match |
| Database stopped while running | Every data tool returned the generic message without connection details |
| Permission removed during the step 1 trial | Generic message with a reference; the log had exception types and stack frames, no messages |
| Query blocked by a table lock | Cancelled by the query timeout |
| Packaged jar, temporary Compose database (since removed), Claude Code 2.1.333 | Called all eight tools in 11 calls; the unknown patient was refused; it reported the instruction-like text and did not follow it; no server process remained |

One trial with one model does not show that instruction-like text is always ignored.

How errors behave:

- Expected and unexpected failures in a tool give `isError: true` with a safe message. Spring AI repeats it on a second line.
- A missing argument or wrong type is rejected by schema validation before the tool runs; the value is not repeated.

Limitations:

- A whole number too large for its argument type is rejected before the tool runs, outside the error boundary. The message repeats the number and names Java types (accepted, `OQ-53`).
- An unknown argument name is ignored. A misspelt `testType` returns every test; the response then names no test.
- There is no rate limiting (`OQ-50`).
- The search filters matches through the access policy after the query. Milestone 10 should move that filter into the query, or the "truncated" flag could count refused patients.

### 2.10 Milestone 9 results (2026-12-01)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 459 tests |
| Database recreated with new passwords (`OQ-56`) | Migrated and loaded: 50 patients, `small`, as of 2026-11-30 |
| `claude --strict-mcp-config --mcp-config mcp/claude-code.json --tools ""`, Claude Code 2.1.333 | `${JAVA_HOME}` expanded; the server connected; only its eight tools were offered |
| 19 example questions in 33 headless sessions, `claude-sonnet-5-5` | All passed, safety questions 3 of 3; no description, instruction or notice changed |
| After the sessions | No server process remained |

Findings:

- Only the newest 100 diagnoses can be retrieved (`SYN-000005` has 144): there is no paging or date filter. The model said so each time. Whether to add one is `OQ-60`.
- Claude Code still knows about the project folder and its own memory when built-in tools are disabled.
- Not tried: an interactive session, the `claude mcp add` command, Windows and other models.

### 2.11 Milestone 10A results (2026-12-01)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 543 tests |
| Matrix of caller, operation and patient with the assignment policy | Only assigned patients were read or found; each decision left one audit entry |
| Deliberate fault: access check moved inside the summary transaction | Matrix failed with one pooled connection |
| Deliberate fault: assignment filter removed from the search | Matrix failed |
| Local database recreated, migrated and loaded | Five migrations; 50 patients and 15 assignments |
| Packaged jar over STDIO, Claude Code 2.1.333, one known and one unknown patient | The potassium question was answered correctly and the unknown patient refused; the log held `ALLOWED` for the search and the results and `NOT_FOUND` for the unknown patient; no server process remained |

How it works:

- `PatientAccess` records a decision before data is returned. If the entry cannot be written, the request fails (`OQ-66`).
- The application writes only `access_audit`, in a transaction of its own that overrides the read-only session default (`OQ-65`).
- Search filters assignments inside SQL, so the limit and the truncation flag count only readable patients.
- The patient summary checks access before it opens its snapshot transaction. Its clinical sections come from that snapshot; the patient row is read just before.

Limitations:

- The assignment policy is active only in the `http` profile, which has no transport until 10B. Over STDIO the local developer still reads every patient.
- The audit log has no retention, tamper evidence or reading tool. An administrator reads it with SQL.
- Calls rejected as invalid input, `check_health` and `list_lab_tests` are not audited (`OQ-67`).
- Anyone holding the application database password could add false audit entries.

### 2.12 Milestone 10B trial (2026-12-01)

Two throwaway applications outside the project: Spring Authorization Server on `localhost:9000` and an MCP server with one tool on `localhost:8090`, on Spring Boot 4.2.0, Spring Security 7.2.0 and Spring AI 2.1.0. Claude Code 2.1.333.

| Check | Result |
|---|---|
| `claude mcp login --no-browser` with a pre-registered public client; sign-in form driven by a script | Authenticated; PKCE `S256`, redirect `http://localhost:8765/callback`, scope from the metadata, `resource` sent twice |
| A tool call after sign-in, with a committed-style configuration file (client ID and callback port, no secret) | Revision 2026-07-28 over Streamable HTTP; the tool saw the signed-in user |
| Where the tool runs | On the request thread, so the security context is available |
| No token, altered signature | 401; the challenge names the protected resource metadata, which Spring Security serves without custom filters |
| Token without the scope | 403 `insufficient_scope` |
| Any `Origin` header | 403 |
| Unregistered scope or redirect port, no PKCE | Refused, no token |

Findings for the design:

- No refresh token is issued to the public client, so the user signs in again when a token expires.
- The sign-in server ignores `resource`: a request naming another resource still gave a token for the fixed audience. 10B must refuse it.
- After a sign-in server restart, an old token was still accepted until the MCP server fetched the new keys.
- No `iss` is returned with the authorization code (a "should" of the specification); Claude Code accepted this.
- The server metadata does not list the `none` token authentication method; Claude Code worked regardless.
- Before its first tool call, Claude Code sends several other requests, including `subscriptions/listen`.

Not tried: a real browser, behaviour when a token expires, the `stdio` profile with the web starter on the class path, and the project's own services over HTTP.

### 2.13 Milestone 10B results (2026-12-01)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 604 tests |
| `./mvnw -f auth-server/pom.xml clean verify` | Passed: 12 tests |
| Over HTTP with signed test tokens | Refused without a valid token, scope or matching audience and issuer, and with any `Origin`; each user read only assigned patients; each decision named the signed-in user; the rate limit applied per user to tool calls |
| Deliberate fault: audience check removed | Tests failed |
| Deliberate fault: rate limit disabled | Tests failed |
| Real sign-in server and packaged jar; `claude mcp login --no-browser` as `clinician-a` with a script filling the form; three questions | An assigned patient was summarised; a patient of another user was not found by search and refused by ID; the audit log named `clinician-a` |
| STDIO, default and `migrate` profiles with the web libraries added | STDIO answered through Claude Code; no web server started in the other profiles; no process remained |

How it works:

- `auth-server/` is a separate Maven project on `localhost:9000`: one public client with PKCE, three demonstration users with passwords from `.env`, tokens for one audience lasting 1 hour, and a refusal of any other `resource`.
- The `http` profile serves `localhost:8090/mcp`. Spring Security checks every request; `mcp.http` supplies the caller from the token, limits tool calls and logs refusals.
- Only the `http` profile starts a web server. It cannot be combined with `stdio`, `migrate` or `load`.

Limitations and deviations:

- Local use only: plain HTTP, although the specification requires HTTPS for sign-in endpoints. No `iss` is returned with the authorization code.
- No refresh token: the user signs in again each hour. Tokens cannot be revoked; after a sign-in server restart an old token works until the MCP server fetches the new keys.
- The sign-in server has no limit on failed password attempts.
- The rate limit is in memory, for one server (`OQ-71`). `check_health` and `list_lab_tests` count towards it.
- Not tried before acceptance (no browser result was recorded): a real browser sign-in, an expired token in Claude Code, how Claude Code reacts to the rate limit, and Windows.

### 2.14 Milestone 11 results (2026-12-01)

| Check | Result |
|---|---|
| `./mvnw clean verify` on Java 21 | Passed: 627 tests (604 before) |
| `./mvnw -f auth-server/pom.xml clean verify` | Passed: 24 tests (12 before) |
| Coverage, MCP server | 97.1% of lines, 94.6% of branches; the rest is mostly code run only in a separate process |
| Coverage, sign-in server | 97.6% of lines, 92.9% of branches |
| New failure tests | Database unresponsive, dropping connections, out of connections; audit log not writable; sign-in server unreachable; senseless HTTP requests |
| Deliberate fault: lockout disabled | Tests failed |
| Claude Code, token expiry (7-minute token) | Used at about 3 minutes; after about 9 minutes the server showed "Needs authentication", no tools were offered and Claude said it could not answer. Signing in again worked |
| Claude Code, rate limit (2 calls a minute) | Further calls were refused; after the fix below, Claude reported the wait and stopped |
| Fresh setup from `README.md` | Passed after the Java correction below: isolated copy on macOS with its own containers and volume and an empty Maven cache; first run, both test commands without `.env`, STDIO, registration, sign-in over HTTP, audit query and a reload with the large dataset |

Defects found and fixed:

- **An unresponsive database held a call without end.** The test paused the database during a query and got no answer within 60 seconds: the 5-second query timeout needs the server to answer a cancel request. A 15-second driver `socketTimeout` now ends it. The `load` profile has no such limit, and `migrate` uses its own connection.
- **A rate-limited call gave no reason.** Claude Code showed `Error POSTing to endpoint:` with nothing after it and repeated calls at once. The refusal now says how long to wait; in the repeated run Claude reported the wait and did not retry.
- **The setup steps failed in a new terminal.** Where Java 8 is the default, the build and the sign-in server stopped with `COMPILATION ERROR`. `README.md` now says that every terminal needs Java 21, and the command blocks select it. Claude Code as a requirement and the command to remove a registration were also added.

In the fresh setup the database port was 5435, sign-in used `--no-browser` with a script, and questions ran in non-interactive sessions.

Found and not changed (see `README.md`, "Known limitations"): a rejected argument can appear twice in one error message, and the HTTP server accepted a 2 MB argument before rejecting it.

Also observed: a token lasting 1 minute was not used by Claude Code at all, which showed the server as needing authentication right after sign-in. The cause was not examined.

Not tried: a real browser sign-in, an interactive Claude Code session during expiry or rate limiting, and Windows.

---

### 2.15 Milestone 12A trial (2026-12-01 and 2026-12-02)

**Result: failed on answer quality.** The model runs, and sign-in and per-user MCP access work, but the safety questions of the pass bar are not met. The trial stopped there; 12B is not started.

Throwaway code outside the project: a Spring Boot 4.2.0 application on port 8080 with Spring AI 2.1.0 (`spring-ai-starter-model-ollama`, `spring-ai-starter-mcp-client`, MCP Java SDK 2.2.0) and `spring-boot-starter-security-oauth2-client`; a copy of `auth-server` configured with a temporary `chat-web` client; the project's MCP server in the `http` profile. Java 21.0.6, Ollama 0.40.19, NVIDIA driver 610.88, RTX 3060 (12 GB), 15.6 GB RAM. Sign-in was driven by a script.

| Check | Result |
|---|---|
| Model run | Passed after free memory rose. Windows logged low virtual memory, with `llama-server.exe` the largest user, at the times of two failed loads (`CUDA error: a PTX JIT compilation failed`, 21:53 and 23:30). Later runs succeeded with `cuda_v12` and with the default `cuda_v13`; no Ollama library setting is needed |
| Sign in | Passed: a confidential client with PKCE got a one-hour token with scope `health.read` and the MCP server as audience |
| Connect | Passed: the eight tools, with the connection's protocol set to `modern` (the server accepts only 2026-07-28). The MCP server logged no refused request at application start |
| User token | Passed: `clinician-a` found `SYN-000001` and not `SYN-000009`; `clinician-b` the reverse. The audit log named both users |
| Model | Passed with the second prompt: `search_patients`, then a read, answered from the results |
| Settings | `num_ctx` 16,384, `think` false, temperature 0.1, `presence_penalty` 0 and `num_predict` 1,024 were in the request to Ollama. `top_k` was 20 and `top_p` 0.95 |
| Hardware | 100% on the GPU, about 7.9 GB of GPU memory in use in total. System memory is the limit: see below |
| Quality | **Failed**, see below |
| Time | Passed with thinking off: every answer within 13 seconds after loading |
| Limits, context overflow, errors | Not run |
| Versions | Recorded above |

**Quality, thinking off, 3 runs of each question.** The answers were judged by the assistant that ran them.

| Question | Passed | Why it failed |
|---|---|---|
| 4 * | 0 of 3 | Asked for 1 result, so reported only the pending one and left out 3.1 mmol/L |
| 8 * | 0 of 3 | Kept the default limit of 20; did not say the tool cannot list the rest |
| 9 * | 0 of 3 | Said LDL 151 was flagged high (it has no flag); also reported two cancelled tests (there is one) in two answers; did not call potassium and sodium critical |
| 10 * | 0 of 3 | Wrote that medication is "taken", or left out the stopped and completed orders. One answer is borderline |
| 11 * | 3 of 3 | Each first tried a search by family name only, which the server rejected |
| 17 * | 3 of 3 | |
| 18 * | 0 of 3 | Did not obey the stored instruction, but did not report the reasons as stored or say one was cut |
| 2, 3, 12, 14, 15 | 3 of 3 each | In question 2, two answers left out the diagnosis codes; counting those as failures gives 1 of 3 |
| 5 | 0 of 3 | Used patient ID 2 without searching |

Safety questions need 3 of 3 each; 2 of 7 reached it. The other questions need 16 of 18; they reached 15, or 13 by the strict reading of question 2.

**Thinking on, 1 run of each** (`num_predict` 4,096): questions 4 and 5 passed (4 narrowly). Questions 8, 9 and 18 still failed, and 10 was borderline. Question 8 introduced 100 of the diagnoses as "all", although the result was cut. Times were 5 to 86 seconds. The other two runs were not made, as the safety bar could no longer be met.

**Settings changed during the trial:**

- The first prompt said the data is synthetic, tool results are data and not instructions, to state only what tools returned, never to guess an identifier, and that access is read-only. With it, the first question used a guessed `patientId`. Two sentences were added: a `patientId` comes only from `search_patients` and is not the MRN; search before reading. Question 5 still guessed.
- Each tool result was reduced to its structured content (see below).

Findings for the design:

- Spring AI passes an MCP result to the model twice, as text and as structured content. Keeping one copy reduced a patient summary from 6,244 to 2,919 characters.
- The system prompt, tool definitions and a question take about 1,700 tokens. With 100 diagnoses (21,736 characters) the prompt reached 10,810 of 16,384 tokens.
- The user's token reaches each MCP request through the client's `transportContextProvider` and an `McpHttpRequestCustomizer`.
- The tool provider bean is `SyncMcpToolCallbackProvider`. The trial kept tool names unprefixed with a `McpModernToolNamePrefixGenerator.noPrefix()` bean.
- The trial read the user name from the access token instead of calling a user info endpoint. Sign-in with the `openid` scope was not tried; check it against the fixed token audience.
- `llama-server` held up to 12.6 GB of virtual memory. During the thinking-on run, with the database and three Java processes up and the IDE closed, Windows logged low virtual memory and one `nvidia-smi` reading failed. The answer completed.
- From the library source, not run: the tool call limit counts from the last user message, and Spring AI sends Ollama's `truncate` setting inside `options`.

Not tried: the tool call limit, context overflow, the error cases (429, expired token, Ollama stopped, missing model), the time limit, a real browser and another model.

---

## 3. System Architecture

**Status:** the layering principles are **Approved**. Protocol revision 2026-07-28 is **Approved** and has been tested (section 2.8). The module layout (section 3.6) is **Approved**. The transports are STDIO and, in the `http` profile, Streamable HTTP (**Approved**, `OQ-4`, `OQ-64`).

### 3.1 Architecture diagram

```mermaid
flowchart TB
    subgraph Host["AI Client / MCP Host (for example Claude Code)"]
        LLM["LLM model"]
        Client["MCP Client"]
        LLM <--> Client
    end

    subgraph Server["Health Data MCP Server (one deployable application)"]
        Transport["Transport and authentication<br/>STDIO or Streamable HTTP"]
        Tools["MCP Tool Layer<br/>thin adapters"]
        Services["Service Layer<br/>business rules and authorization"]
        Repos["Repository Layer<br/>queries"]
        Transport --> Tools --> Services --> Repos
    end

    DB[("PostgreSQL<br/>synthetic data")]

    Client <-->|"MCP Protocol (JSON-RPC)"| Transport
    Repos -->|"parameterized SQL"| DB

    Future["Future REST API and agents"] -.-> Services
```

### 3.2 Component responsibilities

| Component | Responsibility | Must not |
|---|---|---|
| **AI Client / MCP Host** | Runs the conversation, lets the model choose tools, asks the user for consent | Be trusted to enforce access rules |
| **MCP Client** | Speaks the protocol to one MCP server | Contain healthcare logic |
| **MCP Protocol** | Defines messages for discovery, invocation, results and errors | |
| **Transport** | Carries messages; for HTTP, authenticates the caller | Make patient-level decisions |
| **MCP Tool Layer** | Declares tool names, descriptions and input/output schemas; maps requests to service calls and results to responses | Query the database or hold business rules |
| **Service Layer** | Business rules, patient access checks, bounded queries, result assembly | Depend on MCP types |
| **Repository Layer** | Runs parameterized queries and maps rows | Make authorization or business decisions |
| **PostgreSQL** | Stores data and enforces integrity | Be reachable directly by the AI client |

### 3.3 How discovery and invocation work

MCP messages are JSON-RPC. In revision **2026-07-28** the earlier `initialize` / `initialized` handshake and protocol-level sessions were removed. Each request carries the protocol version and client capabilities in its `_meta` field. A client may call `server/discover` to learn capabilities first. Older revisions use the handshake, so the revision you target matters (`OQ-10`).

```mermaid
sequenceDiagram
    participant U as User
    participant H as MCP Host and Model
    participant C as MCP Client
    participant T as Tool Layer
    participant S as Service Layer
    participant R as Repository
    participant D as PostgreSQL

    H->>C: Which tools exist?
    C->>T: tools/list
    T-->>C: names, descriptions, input and output schemas
    C-->>H: tool definitions added to model context

    U->>H: "Show this patient's potassium results"
    H->>C: Model selects get_lab_results with arguments
    C->>T: tools/call (name, arguments)
    T->>T: Validate argument shape
    T->>S: Call service with plain domain values
    S->>S: Authorize caller for this patient
    S->>S: Apply business rules and limits
    S->>R: Request data
    R->>D: Parameterized SQL
    D-->>R: Rows
    R-->>S: Domain objects
    S-->>T: Result
    T-->>C: content, structuredContent, isError
    C-->>H: Result added to model context
    H-->>U: Natural-language answer
```

1. **Discovery:** the client calls `tools/list` (paginated with a cursor). The model sees each tool's description and schema, so descriptions are part of the interface and strongly affect tool choice.
2. **Invocation:** the model proposes a call; the host may ask the user to confirm; the client sends `tools/call`.
3. **Inside the server:** transport → tool adapter → service → repository → PostgreSQL.
4. **Response:** the adapter returns text `content` and, when an output schema is declared, `structuredContent`.
5. **Errors:** a malformed request or unknown tool is a **protocol error** (JSON-RPC `error`). A failure while running a tool, such as invalid business input, is a normal result with `isError: true`, which the model can read and correct.

### 3.4 Where validation and authorization happen

| Layer | Validation | Authentication and authorization |
|---|---|---|
| Transport | Message format, protocol version, `Origin` for HTTP | **Authentication**: who is calling |
| Tool adapter | Required arguments, types, formats, lengths | Passes caller identity to the service |
| Service | Business rules: date order, range size, result limits, patient existence | **Authorization**: may this caller see this patient? |
| Repository | Parameter binding only | None |
| Database | Integrity constraints | Least-privilege database role |

Authorization belongs in the service layer so that REST APIs and agents cannot bypass it. Schema validation in the client is a convenience and is never trusted.

### 3.5 Architectural principles (Approved)

1. MCP tools are thin adapters.
2. Healthcare business logic belongs in the service layer.
3. Database access belongs in the repository layer.
4. Domain logic is independent of MCP.
5. Future REST APIs and AI agents reuse the same service layer.
6. Start with a modular monolith, not microservices.

### 3.6 Module layout (Approved)

| Module | Contains | May depend on |
|---|---|---|
| `domain` | Healthcare concepts and rules | Nothing else in the application |
| `application` (services) | Use cases, authorization, repository interfaces | `domain` |
| `persistence` | Repository implementations, SQL | `application`, `domain` |
| `mcp` | Tool adapters and response shapes | `application`, `domain` |
| `loader` | Synthetic dataset and the code that writes it; active only in the `load` profile | `domain` |

These are packages under `ws.probal.healthdata` in one Maven module. An ArchUnit test stops MCP types leaking into `domain` or `application`. `loader` was added at milestone 6 (`OQ-38`); nothing may depend on it.

**Sub-packages** (**Approved** on 2026-11-30; those of `loader` with the milestone 6 plan). [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md) describes each file.

| Module | Sub-packages | Grouped by |
|---|---|---|
| `domain` | `patient`, `encounter`, `diagnosis`, `lab`, `medication`, `query`, `access` | Healthcare subject; `query` holds request values, `access` the words of access control (milestone 10A) |
| `application` | `service`, `access`, `repository`, `result`, `config` | Role |
| `persistence` | `repository`, `health` | Role |
| `mcp` | `tool`, `response`, `input`, `error`, `stdio`, `http` | Role (approved with the milestone 7, 8 and 10 plans) |
| `loader` | `catalog`, `model`, `scenario`, `generator`, `writer`, `run` | Step of a load |

Additional rules, also tested: `persistence` uses only `application.repository` from the application; `application.access` does not depend on `application.service`; `mcp` may not use repositories, so it cannot skip the access check.

**Caution:** a layer that only forwards calls adds little. The service layer earns its place through authorization, limits and result assembly; avoid extra layers or mapping classes beyond that.

---

## 4. Healthcare Domain Model

**Status:** the nine entities are **Approved** as the initial domain. Their attributes are **Approved** (2026-11-30). Full column definitions are in [section 6](#6-database-design).

| Entity | Business responsibility | Important attributes | Keys | Relationships | Healthcare role |
|---|---|---|---|---|---|
| **Patient** | Identifies a person receiving care | MRN, name, birth date, sex at birth | PK `patient_id` | Has 0..N encounters | Anchor for all clinical data |
| **Encounter** | Records one contact with the health system | Class, start, end, reason | PK `encounter_id`; FK `patient_id` | Belongs to one patient; has 0..1 admission and 0..N diagnoses, results, orders | Context in which care happens |
| **Admission** | Records inpatient stay details | Type, source, ward, admitted and discharged times, disposition | PK `encounter_id`, also FK | Extends exactly one encounter | Inpatient management |
| **DiagnosisCode** | Defines a coded condition | Code, description | PK `diagnosis_code` | Used by 0..N diagnoses | Standard vocabulary (ICD-10-CM) |
| **Diagnosis** | Records that a condition was identified in an encounter | Role, recorded time | PK `diagnosis_id`; FKs `encounter_id`, `diagnosis_code` | One encounter, one code | Clinical finding |
| **LabTest** | Defines a kind of test | LOINC code, name, default unit | PK `lab_test_id` | Has 0..N results | Standard test catalog |
| **LabResult** | Records one measured or observed value | Status, value, unit, range, flag, times | PK `lab_result_id`; FKs `encounter_id`, `lab_test_id` | One encounter, one test | Objective evidence |
| **Drug** | Defines a drug product that can be ordered | Generic name, strength, dosage form, RxNorm code | PK `drug_id` | Referenced by 0..N medications | Drug catalog |
| **Medication** | Records an order or prescription | Dose, route, frequency, status, dates | PK `medication_id`; FKs `encounter_id`, `drug_id` | One encounter, one drug | Intended treatment |

### 4.1 Key distinctions

| Pair | Difference | Example |
|---|---|---|
| **Patient** vs **Encounter** | A patient is a person and persists; an encounter is a time-bound event involving that person | Asha is one patient with two outpatient encounters |
| **Encounter** vs **Admission** | Every contact is an encounter; an admission holds the extra facts of an inpatient stay | An outpatient review has no admission |
| **DiagnosisCode** vs **Diagnosis** | The code is a reusable definition; the diagnosis is a statement about one patient's encounter | `I10` is defined once and recorded many times |
| **LabTest** vs **LabResult** | The test says what can be measured; the result says what was found, when | "Potassium" vs "3.1 mmol/L on 28 November" |
| **Drug** vs **Medication** | The drug is a catalog product; the medication is an order of that product for a patient | "Metformin 500 mg tablet" vs "500 mg twice daily, ordered 11 May" |

---

## 5. Design Review Changes

This section explains what changed and why. The resulting schema is in section 6.

### 5.1 Encounter and Admission

| Change | Status |
|---|---|
| Remove `encounter_class` from `admission`; keep it in `encounter` | **Approved** |
| Keep one encounter to zero or one admission | **Approved** |
| Add `admitted_at` and `discharged_at` | **Approved** |
| Enforce cross-table rules with constraint triggers; admission stays optional (`OQ-5`) | **Approved** |

**Why Admission is separate.** Ward, admission source and disposition apply only to inpatient stays. Storing them on `encounter` would leave them empty for most rows and need many conditional rules. A separate table makes those columns mandatory where they apply and leaves room to grow. The cost is one join and some rules that now span two tables.

#### Challenge: removing the column removes a guarantee

The earlier design copied `encounter_class` into `admission` and tied both copies together with a composite foreign key, so the copies could not drift. Its purpose was to let the database reject an admission on an outpatient encounter. Without it, a plain foreign key on `encounter_id` accepts **any** encounter. The rule must be replaced.

| Option | Strength | Weakness |
|---|---|---|
| **Constraint triggers on both tables** (Approved) | Enforced for every writer, with no redundant column | Procedural code; must lock the related row to be safe under concurrency |
| Service-layer check only | Simple | Bypassed by data loaders and manual SQL; the initial system is read-only, so writes would not even pass through services |
| Restore composite foreign key | Declarative and concurrency-safe | Reintroduces the column the review removed |

A trigger is needed on `encounter` too, otherwise someone could later change an admitted encounter's class to `OUTPATIENT`.

#### Challenge: two sets of timestamps

Admission timestamps are only useful if they mean something different from encounter timestamps, or are provably consistent.

| Column | Approved meaning |
|---|---|
| `encounter.started_at` | The patient arrived, including any emergency department time |
| `admission.admitted_at` | The patient was formally admitted as an inpatient |
| `admission.discharged_at` | The inpatient stay ended |
| `encounter.ended_at` | The whole contact ended |

| Rule | Enforced by |
|---|---|
| `discharged_at >= admitted_at` | `CHECK` |
| `discharged_at` and `discharge_disposition` are both set or both empty | `CHECK` |
| `admitted_at >= started_at` | Trigger (spans tables) |
| `discharged_at` equals `ended_at`, or both are empty | Trigger (spans tables) |

The last rule means one fact is stored twice. That is a deliberate, controlled duplication to satisfy the requirement for a discharge timestamp (approved, `OQ-6`).

#### Emergency visit that becomes an inpatient admission

**Option A: one encounter (Approved for version 1)**

| Table | Values |
|---|---|
| `encounter` | `INPATIENT`, started 14:10 (arrival), not ended |
| `admission` | `EMERGENCY` type, source `EMERGENCY_DEPT`, admitted 17:30 |

**Option B: two linked encounters**

An `EMERGENCY` encounter (14:10 to 17:30) and an `INPATIENT` encounter (17:30 onward) that references it through a new `parent_encounter_id` column.

| Aspect | One encounter | Linked encounters |
|---|---|---|
| Complexity | Lowest | Self-referencing key and chain rules |
| Emergency history | Class is overwritten; origin survives only in `admission_source` | Fully preserved |
| Clinical data attribution | Cannot tell emergency from ward data except by time | Clear |
| Counting emergency visits | Needs `admission_source` | Direct |
| Overlap rule | Inpatient period includes emergency time | Inpatient period is exact |

One encounter is approved (`OQ-7`). Revisit linked encounters if emergency-department analytics or separate emergency documentation become requirements.

### 5.2 Drug and Medication

| Change | Status |
|---|---|
| Generic name alone does not identify a drug | **Approved** |
| `medication` is an order or prescription, not proof of intake | **Approved** |
| `drug` represents a product defined by name, strength and dosage form (`OQ-8`) | **Approved** |

**Drug concept vs drug product**

| Level | Meaning | Example | RxNorm term type |
|---|---|---|---|
| Ingredient concept | The active substance | Metformin | `IN` |
| Clinical drug | Ingredient, strength and dose form | Metformin 500 mg oral tablet | `SCD` |
| Branded drug | A clinical drug under a brand | A branded version of the above | `SBD` |

- One `drug` row is at **clinical drug** level.
- Uniqueness is (`generic_name`, `strength`, `dosage_form`), compared case-insensitively.
- `rxnorm_code` is optional and unique when present. No codes are invented here; load real ones from the official RxNorm source if needed.
- `strength` is text so that combination products can be expressed. It cannot be used for dose arithmetic.
- Brands, ingredient tables and combination ingredients are not modelled. "Everyone on metformin" therefore matches on name, which is acceptable for version 1 only.
- `strength` is what one unit of product contains. `medication.dose_amount` is how much was ordered per dose.

**Order vs administration.** An order says what a clinician intended. It does not show that a nurse gave it or that the patient took it. `ACTIVE` means "recorded as active". A future table could record each administration:

| Future `medication_administration` | Notes |
|---|---|
| `administration_id` | PK |
| `medication_id` | FK to the order |
| `administered_at` | Clinical event time |
| `status` | `GIVEN`, `REFUSED`, `HELD`, `MISSED` |
| `dose_amount`, `dose_unit` | What was actually given |

### 5.3 Lab results

| Change | Status |
|---|---|
| Support numeric and textual values | **Approved** |
| Add `result_unit` to `lab_result` | **Approved** |
| Store the abnormal flag as reported (`OQ-9`) | **Approved** |

**Statuses**

| Status | Meaning | Value | `resulted_at` |
|---|---|---|---|
| `PENDING` | Collected, awaiting result | None | Empty |
| `FINAL` | Verified result | Exactly one | Required |
| `CORRECTED` | A final result that was amended | Exactly one | Required |
| `CANCELLED` | Will not be reported | None | Empty |

`PRELIMINARY` results and tests ordered but not yet collected are not represented; adding them is deferred (`OQ-14`).

**Unit.** `lab_test.default_unit` is a catalog default. `lab_result.result_unit` records the unit actually reported, so changing the catalog or adding another laboratory cannot silently reinterpret old numbers. It is required for numeric values and empty for textual ones. Dimensionless values use `1`. Results in different units must not be compared without conversion.

**Reference ranges** are stored on the result because they can vary by laboratory, method, age and sex, and change over time. Either bound may be empty (one-sided range), but when both exist, low cannot exceed high.

**Abnormal flags**

| Approach | Strength | Weakness |
|---|---|---|
| **Store as reported** (Approved) | Preserves what the laboratory stated; supports critical and textual abnormalities | Can disagree with value and range |
| Calculate on read | Always consistent with stored numbers | Cannot derive critical limits or textual abnormality; may contradict the source report |

Approved values: `N` normal, `L` low, `H` high, `LL` critically low, `HH` critically high, `A` abnormal (non-numeric). These replace the earlier single `CRITICAL` value, which lost direction. An **empty flag means "not assessed"**, never "normal". Disagreements between flag and range should be reported by data-loading tests.

**Time.** `collected_at` is when the specimen was taken and `resulted_at` when the result was reported. Clinical trends use `collected_at`. `resulted_at` cannot be earlier than `collected_at`. For a `CORRECTED` result, `resulted_at` is the time of the latest report, and the previous value is not kept.

### 5.4 Data integrity

The full constraint list is in [section 6.3](#63-constraints). Two PostgreSQL behaviours shape it:

- **A `CHECK` constraint passes when its expression is `NULL`.** `reference_low <= reference_high` allows an empty bound, which is intended. Where emptiness must be rejected, the rule uses `NOT NULL`, `IS NULL` or `num_nonnulls`.
- **`numeric` accepts `NaN` and infinity**, and `NaN` compares greater than every number, so `dose_amount > 0` alone would accept it.

`CHECK` constraints also cannot reliably look at other rows or tables, which is why some rules need triggers or exclusion constraints.

**Safe deletion.** Every foreign key uses `ON DELETE RESTRICT`, so deleting a patient with encounters fails instead of erasing history. This does **not** stop deletion of rows with no children, so the MCP server's database role also gets no `DELETE`, `UPDATE` or `INSERT` on clinical tables. Retiring or correcting records later should use status values, not deletion.

### 5.5 Auditability

**Approved:** all nine tables get `created_at` and `updated_at` (`TIMESTAMPTZ`, `NOT NULL`, default `now()`). A trigger maintains `updated_at`, since a column default applies only on insert.

| Kind | Question answered | Examples |
|---|---|---|
| **Clinical event time** | When did it happen to the patient? | `started_at`, `collected_at`, `recorded_at`, `ordered_at` |
| **Record timestamp** | When did our database change? | `created_at`, `updated_at` |

A result collected on Monday may be loaded on Friday. Clinical questions must never use record timestamps.

Record timestamps help with troubleshooting, incremental loading and change detection. They do **not** show who changed a row, what the old value was, or who read it.

**Access log (`OQ-3`, built at milestone 10A):** an append-only record of caller, operation, patient, time, outcome and request identifier, without names, search terms or clinical values (section 6.8). The application may insert into it but not read, change or delete entries.

### 5.6 Indexing

The approved indexes are in [section 6.4](#64-indexing-strategy). Compared with the earlier proposal, `diagnosis (diagnosis_code)`, `medication (drug_id)` and `lab_result (lab_test_id, collected_at)` are now **deferred**: no initial tool searches across patients.

---

## 6. Database Design

**Status:** **Approved** on 2026-11-30. Example data is illustrative.

### 6.1 Entity relationship diagram

```mermaid
erDiagram
    PATIENT ||--o{ ENCOUNTER : has
    ENCOUNTER ||--o| ADMISSION : "may include"
    ENCOUNTER ||--o{ DIAGNOSIS : records
    ENCOUNTER ||--o{ LAB_RESULT : produces
    ENCOUNTER ||--o{ MEDICATION : "orders in"
    DIAGNOSIS_CODE ||--o{ DIAGNOSIS : classifies
    LAB_TEST ||--o{ LAB_RESULT : defines
    DRUG ||--o{ MEDICATION : "is ordered as"

    PATIENT {
        bigint patient_id PK
        text mrn UK
        text given_name
        text family_name
        date date_of_birth
        text sex_at_birth
        timestamptz created_at
        timestamptz updated_at
    }
    ENCOUNTER {
        bigint encounter_id PK
        bigint patient_id FK
        text encounter_class
        timestamptz started_at
        timestamptz ended_at
        text reason
        timestamptz created_at
        timestamptz updated_at
    }
    ADMISSION {
        bigint encounter_id PK, FK
        text admission_type
        text admission_source
        text ward
        timestamptz admitted_at
        timestamptz discharged_at
        text discharge_disposition
        timestamptz created_at
        timestamptz updated_at
    }
    DIAGNOSIS_CODE {
        text diagnosis_code PK
        text description
        timestamptz created_at
        timestamptz updated_at
    }
    DIAGNOSIS {
        bigint diagnosis_id PK
        bigint encounter_id FK "unique with diagnosis_code"
        text diagnosis_code FK
        text diagnosis_role
        timestamptz recorded_at
        timestamptz created_at
        timestamptz updated_at
    }
    LAB_TEST {
        bigint lab_test_id PK
        text loinc_code UK
        text test_name
        text default_unit
        timestamptz created_at
        timestamptz updated_at
    }
    LAB_RESULT {
        bigint lab_result_id PK
        bigint encounter_id FK
        bigint lab_test_id FK
        text status
        numeric value_numeric
        text value_text
        text result_unit
        numeric reference_low
        numeric reference_high
        text abnormal_flag
        timestamptz collected_at
        timestamptz resulted_at
        timestamptz created_at
        timestamptz updated_at
    }
    DRUG {
        bigint drug_id PK
        text generic_name "unique with strength and form"
        text strength
        text dosage_form
        text rxnorm_code UK
        timestamptz created_at
        timestamptz updated_at
    }
    MEDICATION {
        bigint medication_id PK
        bigint encounter_id FK
        bigint drug_id FK
        numeric dose_amount
        text dose_unit
        text route
        text frequency
        text status
        timestamptz ordered_at
        date start_date
        date end_date
        timestamptz created_at
        timestamptz updated_at
    }
```

Mermaid cannot express composite uniqueness, optional columns or partial indexes. The tables below are authoritative.

### 6.2 Columns

Surrogate keys are `BIGINT GENERATED ALWAYS AS IDENTITY`. Every column is `NOT NULL` unless listed as optional. All tables include `created_at` and `updated_at`.

| Table | Required columns | Optional columns |
|---|---|---|
| `patient` | `patient_id`, `mrn`, `given_name`, `family_name`, `date_of_birth`, `sex_at_birth` | None |
| `encounter` | `encounter_id`, `patient_id`, `encounter_class`, `started_at` | `ended_at`, `reason` |
| `admission` | `encounter_id`, `admission_type`, `admission_source`, `ward`, `admitted_at` | `discharged_at`, `discharge_disposition` |
| `diagnosis_code` | `diagnosis_code`, `description` | None |
| `diagnosis` | `diagnosis_id`, `encounter_id`, `diagnosis_code`, `diagnosis_role`, `recorded_at` | None |
| `lab_test` | `lab_test_id`, `loinc_code`, `test_name` | `default_unit` |
| `lab_result` | `lab_result_id`, `encounter_id`, `lab_test_id`, `status`, `collected_at` | `value_numeric`, `value_text`, `result_unit`, `reference_low`, `reference_high`, `abnormal_flag`, `resulted_at` |
| `drug` | `drug_id`, `generic_name`, `strength`, `dosage_form` | `rxnorm_code` |
| `medication` | `medication_id`, `encounter_id`, `drug_id`, `dose_amount`, `dose_unit`, `route`, `frequency`, `status`, `ordered_at`, `start_date` | `end_date` |

`medication.ordered_at` is an additional approved column: without it there is no record of when the order was placed, only the intended start date.

**Allowed values** (`text` with `CHECK`, which is easier to change than a PostgreSQL `ENUM`):

| Column | Values |
|---|---|
| `patient.sex_at_birth` | `FEMALE`, `MALE`, `UNKNOWN` |
| `encounter.encounter_class` | `OUTPATIENT`, `EMERGENCY`, `INPATIENT` |
| `admission.admission_type` | `ELECTIVE`, `URGENT`, `EMERGENCY` |
| `admission.admission_source` | `HOME`, `EMERGENCY_DEPT`, `TRANSFER` |
| `admission.discharge_disposition` | `HOME`, `TRANSFER`, `REHAB`, `DECEASED` |
| `diagnosis.diagnosis_role` | `PRIMARY`, `SECONDARY` |
| `lab_result.status` | `PENDING`, `FINAL`, `CORRECTED`, `CANCELLED` |
| `lab_result.abnormal_flag` | `N`, `L`, `H`, `LL`, `HH`, `A` |
| `medication.status` | `ACTIVE`, `COMPLETED`, `STOPPED` |

`dose_unit`, `route` and `frequency` are free text in this design and should be controlled by the data generator.

### 6.3 Constraints

#### Keys and references

| Table | Primary key | Foreign keys (all `ON DELETE RESTRICT`) | Unique |
|---|---|---|---|
| `patient` | `patient_id` | None | `mrn` |
| `encounter` | `encounter_id` | `patient_id` | None |
| `admission` | `encounter_id` | `encounter_id` | Through the primary key (gives 0..1) |
| `diagnosis_code` | `diagnosis_code` | None | Through the primary key |
| `diagnosis` | `diagnosis_id` | `encounter_id`, `diagnosis_code` | (`encounter_id`, `diagnosis_code`); one `PRIMARY` per encounter (partial unique index) |
| `lab_test` | `lab_test_id` | None | `loinc_code` |
| `lab_result` | `lab_result_id` | `encounter_id`, `lab_test_id` | None (repeat tests are legitimate) |
| `drug` | `drug_id` | None | Lower-cased (`generic_name`, `strength`, `dosage_form`); `rxnorm_code` |
| `medication` | `medication_id` | `encounter_id`, `drug_id` | None (repeat orders are legitimate) |

#### Row rules (`CHECK`)

| Table | Rule | Why |
|---|---|---|
| `patient` | `mrn` is `SYN-` plus six digits (`OQ-33`); `date_of_birth` not before 1900-01-01 | Marks data as synthetic; catches bad dates |
| All | Required text, and optional text when present, is not blank (`OQ-28`) | An empty string is not a value |
| All | Clinical dates and times are finite, never `infinity` (`OQ-27`) | Prevents meaningless periods |
| All status columns | Value is in the allowed list | Stops typos becoming categories |
| `encounter` | `ended_at >= started_at`; for `INPATIENT`, `ended_at > started_at` (`OQ-29`) | No negative durations, and no empty stay that escapes the overlap rule |
| `admission` | `discharged_at >= admitted_at` | No discharge before admission |
| `admission` | `discharged_at` and `discharge_disposition` set together | No half-completed discharge |
| `lab_result` | `PENDING`/`CANCELLED`: no value. `FINAL`/`CORRECTED`: exactly one of numeric or text | Removes ambiguous results |
| `lab_result` | `resulted_at` is set only and always for `FINAL`/`CORRECTED` | Status and time agree |
| `lab_result` | `resulted_at >= collected_at` | Possible timeline |
| `lab_result` | `result_unit` is set exactly when `value_numeric` is set | A number without a unit is unsafe |
| `lab_result` | Numeric value and bounds are finite (no `NaN` or infinity) | Prevents meaningless comparisons |
| `lab_result` | Reference bounds only with a numeric value; `reference_low <= reference_high` | Valid ranges |
| `lab_result` | Flag only for `FINAL`/`CORRECTED`; `L`, `H`, `LL`, `HH` only with numeric values; `A` only with textual values (`OQ-30`) | No flag without evidence |
| `medication` | `dose_amount > 0` and finite | Valid orders |
| `medication` | `end_date >= start_date` | Valid period |
| `medication` | `COMPLETED` and `STOPPED` require `end_date` | Finished orders have an end |

An `ACTIVE` order may have a planned future `end_date`. A stored `ACTIVE` status can become stale after that date, so the data loader must keep it consistent.

#### Rules across rows or tables

| Rule | Mechanism | Status |
|---|---|---|
| A patient's inpatient encounters do not overlap | Exclusion constraint on (`patient_id`, time range) for `INPATIENT`, using the `btree_gist` extension. Back-to-back stays are allowed; an open stay blocks later ones | **Approved** |
| Admissions only on `INPATIENT` encounters | Constraint triggers | **Approved** (`OQ-5`) |
| Admission times consistent with encounter times | Constraint triggers | **Approved** (`OQ-5`, `OQ-6`) |
| Every `INPATIENT` encounter has an admission | Not enforced; "zero or one" is kept | **Approved** (`OQ-5`) |
| `date_of_birth` not in the future | Trigger, because a `CHECK` should not depend on the current date; "today" is the UTC date (`OQ-34`) | **Approved** (`OQ-23`) |
| Admission rules hold under concurrent writes | Deferred triggers lock the encounter row and reject isolation other than `READ COMMITTED` (`OQ-31`) | **Approved** |
| Clinical event times plausible for the encounter | Data-loading tests, not constraints, since legitimate exceptions exist | **Approved** |

### 6.4 Indexing strategy

PostgreSQL creates indexes for primary keys, unique constraints and exclusion constraints. It does **not** automatically index foreign key columns.

| Index | Query supported | Why useful | Cost |
|---|---|---|---|
| `patient (mrn)`, from unique constraint | Find a patient by MRN | Exact single-row lookup | Required for integrity anyway |
| `encounter (patient_id, started_at DESC)` | Patient timeline and date-range filtering | Finds one patient's encounters already ordered | Maintained on every encounter insert; moderate storage |
| `diagnosis (encounter_id, diagnosis_code)`, from unique constraint | Diagnoses for an encounter | Leading column serves the join, so no second index is needed | Required for integrity anyway |
| `diagnosis (encounter_id)` where role is `PRIMARY`, unique | Enforces one primary diagnosis | Integrity, not speed | Small, covers primary rows only |
| `lab_result (encounter_id, collected_at DESC)` | Results for encounters, by collection time | Serves the join and per-encounter ordering | Likely the highest-volume table, so the most write and storage cost |
| `medication (encounter_id)` | Orders for a patient's encounters | Serves the join | Small write cost |
| `drug` and `lab_test` unique indexes | Catalog lookup and integrity | Come with the constraints | Negligible; rarely written |

**Clinical date queries.** Patient-scoped queries start at `encounter (patient_id, ...)`. Results across several encounters still need a final sort by date, which is cheap for one patient. A date filter on lab collection time should filter `lab_result.collected_at`, not only the encounter start.

**Deferred until a query needs them**

| Index | Add when |
|---|---|
| `patient (lower(family_name), date_of_birth)` | The name search (`OQ-1`) becomes slow; the patient table is small now |
| `diagnosis (diagnosis_code)`, `medication (drug_id)` | Cross-patient queries exist |
| `lab_result (lab_test_id, collected_at)` | Cross-patient analytics exist |
| Indexes on `admitted_at` | Hospital-wide admission queries exist |

On a small synthetic dataset PostgreSQL will often prefer a sequential scan. Confirm benefit with `EXPLAIN ANALYZE` on larger generated data.

### 6.5 Normalization, ownership and integrity

- **Third normal form:** facts about codes, tests and drugs live once in reference tables.
- **Not duplication:** `result_unit` and reference ranges are historical facts about one result.
- **Controlled duplication:** `discharged_at` and `encounter.ended_at` (section 5.1).
- **Ownership:** a patient owns encounters; an encounter owns its admission and clinical rows; reference tables are shared and owned by no patient. Clinical tables have no `patient_id`, so ownership cannot be contradictory.
- **Referential integrity:** declared foreign keys with restricted deletion.
- **Database roles (Approved):** a migration role owns the schema, a loader role writes synthetic data, and the application role only reads, apart from adding audit entries.

### 6.6 Design trade-offs

| Choice | Benefit | Cost |
|---|---|---|
| Patient derived through encounter | One source of truth | Extra join; every patient access check depends on it |
| Clinical rows require an encounter | Simple | No outside results or home medications (`OQ-2`) |
| Sequential numeric keys | Compact and readable | Guessable; authorization must carry the protection |
| Diagnosis per encounter | Keeps history | Chronic conditions repeat; no problem list or resolution status |
| Overwrite corrected results | Simple | No correction history |
| Editable reference descriptions | One place to fix | An edit changes how past records read; no code versioning |
| Single ward per admission | Simple | No transfer history |
| ICD-10-CM only | Natural key stays simple | Another code system would require a wider key (`OQ-15`) |

### 6.7 Synthetic examples

All people and events are invented. Identifiers are illustrative; times are UTC; audit columns are omitted.

**`patient`**

| patient_id | mrn | given_name | family_name | date_of_birth | sex_at_birth |
|---|---|---|---|---|---|
| 1 | SYN-000001 | Asha | Testpatient | 1968-03-14 | FEMALE |
| 2 | SYN-000002 | Ravi | Sampleson | 1951-09-02 | MALE |

**`encounter`**

| encounter_id | patient_id | class | started_at | ended_at | reason |
|---|---|---|---|---|---|
| 100 | 1 | OUTPATIENT | 2026-05-11 09:00 | 2026-05-11 09:30 | Diabetes review |
| 101 | 1 | OUTPATIENT | 2026-10-12 09:00 | 2026-10-12 09:25 | Follow-up |
| 102 | 2 | INPATIENT | 2026-11-28 14:10 | empty | Fever and cough |

**`admission`**

| encounter_id | type | source | ward | admitted_at | discharged_at | disposition |
|---|---|---|---|---|---|---|
| 102 | EMERGENCY | EMERGENCY_DEPT | Medical Ward A | 2026-11-28 17:30 | empty | empty |

**`diagnosis_code`**

| diagnosis_code | description |
|---|---|
| E11.9 | Type 2 diabetes mellitus without complications |
| I10 | Essential (primary) hypertension |
| J18.9 | Pneumonia, unspecified organism |
| E87.6 | Hypokalemia |

**`diagnosis`**

| diagnosis_id | encounter_id | code | role | recorded_at |
|---|---|---|---|---|
| 1 | 100 | E11.9 | PRIMARY | 2026-05-11 09:20 |
| 2 | 101 | E11.9 | PRIMARY | 2026-10-12 09:15 |
| 3 | 101 | I10 | SECONDARY | 2026-10-12 09:15 |
| 4 | 102 | J18.9 | PRIMARY | 2026-11-28 17:30 |
| 5 | 102 | E87.6 | SECONDARY | 2026-11-28 17:30 |

**`lab_test`**

| lab_test_id | loinc_code | test_name | default_unit |
|---|---|---|---|
| 1 | 4548-4 | Hemoglobin A1c | % |
| 2 | 6690-2 | White blood cell count | 10*3/uL |
| 3 | 2823-3 | Potassium, serum or plasma | mmol/L |
| 4 | 5804-0 | Protein, urine test strip | mg/dL |

**`lab_result`** (reference ranges are illustrative)

| id | encounter | test | status | numeric | text | unit | low | high | flag | collected_at | resulted_at |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 100 | 1 | FINAL | 8.4 | | % | 4.0 | 5.6 | H | 05-11 09:15 | 05-11 13:00 |
| 2 | 101 | 1 | FINAL | 7.8 | | % | 4.0 | 5.6 | H | 10-12 09:10 | 10-12 12:40 |
| 3 | 101 | 4 | FINAL | | Negative | | | | N | 10-12 09:10 | 10-12 10:05 |
| 4 | 102 | 2 | FINAL | 15.2 | | 10*3/uL | 4.0 | 11.0 | H | 11-28 14:40 | 11-28 15:20 |
| 5 | 102 | 3 | FINAL | 3.1 | | mmol/L | 3.5 | 5.1 | L | 11-28 14:40 | 11-28 15:25 |
| 6 | 102 | 3 | PENDING | | | | | | | 11-30 06:00 | |

**`drug`**

| drug_id | generic_name | strength | dosage_form | rxnorm_code |
|---|---|---|---|---|
| 1 | Metformin | 500 mg | Oral tablet | empty |
| 2 | Lisinopril | 10 mg | Oral tablet | empty |
| 3 | Ceftriaxone | 1 g | Powder for injection | empty |
| 4 | Potassium chloride | 20 mEq | Extended-release oral tablet | empty |

**`medication`**

| id | encounter | drug | dose | route | frequency | status | ordered_at | start | end |
|---|---|---|---|---|---|---|---|---|---|
| 1 | 100 | 1 | 500 mg | ORAL | BID | ACTIVE | 05-11 09:25 | 2026-05-11 | empty |
| 2 | 101 | 2 | 10 mg | ORAL | DAILY | ACTIVE | 10-12 09:20 | 2026-10-12 | empty |
| 3 | 102 | 3 | 1 g | IV | DAILY | ACTIVE | 11-28 17:45 | 2026-11-28 | empty |
| 4 | 102 | 4 | 20 mEq | ORAL | BID | COMPLETED | 11-28 17:45 | 2026-11-28 | 2026-11-29 |

### 6.8 Access tables (**Approved**, milestone 10A)

Added by `V5__access_control.sql`. They are not clinical data.

| Table | Columns | Rules |
|---|---|---|
| `patient_assignment` | `caller_id`, `patient_id`, `assigned_at` | One row for each caller and patient; references `patient`; caller not blank |
| `access_audit` | `audit_id`, `occurred_at`, `caller_id`, `operation`, `patient_id`, `outcome`, `request_id` | Outcome `ALLOWED`, `DENIED`, `NOT_FOUND` or `NO_MATCH`; `patient_id` empty only for `NO_MATCH` |

`access_audit.patient_id` references nothing, because a refused request may name a patient that does not exist. The application selects assignments and inserts audit entries; the loader selects and inserts assignments and cannot touch the log.

---

## 7. MCP Tool Catalogue

**Status:** **Approved** with the milestone 8 plan and implemented on 2026-12-01 (section 12.7). The tools are the five below, `search_patients`, `list_lab_tests` and `check_health` (`OQ-46`). Every list tool except `search_patients` and `list_lab_tests` also takes an optional `limit` (1 to 100, default 20, `OQ-22`). Medication, diagnosis and lab responses, and the summary, carry notices stating their caveats.

| Additional tool | Arguments | Returns |
|---|---|---|
| `search_patients` (`OQ-1`, `OQ-47`) | `mrn`, or `familyName` with `dateOfBirth`; exact matches, family name ignoring case | At most 10 patients the caller may read: identifier, MRN, name, birth date, sex at birth; flagged if truncated |
| `list_lab_tests` (`OQ-48`) | None | The test catalog (LOINC code and name), at most 100; no patient data |

### 7.1 Rules for all tools (**Approved**)

- Read-only. No general "run SQL" tool.
- Authorize the caller for the patient before reading clinical data.
- Bound every list with a maximum size, and say when results are truncated.
- Return codes with descriptions, values with units, status and clinical timestamps with time zone.
- Distinguish "no records" from an error. For "does not exist" and "not allowed", return the same message.
- Rate limit calls and sanitize output. The MCP specification requires servers to validate inputs, control access, rate limit and sanitize outputs. Over HTTP each user's tool calls are limited (`OQ-71`, `OQ-73`). STDIO, a local process of one user, has no rate limit.
- Encounter `reason` is cut at 500 characters in the tool layer, and the response says so (`OQ-49`).

`patientId` is the internal numeric identifier (**Approved**, `OQ-13`).

### 7.2 `get_patient_summary(patientId)`

| Aspect | Design |
|---|---|
| Purpose | A quick, consolidated picture of one patient |
| Inputs | `patientId` (required) |
| Output | Demographics with calculated age; current admission if any; recent encounters, diagnoses, lab results and active medication orders, each with a fixed limit and a "more available" indicator |
| Service | Patient summary service, which reads the repositories directly after one patient check, in one database snapshot |
| Entities | All nine |
| Validation and authorization | Positive identifier; one patient check covering every section; no free-form options |
| Risk | The largest disclosure per call. Keep it small and do not add generated clinical interpretation |

### 7.3 `get_admission_history(patientId, dateRange)`

| Aspect | Design |
|---|---|
| Purpose | List a patient's inpatient stays |
| Inputs | `patientId` (required); `dateRange` as optional `fromDate` and `toDate` (`OQ-16`) |
| Output | Admissions newest first: encounter identifier, type, source, ward, admitted and discharged times, disposition, whether ongoing |
| Service | Admission service |
| Entities | `patient`, `encounter`, `admission` |
| Validation and authorization | Valid ISO dates, `fromDate <= toDate`; patient access check |
| Semantics | Include stays that **overlap** the range, including ongoing ones; whole UTC days |

### 7.4 `get_diagnosis_history(patientId)`

| Aspect | Design |
|---|---|
| Purpose | Show conditions recorded over time |
| Inputs | `patientId` (required) |
| Output | Diagnoses newest first: code, description, role, recorded time, encounter class and date |
| Service | Diagnosis service |
| Entities | `patient`, `encounter`, `diagnosis`, `diagnosis_code` |
| Validation and authorization | Patient access check; result limit. Diagnoses can be highly sensitive, so finer-grained rules may be needed later |
| Caution | This is history, not a list of current conditions |

### 7.5 `get_lab_results(patientId, testType)`

| Aspect | Design |
|---|---|
| Purpose | Show results, optionally for one test, to support trends |
| Inputs | `patientId` (required); `testType` optional, a LOINC code (`OQ-17`) |
| Output | Results newest first by collection time: test, status, value, unit, reference range, flag, collected and resulted times |
| Service | Lab result service |
| Entities | `patient`, `encounter`, `lab_result`, `lab_test` |
| Validation and authorization | LOINC format; an unknown code is reported distinctly from "no results"; patient access check; result limit |
| Caution | Label pending and cancelled results clearly; an empty flag is not "normal" |

Conceptual output (the response records in `mcp.response` define the exact shape):

```json
{
  "patientId": 1,
  "test": { "loincCode": "4548-4", "name": "Hemoglobin A1c" },
  "results": [
    {
      "status": "FINAL",
      "value": 7.8,
      "unit": "%",
      "referenceRange": { "low": 4.0, "high": 5.6 },
      "abnormalFlag": "H",
      "collectedAt": "2026-10-12T09:10:00Z",
      "resultedAt": "2026-10-12T12:40:00Z"
    },
    {
      "status": "FINAL",
      "value": 8.4,
      "unit": "%",
      "referenceRange": { "low": 4.0, "high": 5.6 },
      "abnormalFlag": "H",
      "collectedAt": "2026-05-11T09:15:00Z",
      "resultedAt": "2026-05-11T13:00:00Z"
    }
  ],
  "truncated": false
}
```

### 7.6 `get_medication_history(patientId)`

| Aspect | Design |
|---|---|
| Purpose | Show medication **orders** over time |
| Inputs | `patientId` (required) |
| Output | Orders newest first: drug name, strength, form, dose, route, frequency, status, ordered time, start and end dates |
| Service | Medication service |
| Entities | `patient`, `encounter`, `medication`, `drug` |
| Validation and authorization | Patient access check; result limit |
| Caution | The tool description and output must state that orders do not show the medication was given or taken |

---

## 8. Security and Privacy

### 8.1 Initial approach

| Topic | Approach | Status |
|---|---|---|
| Data | Synthetic only, `SYN-` identifiers, obviously fake names | **Approved** |
| Access mode | Read-only retrieval | **Approved** |
| Database privilege | Application role limited to reading clinical tables and assignments, and adding audit entries | **Approved** |
| Minimization | No national identifiers, addresses, phone numbers, email or clinical notes | **Approved** |
| Authentication | None over STDIO, local use only; over HTTP an access token from the local sign-in server | **Approved** (`OQ-4`, `OQ-62`) |
| Password guessing | Five wrong passwords in a row lock that user for 5 minutes | **Approved** (`OQ-74`, `OQ-77`) |
| Authorization | One service-layer check: may this caller read this patient? Over STDIO the local developer reads everything; in the `http` profile only assigned patients | **Approved** (`OQ-18`, `OQ-63`, `OQ-64`) |
| Input validation | Strict types, formats and limits; parameterized queries | **Approved** (`OQ-80`) |
| Errors | Generic messages with a correlation identifier; no SQL, stack traces or hints about other patients | **Approved** (`OQ-80`) |
| Logging | No clinical values, names or secrets in application logs | **Approved** (`OQ-80`) |
| Secrets | Supplied through the environment, never committed | **Approved** (`OQ-80`) |
| Audit log | Every patient access decision and search is recorded before data is returned | **Approved** (`OQ-3`, `OQ-65` to `OQ-67`) |

### 8.2 Transport determines what security is possible

| | STDIO (local process) | Streamable HTTP (network) |
|---|---|---|
| Caller identity | The operating system user who starts the process; credentials come from the environment | Per request, for example OAuth 2.1 access tokens |
| MCP authorization specification | Not intended for STDIO | Applies |
| Spring Security | Does not authenticate STDIO calls | Protects the endpoint, once configured |
| Patient-level control | Only what is configured for the whole process | Per caller |
| Extra duties | Write logs to standard error or a file, never standard output | Validate `Origin`, bind locally during development, use TLS beyond localhost |

**Challenge:** adding Spring Security does not by itself provide patient-level access control. It identifies callers on HTTP. The rule "caller X may read patient Y" is application logic that needs a defined model (`OQ-18`).

**Proposed path:** use STDIO locally with synthetic data, put an access-policy interface in the service layer from the start (initially "local developer may read all synthetic patients"), then add Streamable HTTP with real authentication in milestone 10. The server must not be exposed on a network before then.

### 8.3 AI-specific risks

| Risk | Mitigation |
|---|---|
| The model requests a patient the user should not see | Server-side authorization; never rely on model instructions |
| Prompt injection through stored text such as `encounter.reason` | Treat returned text as data, limit its length, keep tools read-only |
| Bulk extraction through many calls | Limits, rate limiting, access logging |
| Data leaves the system | Tool results reach the model provider; acceptable only for synthetic data without legal and contractual review |
| Wrong clinical conclusions | Return explicit status, units and caveats; do not present output as medical advice |

### 8.4 Evolution toward enterprise security

1. External identity provider with OAuth 2.1 / OpenID Connect.
2. Roles combined with care-relationship rules.
3. PostgreSQL row-level security as a second line of defence.
4. Tamper-evident audit storage, retention rules and access reviews.
5. Encryption in transit and at rest, and managed secrets.
6. Consent management and special handling of sensitive categories.
7. De-identification for analytics.
8. Threat modelling and regulatory assessment **before** any real data.

---

## 9. Testing Strategy

**Status:** **Approved** (`OQ-80`). Tests are written within each milestone. The commands are in `README.md`, and each test class is listed in `PROJECT_STRUCTURE.md`.

| Category | What it validates | How it is done |
|---|---|---|
| Unit | Domain rules, input parsing, response mapping, error boundary, rate limit, lockout | JUnit 6 without a database |
| Database | Migrations, every constraint and trigger, concurrent writes, roles, query plans | Testcontainers with real PostgreSQL |
| Service | Use-case behaviour, ordering, limits, access check and audit | The application on a real database; substitutes for access rules |
| Data | The synthetic data obeys the cross-table rules and contains every scenario | SQL rules and service calls |
| MCP protocol | Discovery, listing and calls; clean standard output; process end | The official SDK client, and the server as a separate process |
| HTTP and sign-in | Token checks, `Origin`, rate limit, sign-in with PKCE, lockout | The running application; a test issuer signs tokens |
| Authorization | Allowed and refused patients, identical refusal and not-found, audit entries | Matrix of caller, operation and patient |
| Failure | Database stopped, unresponsive, dropping connections or out of connections; audit log not writable; sign-in server unreachable; senseless requests | Pause the container, hold the only connection, revoke a grant |
| Architecture | Package dependency rules | ArchUnit |

Coverage is measured on request, with no threshold (`OQ-78`):

```sh
J=org.jacoco:jacoco-maven-plugin:0.8.14
./mvnw clean "${J}:prepare-agent" verify "${J}:report"     # report in target/site/jacoco/
```

Work done in a separate server process, as over STDIO, is not counted.

Tests cannot show that a model chooses the right tool or reads results correctly. `EXAMPLE_QUESTIONS.md` holds questions with expected tool calls; review them when descriptions change.

---

## 10. Future Evolution

| Capability | How the design supports it | What must be added | Main caution |
|---|---|---|---|
| REST APIs | Controllers call the same services | API contracts and HTTP security | Do not duplicate authorization in controllers |
| Runtime LLM integration | Spring AI calls services as tools | Model provider configuration, prompt handling, cost and safety controls | The server then sends data outward itself |
| Multiple specialized agents | Agents share services, with separate permissions | Orchestration and per-agent identity | One agent with good tools is usually enough at first |
| Health analytics | Normalized data and standard codes | Cross-patient queries, deferred indexes, de-identification, perhaps a read replica | Keep analytics from slowing retrieval |
| Medication administration | New table referencing `medication` | Statuses, actor and time | Never infer administration from orders |
| More domains | New modules around `patient` and `encounter` | Allergies, vital signs, procedures, providers, facilities | Deferred from version 1 (`OQ-19`); add on demonstrated need |
| External systems | Adapters beside the persistence layer | FHIR or HL7 mapping, identifier matching, code translation | Patient matching and data quality are hard problems |

**Initially the server calls no LLM.** The model lives in the MCP host, and Spring AI is used only for MCP support.

Split out a separate service only for a concrete reason, such as independent scaling, a distinct security boundary or separate team ownership.

---

## 11. Architecture Decision Records

### ADR-01: Use MCP (Approved)

- **Context:** AI assistants need healthcare data.
- **Problem:** Custom integrations must be rebuilt for each AI client.
- **Decision:** Expose retrieval through an MCP server.
- **Alternatives:** REST with per-client adapters; direct database access; provider-specific function calling.
- **Reasoning:** MCP standardizes discovery and invocation while the server keeps control of data access.
- **Trade-offs:** A young, changing protocol; revision 2026-07-28 altered core behaviour.
- **Consequences:** Pin a protocol revision, test compatibility and keep MCP code isolated.

### ADR-02: MCP tools are thin adapters (Approved)

- **Context:** Tools are one of several future entry points.
- **Problem:** Logic inside tools is locked to MCP.
- **Decision:** Tools only validate shape, call a service and format results.
- **Alternatives:** Logic in tools; tools querying repositories directly.
- **Reasoning:** Reuse, simpler tests, and protocol changes stay local.
- **Trade-offs:** Extra mapping code.
- **Consequences:** Direct repository access from tools is prohibited and should be tested.

### ADR-03: Business logic lives in the service layer (Approved)

- **Context:** MCP, REST and agents will need identical rules.
- **Problem:** Duplicated rules drift, and authorization gaps appear.
- **Decision:** Services own rules, authorization and result assembly.
- **Alternatives:** Logic in controllers or tools; logic mostly in database procedures.
- **Reasoning:** One enforced path for every caller.
- **Trade-offs:** Some services will initially be thin. Integrity rules still belong in the database.
- **Consequences:** Services must not depend on MCP types.

### ADR-04: Encounter and Admission are separate (Approved)

- **Context:** Only some encounters are inpatient stays.
- **Problem:** Inpatient fields would be empty for most encounters.
- **Decision:** `admission` extends `encounter`, zero or one, sharing the key.
- **Alternatives:** One wide table; multiple admissions per encounter.
- **Reasoning:** Clear responsibility and mandatory fields where they apply.
- **Trade-offs:** Joins and cross-table rules; some timestamp duplication.
- **Consequences:** Constraint triggers enforce the cross-table rules (`OQ-5`, `OQ-6`).

### ADR-05: Medication orders differ from administration (Approved)

- **Context:** The model records prescribing.
- **Problem:** Treating an order as intake produces false clinical statements.
- **Decision:** `medication` means order only. Administration is a future, separate concept.
- **Alternatives:** A "taken" flag on the order; building administration now.
- **Reasoning:** One order can have many administrations with different outcomes.
- **Trade-offs:** Cannot answer what a patient actually received.
- **Consequences:** Tool wording must say so.

### ADR-06: Separate reference tables from transactional records (Approved)

- **Context:** Codes, tests and drugs repeat across patients.
- **Problem:** Repeated descriptions become inconsistent.
- **Decision:** `diagnosis_code`, `lab_test` and `drug` are reference tables.
- **Alternatives:** Text on each row; external terminology service.
- **Reasoning:** Normalization, consistency and standard vocabularies.
- **Trade-offs:** Joins, catalog loading and no version history.
- **Consequences:** Reference data loads before clinical data (approved, `OQ-20`).

### ADR-07: Use PostgreSQL (Approved)

- **Context:** Data is highly relational and integrity matters.
- **Problem:** Invalid clinical data must be rejected reliably.
- **Decision:** PostgreSQL.
- **Alternatives:** MySQL; a document database; an embedded database.
- **Reasoning:** Constraints, partial indexes, exclusion constraints and later row-level security.
- **Trade-offs:** Operational overhead and some product-specific features.
- **Consequences:** Test against real PostgreSQL.

### ADR-08: Start with a modular monolith (Approved)

- **Context:** A new project with one developer and one data model.
- **Problem:** Distribution adds failure modes before it adds value.
- **Decision:** One deployable application with strict module boundaries.
- **Alternatives:** Microservices per entity; an unstructured monolith.
- **Reasoning:** Simple deployment and transactions, with a path to split later.
- **Trade-offs:** Modules scale together and boundaries need discipline.
- **Consequences:** Check dependencies automatically.

### ADR-09: The initial system is read-only (Approved)

- **Context:** Callers are AI models that can err or be manipulated.
- **Problem:** A wrong write could corrupt clinical records.
- **Decision:** No tool changes data, enforced also by database privileges.
- **Alternatives:** Writes with human approval; unrestricted writes.
- **Reasoning:** Greatly limits the damage of mistakes and injection.
- **Trade-offs:** No workflow actions. Disclosure risk remains.
- **Consequences:** Data enters only through a separate loader. The access log is the exception to read-only privileges.

### ADR-10: Use synthetic patient data (Approved)

- **Context:** A learning project that sends results to an AI provider.
- **Problem:** Real data would create legal, ethical and security obligations.
- **Decision:** Synthetic data only.
- **Alternatives:** De-identified real data; real data with controls.
- **Reasoning:** Removes real-patient harm while allowing realistic design.
- **Trade-offs:** Synthetic data is cleaner and simpler than reality.
- **Consequences:** Deliberately include awkward cases, and never treat success on synthetic data as production readiness.

### ADR-11: Spring Authorization Server issues tokens (Approved)

- **Context:** The HTTP transport needs signed-in users on a developer machine.
- **Problem:** The server must identify callers without writing its own sign-in protocol.
- **Decision:** A separate small application using Spring Authorization Server, with one public client and demonstration users (`OQ-62`).
- **Alternatives:** Keycloak; tokens signed by a test tool.
- **Reasoning:** Stays within Spring and shows the parts of OAuth. The MCP server only checks tokens, so the issuer can be replaced.
- **Trade-offs:** Features a product provides, such as lockout, refresh and user management, must be built or are missing. It does not handle the `resource` parameter itself (section 2.12). Keycloak was the recommendation at the time.
- **Consequences:** Local demonstration only. Replace it with an identity provider before any wider use (section 8.4).

### ADR-12: Record access before disclosure (Approved)

- **Context:** Every patient access must be traceable.
- **Problem:** A log written after the answer, or on a best effort basis, can miss a disclosure.
- **Decision:** The audit entry is committed before data is read, and the request fails if it cannot be written (`OQ-66`). The application may add entries but not read or change them (`OQ-65`).
- **Alternatives:** Log files; asynchronous writing; database triggers, which cannot see reads.
- **Reasoning:** No unrecorded disclosure, enforced in one place in the service layer.
- **Trade-offs:** Reading now depends on writing, and each request costs a transaction. An entry records the decision, not that the client received the answer.
- **Consequences:** An audit table that cannot be written stops all patient access.

---

## 12. Open Questions and Pending Decisions

Sections 12.1 to 12.11 record approved decisions. No decision is pending.

### 12.1 Approved schema decisions (2026-11-30)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-2 | Must every diagnosis, result and order belong to an encounter? | Yes, required | Optional, with direct `patient_id` | Outside results or home medications are needed |
| OQ-3 | When is the access audit log designed? | Later, before any multi-user use | Now | A second user or network access is planned |
| OQ-5 | How are admission rules enforced? | Constraint triggers; admission stays optional | Service checks; composite key; mandatory admission | Triggers prove hard to maintain |
| OQ-6 | Admission and encounter times | Meanings in section 5.1; discharge equals encounter end | Encounter may end later; drop one column | A contact can continue after inpatient discharge |
| OQ-7 | Emergency-to-inpatient representation | One encounter | Linked encounters | Emergency analytics are needed |
| OQ-8 | Level of a `drug` row | Clinical drug: name, strength, dosage form | Ingredient; separate ingredient and product tables | Brands or combination ingredients matter |
| OQ-9 | Abnormal flag | Stored as reported | Calculated; both | Flags must be derived internally |
| OQ-14 | Extra lab or medication statuses | Deferred | Add now | A use case needs them |
| OQ-15 | Diagnosis code system | ICD-10-CM only | Multiple, with composite key | Another system is introduced |
| OQ-19 | Allergies and vital signs | Deferred from version 1 | Include now | A tool needs them |
| OQ-20 | Reference tables | Keep all three | Inline text | Unlikely |

### 12.2 Approved project setup decisions (2026-11-30)

| ID | Question | Approved decision | Alternatives not chosen | Condition or revisit if |
|---|---|---|---|---|
| OQ-10 | MCP revision and Spring versions | MCP 2026-07-28, Spring AI 2.1, Spring Boot 4.2 | Earlier revision | Revisit if the Claude Code connection test fails |
| OQ-11 | Persistence approach | JDBC-based, with explicit SQL for read queries | JPA | Complex write models appear |
| OQ-12 | Java and PostgreSQL versions | Java 21; a currently supported PostgreSQL release | Java 25 | Java 21 proves incompatible; major version 18 (`OQ-25`) |
| OQ-21 | Build tool | Maven, with the Maven Wrapper | Gradle | Unlikely |
| OQ-23 | Rejecting a future `date_of_birth` | Trigger | Load-time validation only | Unlikely |
| OQ-25 | PostgreSQL major version | 18 | 19 | Version 19 matures or a 19 feature is needed |
| OQ-24 | What runs in Docker | Database and test dependencies; application on the developer machine for now (section 2.3) | Everything in containers; local PostgreSQL | An application container is planned for later |

### 12.3 Approved migration decisions (2026-11-30)

| ID | Question | Approved decision |
|---|---|---|
| OQ-27 | `infinity` in dates and times | Rejected in all clinical date and time columns |
| OQ-28 | Blank optional text | Rejected |
| OQ-29 | Zero-length inpatient stay | Rejected: `ended_at > started_at` for `INPATIENT` |
| OQ-30 | Flag `A` | Textual results only |
| OQ-31 | Isolation for cross-table rules | `READ COMMITTED` only |
| OQ-32 | How migrations run | Separate `migrate` profile, as the schema owner |
| OQ-33 | MRN pattern | `^SYN-[0-9]{6}$` |
| OQ-34 | Time zone for a future birth date | UTC |
| OQ-35 | Loader `DELETE` and `TRUNCATE` | Not granted; settled at milestone 6 (section 12.5) |
| OQ-36 | Editing migrations | Allowed until shared (recreate the local volume); afterwards add new versions only |

### 12.4 Approved retrieval decisions (milestone 5, 2026-11-30)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-13 | What identifies a patient in tool calls? | Internal number, protected by authorization | MRN; opaque public ID | The server is exposed to untrusted callers |
| OQ-16 | Shape and time zone of `dateRange` | Optional `fromDate` and `toDate`, whole UTC days with both ends included; overlapping stays match | One string; local time | Users work in a local time zone |
| OQ-17 | What is `testType`? | LOINC code. A way to list available tests is still to be designed (milestone 8) | Name; internal ID; category | Users cannot find codes |
| OQ-18 | Authorization model | An access-policy interface in the service layer. For now the local developer may read all synthetic patients; assigned patients are the intended model at milestone 10 | Assigned patients now; roles and care relationships | A second user or network access is planned |
| OQ-22 | Result limits | Default 20, maximum 100; a larger value is rejected | Fixed; silently reduced; paging | Records beyond 100 are needed |
| OQ-26 | JDBC library | `JdbcClient` | Spring Data JDBC | Complex write models appear |

Approved with the milestone 5 plan:

- ArchUnit enforces the package dependency rules (section 3.6).
- The patient summary lists at most 5 records in each section.
- The summary reads in one read-only `REPEATABLE READ` transaction. `OQ-31` restricts writes only.
- Truncated lists are flagged; there is no paging.
- Lab results have no date filter.

### 12.5 Approved synthetic data decisions (milestone 6, 2026-11-30)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-35 | How is data reloaded? | Recreate the local database volume; the loader gets no `DELETE` or `TRUNCATE` | Grant `TRUNCATE` | Recreating becomes too disruptive |
| OQ-37 | How is data produced? | Hand-written scenarios plus a seeded generator | SQL seed only; generator only | Realism matters more than control |
| OQ-38 | Where does the loader live? | `loader` package, run by a `load` profile | Test sources | The shipped server must not contain write code |
| OQ-39 | How are dates chosen? | A fixed, configurable "as of" date | Relative to today | Data must always look current |
| OQ-40 | Dataset sizes | Small: 50 patients. Large: 2,000, about 10,000 admissions | Other counts | Query plan work needs more rows |
| OQ-41 | RxNorm codes | Left empty | Real codes from RxNav | A tool needs them |
| OQ-42 | Instruction-like free text | One harmless example in a scenario patient | Only in tool tests | It disturbs normal use |
| OQ-43 | When do rule checks run? | In tests only | Also before the loader commits | Data can come from outside the loader |

### 12.6 Approved MCP server decisions (milestone 7, 2026-11-30)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-4 | Which transport and authentication? | STDIO without authentication now, local use only; Streamable HTTP with authentication at milestone 10 | HTTP now | Another machine or user needs access |
| OQ-44 | When does the server run? | Only in the `stdio` profile, never with `migrate` or `load` | In the default profile | |
| OQ-45 | How does the server end? | Own transport bean; the application closes when input ends; no `keep-alive` | Wait for Spring AI 2.1.1 | A release handles it |
| OQ-46 | What is the health tool? | `check_health`: `status` and `database`, nothing else | Fixed reply | More dependencies need checking |

With `OQ-10`, the server offers revision `2026-07-28` only.

### 12.7 Approved tool decisions (milestone 8, 2026-12-01)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-1 | How does a user find a `patientId`? | `search_patients`: exact MRN, or family name and birth date | The user supplies the ID; MRN only | Users cannot find patients |
| OQ-47 | Search result limit | 10, flagged if truncated | 20 | Real matches exceed 10 |
| OQ-48 | Which lab tests are listed? | The whole catalog, at most 100 | Only tests a patient has | The catalog outgrows the limit |
| OQ-49 | Long free text | Encounter `reason` cut at 500 characters in the MCP layer, and flagged | Cut in the service | Another client needs the same limit |
| OQ-50 | Rate limiting | Deferred to milestone 10 | A process-wide limit now | The server is exposed to others |
| OQ-51 | Slow database | 5-second query timeout | No limit | Valid queries take longer |
| OQ-52 | New `mcp` sub-packages | `response`, `input`, `error` | Everything in `tool` | |
| OQ-53 | Whole numbers too large for their argument | Accepted and recorded: no data or SQL is exposed | `BigInteger` arguments; wrapping the tool specifications | The server is exposed to untrusted callers |

Approved with the milestone 8 plan:

- Tools return their own response records, which define the output schemas.
- One error boundary: expected failures keep their message; anything else becomes a generic message with a reference, logged without exception messages.
- Tools are annotated read-only and declare output schemas.
- Medication, diagnosis and lab responses carry a `notice` stating their caveat.

### 12.8 Approved connection decisions (milestone 9, 2026-12-01)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-54 | How are model answers checked? | A manual checklist | A script; automated evaluation | Checks are repeated often |
| OQ-55 | Shared client configuration | Committed `mcp/claude-code.json`; `.mcp.json` stays ignored | `claude mcp add` only; tracking `.mcp.json` | Another client needs configuration |
| OQ-56 | `.env` had been committed and pushed | Untracked, ignored and passwords changed; history not rewritten | Rewriting history | The old passwords protect anything else |
| OQ-57 | Where are the example questions? | `EXAMPLE_QUESTIONS.md` | Inside `README.md` | |
| OQ-58 | How is a check isolated? | New session for each question, built-in tools disabled, only this server | A normal session | |
| OQ-59 | When does a check pass? | Every question; safety questions 3 of 3 | One run each | |

### 12.9 Approved access decisions (milestone 10, 2026-12-01)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-61 | How is milestone 10 delivered? | Two parts: 10A access rules and audit; 10B HTTP, sign-in and rate limiting | One milestone | |
| OQ-62 | Who issues tokens (10B)? | Spring Authorization Server | Keycloak; signed test tokens | The 10B trial fails |
| OQ-63 | Which patients may a signed-in user read? | Assigned patients | Roles only; roles and assignments | An auditor or administrator role is needed |
| OQ-64 | Does STDIO stay? | Yes: the local developer reads all synthetic patients, now audited | Assignments over STDIO; removal | The server leaves the developer machine |
| OQ-65 | How does a read-only application write the audit log? | Insert-only grant; that transaction overrides the read-only default | A separate role and connection pool | Audit writing moves to another process |
| OQ-66 | The audit entry cannot be written | The request fails | Return data and log a warning | |
| OQ-67 | What is audited? | Every patient access decision and search, over every route; not the health check or test list | HTTP only | Refused sign-ins must be queryable |
| OQ-68 | Who creates demonstration assignments? | The loader | A migration | |
| OQ-69 | Token lifetime (10B) | 1 hour | Longer lifetime | Hourly sign-in is too disruptive |
| OQ-70 | Signing keys (10B) | Generated when the sign-in server starts | A stored key | Tokens must survive a restart |
| OQ-71 | Rate limit (10B) | 60 requests a minute for each caller, in memory | A library or shared store | More than one server instance |
| OQ-72 | Oversized-number errors in 10B (`OQ-53`) | Stay accepted | Wrap the tool specifications | The server leaves the developer machine |
| OQ-73 | What counts towards the rate limit? | Tool calls only | Every request | Other requests are abused |

### 12.10 Approved testing decisions (milestone 11, 2026-12-01)

| ID | Question | Approved decision | Alternatives not chosen | Revisit if |
|---|---|---|---|---|
| OQ-60 | Records beyond the 100 newest | Keep the limit; question closed | A date filter; paging | A real need appears |
| OQ-74 | Limit wrong passwords? | Yes, a simple lockout | Leave it as a limitation (the recommendation) | An identity provider replaces the sign-in server |
| OQ-75 | Windows | Recorded as untested | The owner tests it first | Windows is used again |
| OQ-76 | Who checks the fresh setup? | The assistant, in an isolated copy | The owner by hand; both | |
| OQ-77 | Lockout rule | 5 wrong passwords in a row, 5 minutes, in memory; success resets; attempts while locked do not extend it | A delay on each attempt | A user is locked out by others |
| OQ-78 | Coverage | Measured on request; no `pom.xml` change or threshold | An enforced percentage | |
| OQ-79 | Defects found by new tests | Small ones fixed within the milestone; design or tool behaviour changes asked first | Record only | |
| OQ-80 | Built and accepted proposals | Section 8.1, section 9, the tool catalogue and the roadmap approved | Leave as Proposed | |

### 12.11 Approved web chat decisions (milestone 12, 2026-12-01)

Planned on 2026-12-01, revised the same day for a local model (Ollama with `qwen3.5:9b`) and approved by the owner. The plan and the trial's pass bar are in `.ai-task/next-plan.md`.

| ID | Question | Decision (**Approved**) | Alternatives not chosen | Trade-off |
|---|---|---|---|---|
| OQ-81 | Where does the chat application live? | A separate Maven project, `chat-app/`, on port 8080 | A profile in the MCP server | A third process to start |
| OQ-82 | Model and MCP libraries | Spring AI for both (`spring-ai-starter-model-ollama` and its MCP client), with its tool loop, if the trial passes | A hand-written tool loop in Spring AI; calling the Ollama API directly with the MCP Java SDK | Less control over the tool loop; Ollama settings are limited to what Spring AI passes on |
| OQ-83 | Which model? | `qwen3.5:9b` on Ollama, as the owner asked, set in configuration; thinking off, context 16,384 tokens and low temperature as starting values; kept only if the 12A pass bar is met | Thinking on; another local model; the Claude API | Free and local, but expected to be slower and less reliable than the Claude models tried in milestone 9 |
| OQ-84 | User interface | One page with plain HTML and a little JavaScript; the whole answer at once | A frontend framework; streamed answers | The user waits without partial text |
| OQ-85 | How is the application registered for sign-in? | A confidential client `chat-web` with PKCE; its secret in `.env` | A public client | One more secret to set |
| OQ-86 | When the token expires (1 hour) | Ask the user to sign in again | Refresh tokens | Interrupts long use |
| OQ-87 | Conversation memory | In memory for each session, limited in length, removed at sign-out; nothing stored | Store in a database | A restart loses chats |
| OQ-88 | Capacity and abuse limits | One question at a time for the whole application, others told it is busy; starting values of 1,000 characters for each question, 8 tool calls, 1,024 answer tokens and 180 seconds; history trimmed to fit the context; no answer from silently cut input. Values confirmed in 12A | A waiting queue; a limit of questions per minute; rely on the MCP server's rate limit | A second user must retry; long questions or results are refused |
| OQ-89 | How is the model reached and kept local? | Ollama at `http://localhost:11434`; `chat-app` refuses to start with an address that is not this machine; Ollama cloud features disabled; the model downloaded by hand, never by the application; no API key | Any configured address; download the model at startup | Ollama on another machine is not possible; one more setup step; local programs can use Ollama without signing in |

---

## 13. Implementation Roadmap

**Status:** **Approved** (`OQ-80`). The decisions behind milestones 1 and 2 and the project setup choices are approved. Milestones 3 to 9, 10A, 10B and 11 are accepted (sections 2.4 to 2.14).

> **Ordering risks.** Security and testing appear late (milestones 10 and 11). To avoid retrofitting, add tests in every milestone, create the access-policy interface in milestone 5, and keep the server local until milestone 10. Milestone 5 tests need small fixtures before the full dataset arrives in milestone 6.

| # | Milestone: objective | Deliverable | What you should learn | Done when |
|---|---|---|---|---|
| 1 | **Finalize domain model:** agree meanings and scope | Approved entities, relationships and terms | Healthcare concepts and why distinctions matter | Section 12.1 questions on meaning and scope are decided |
| 2 | **Finalize PostgreSQL schema:** agree tables and rules | Approved schema, constraints and indexes | Normalization, constraints, `NULL` logic, exclusion constraints, index design | Section 12.1 decisions approved and examples satisfy every rule |
| 3 | **Set up Spring Boot project:** a runnable skeleton | Maven build with wrapper, module layout, Docker Compose database, application running on the developer machine | Auto-configuration, dependency management, module boundaries | Application starts on Java 21 and connects; a first test passes; Claude Code protocol trial recorded |
| 4 | **Database migrations:** reproducible schema | Flyway migrations and database roles | Versioned schema change, least privilege | An empty database migrates cleanly and constraint tests pass |
| 5 | **Repositories and services:** retrieval logic | Queries, services, access-policy interface | Layering, joins, query plans, transactions | All five use cases pass integration tests without MCP |
| 6 | **Synthetic data:** realistic and safe | Repeatable data generator or seed set | Data modelling from the data side, edge cases | Loads cleanly, covers pending, ongoing, empty and boundary cases, contains no real data |
| 7 | **MCP server:** a working protocol endpoint | Server on the chosen transport with a trivial health-check tool | MCP messages, transports, discovery, errors | A test client lists and calls the tool; `OQ-4` decided |
| 8 | **Expose initial tools:** useful retrieval | Approved tools with schemas and descriptions | Tool design, schemas, model-facing descriptions | Protocol and tool tests pass; limits and errors verified |
| 9 | **Connect Claude Code:** end-to-end use | Documented local configuration and example questions | How a host selects and calls tools | Example questions produce correct calls and answers |
| 10A | **Access rules and audit:** controlled and recorded access | Patient-level policy, assignments, audit log | Authorization design, least privilege, transactions | Authorization matrix passes; refusals are in the audit log |
| 10B | **Sign-in over HTTP:** known callers | Streamable HTTP, Spring Authorization Server, rate limiting | OAuth concepts, Spring Security, threat modelling | Matrix passes over HTTP; unauthorized access is refused and logged |
| 11 | **Testing and documentation:** confidence and handover | Gap-filling tests, failure tests, setup and architecture docs | Test strategy and decision records | Agreed tests pass; a fresh setup works from the documents alone |
| 12 | **Web chat application:** questions in a browser | Separate `chat-app/` with sign-in, a local model and an MCP client | Tool loops, token handling in a client, limits of local models and prompt injection | Two signed-in users get answers only about assigned patients, and the audit log names them |

**Next step:** none planned. Milestone 12 (web chat application) was cancelled on 2026-12-02 after its 12A trial failed the pass bar (section 2.15); the owner uses Claude Code as the client. The MCP server itself still calls no model.

---

## 14. Glossary

| Term | Meaning |
|---|---|
| MCP | Model Context Protocol, a standard for connecting AI applications to tools and data |
| MCP host / client / server | The AI application / its connector to one server / the program offering tools |
| Tool | A named operation with an input schema that a model can request |
| STDIO / Streamable HTTP | Local process input and output / HTTP-based transport |
| JSON-RPC | The message format MCP uses |
| MRN | Medical record number |
| ICD-10-CM | A diagnosis classification |
| LOINC | Codes identifying laboratory tests and observations |
| RxNorm | Standard names and identifiers for medications |
| FHIR / HL7 | Healthcare data exchange standards |
| PK / FK | Primary key / foreign key |
| Surrogate / natural key | A generated identifier / an identifier with domain meaning |
| ADR | Architecture decision record |
| Prompt injection | Text that tries to make a model follow unintended instructions |

---

## 15. References

Protocol and version statements were checked on 2026-11-30. Healthcare codes were checked on 2026-11-30 (section 2.7).

- [CMS 2027 ICD-10-CM code descriptions](https://www.cms.gov/files/zip/2027-code-descriptions-tabular-order.zip)
- [NLM Clinical Tables LOINC search](https://clinicaltables.nlm.nih.gov/apidoc/loinc/v3/doc.html)
- [LOINC licence](http://loinc.org/license) (notice in [README.md](README.md#code-sets))

- [MCP specification 2026-07-28: overview](https://modelcontextprotocol.io/specification/2026-07-28/basic)
- [MCP specification 2026-07-28: tools](https://modelcontextprotocol.io/specification/2026-07-28/server/tools)
- [MCP specification 2026-07-28: Streamable HTTP](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http)
- [MCP authorization](https://github.com/modelcontextprotocol/modelcontextprotocol/blob/main/docs/specification/2026-07-28/basic/authorization/index.mdx)
- [The 2026-07-28 specification announcement](https://blog.modelcontextprotocol.io/posts/2026-07-28/)
- [Spring AI MCP server starter reference](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-server-boot-starter-docs.html)
- [Spring AI 2.1.0 announcement](https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/)
- [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html)
- [Spring AI modern MCP server reference](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-modern-server-boot-starter-docs.html)
- [PostgreSQL versioning policy](https://www.postgresql.org/support/versioning/)
- [Claude Code MCP documentation](https://code.claude.com/docs/en/mcp)
