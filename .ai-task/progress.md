# Progress

Last updated: 2026-12-02

## Status

| Milestone (architecture section 13) | State |
|---|---|
| 1. Domain model | Decisions approved |
| 2. PostgreSQL schema | Approved; run in a database by milestone 4 |
| 3. Project setup | Reviewed and accepted by the owner on 2026-11-30 |
| 4. Database migrations | Reviewed and accepted by the owner on 2026-11-30 |
| 5. Repositories and services | Reviewed and accepted by the owner on 2026-11-30 |
| 6. Synthetic data | Reviewed and accepted by the owner on 2026-11-30 |
| 7. MCP server | Reviewed and accepted by the owner on 2026-12-01 |
| 8. Initial tools | Reviewed and accepted by the owner on 2026-12-01 |
| 9. Connect Claude Code | Reviewed and accepted by the owner on 2026-12-01 |
| 10A. Access rules and audit | Reviewed and accepted by the owner on 2026-12-01 |
| 10B. HTTP, sign-in, rate limiting | Reviewed and accepted by the owner on 2026-12-01 |
| 11. Testing and documentation | Reviewed and accepted by the owner on 2026-12-01 |
| 12. Web chat application | Plan approved on 2026-12-01; 12A trial failed the pass bar, awaiting the owner's decision (`next-plan.md`) |

## History

1. Designed the domain and schema in chat.
2. Wrote `PROPOSED_ARCHITECTURE.md`.
3. Owner approved the schema recommendations (OQ-2, 3, 5-9, 14, 15, 19, 20).
4. Owner approved project setup (OQ-10, 11, 12, 21, 23, 24) and later PostgreSQL 18 (OQ-25), Flyway, JUnit.
5. Owner approved the milestone 3 plan with package `ws.probal.healthdata`, JUnit 6 and the four-package layout.
6. Built milestone 3 and ran the Claude Code connection trial.
7. Created these handoff notes.
8. Owner accepted milestone 3, approved the milestone 4 plan (OQ-27 to OQ-36) and asked for the milestone 3 commit.
9. Built milestone 4. Owner approved recreating the local database volume.
10. Owner reviewed and accepted milestone 4.
11. Owner answered OQ-13, 16, 17, 18, 22, 26, deferred OQ-1 to milestone 8 and approved the milestone 5 plan.
12. Built milestone 5.
13. Owner asked for clearer separation of concerns; grouped files into sub-packages and added `PROJECT_STRUCTURE.md`.
14. Owner had milestone 5 committed and pushed, then accepted it and approved the sub-package names.
15. Owner approved the milestone 6 plan with all recommendations (OQ-35, 37 to 43).
16. Built milestone 6.
17. Owner accepted milestone 6 and asked for it to be committed and pushed.
18. Owner approved the milestone 7 plan (OQ-4, 44 to 46).
19. Built milestone 7.
20. On the owner's request, created `.env`, started, migrated and loaded the local database, built the jar and added PowerShell commands to `README.md`.
21. Owner accepted milestone 7 and asked for it to be committed and pushed.
22. Owner approved the milestone 8 plan with all recommendations (OQ-1, 47 to 52).
23. Built step 1 (`get_lab_results`). Stopped to report OQ-53.
24. Owner approved option A for OQ-53. Built steps 2 to 4.
25. Owner accepted milestone 8 and asked for it to be committed and pushed.
26. Owner approved the milestone 9 plan (OQ-54 to 59).
27. Built milestone 9: untracked `.env` and changed its passwords, recreated the database, added the client configuration and example questions, ran them.
28. Owner accepted milestone 9 and asked for it to be committed.
29. Owner asked for visual progress tracking in HTML and CSS only and approved the plan. Built `docs/progress/`.
30. Owner asked to fix two architecture document mismatches (sections 7.2 and 12) and to commit.
31. Owner chose two parts, Spring Authorization Server, assigned patients and keeping STDIO (OQ-61 to 64), approved the plan with OQ-65 to 68 and asked to build 10A.
32. Built 10A.
33. Owner approved recreating the database volume. Reloaded it and checked 10A with Claude Code.
34. Owner accepted milestone 10A and asked for it to be committed.
35. Owner approved the 10B suggestions (OQ-69 to 72) and asked for the trial. It passed; the throwaway apps stayed outside the project.
36. Owner asked to build 10B, agreeing that the rate limit counts tool calls only (OQ-73) and that demonstration passwords are added to `.env`.
37. Built 10B and checked it with Claude Code.
38. Owner accepted milestone 10B and asked for it to be committed.
39. Owner asked to plan milestone 11, chose a password lockout (against the recommendation), recording Windows as untested and a fresh setup in an isolated copy, and approved the plan with OQ-60 and OQ-77 to 80.
40. Built milestone 11.
41. Owner accepted milestone 11 and asked for it to be committed.
42. Owner asked to push; `develop` was pushed up to the milestone 11 acceptance.
43. Owner asked to correct the notes about pushing, commit and push.
44. Owner marked Spring Security and Claude Code as client Approved.
45. On a Windows machine, created `.env` on request, set the existing database roles to its passwords (data kept) and helped run both servers from IntelliJ.
46. Owner asked for a web chat bot as a new milestone. Wrote the milestone 12 plan (OQ-81 to 89, Pending).
47. Owner asked to use Ollama with `qwen3.5:9b` instead of the Claude API. Checked the Windows machine and revised the plan and OQ-82, 83, 88 and 89 (still Pending).
48. Owner approved the revised plan, OQ-81 to 89 and the pass bar.
49. Started the 12A trial. `qwen3.5:9b` failed with a CUDA compilation error; stopped to report.
74. Continued the trial. The model ran once memory was free; sign-in and per-user MCP access passed; `qwen3.5:9b` failed the pass bar. Stopped to report (architecture section 2.15).

## Repository state

- Branch `develop`, with remote `origin`.
- Everything up to milestone 11, including the visual tracker, is pushed (2026-12-01). The remote no longer tracks `.env`.
- `.env`, `.idea/`, `out/` and `.mcp.json` are ignored by Git. Never copy `.env` values into notes or commits.
- `.env` was committed in `a0a29b8` and pushed. It is now untracked with new passwords; the old ones remain in history. Pulling the untracking commit deletes `.env` on other machines, and they need a new volume if their passwords change.
- The current machine is macOS with SDKMAN (`sdk env`). Its database holds the `small` dataset.
- Milestone 12 is planned for a Windows machine with Ollama; its details are in `next-plan.md`.
- On the Windows machine used for milestone 5, `JAVA_HOME` did not point to Java 21; `C:\Program Files\Java\jdk-21` was used.

## What milestone 11 added

| Path | Purpose |
|---|---|
| `auth-server/.../LoginLockout` | Password lockout |
| `mcp/{DatabaseRecoveryTests,http/HttpFailureTests,http/SignInServerOutageTests}`, `support/TestDatabaseFaults` | Failure tests |
| `application.yaml`, `application-load.yaml` | Driver `socketTimeout` of 15 seconds; none for loading |
| `mcp/http/ToolCallRateLimitFilter` | The refusal says how long to wait |

Results, defects and findings in architecture section 2.14.

## What milestone 10B added

| Path | Purpose |
|---|---|
| `auth-server/` | Local sign-in server (separate Maven project) |
| `mcp/http/`, `application-http.yaml` | Token checks, caller, rate limit, refusal log |
| `mcp/{ProfileCombinationCheck,input/LocalToolCaller}` | Profile rules; the STDIO caller |
| `mcp/claude-code-http.json` | Client configuration |

`.env` now holds three `AUTH_CLINICIAN_*_PASSWORD` values, added with the owner's permission. Results in architecture section 2.13.

## What milestone 10A added

| Path | Purpose |
|---|---|
| `V5__access_control.sql` | `patient_assignment` and `access_audit` with grants |
| `domain/access/` | Operation, outcome, audit entry, search scope |
| `application/access/` | Assigned-patient policy; `PatientAccess` records decisions |
| `persistence/repository/Jdbc{Assignment,AccessAudit}Repository` | Their SQL |
| `loader/scenario/DemoAssignments` | Demonstration users |

Differences from the plan: the new value types are in `domain.access` instead of `application.repository`, because `persistence` and `application` both need them. Results in architecture section 2.11.

## What milestone 9 added

| Path | Purpose |
|---|---|
| `mcp/claude-code.json` | Client configuration without machine paths |
| `EXAMPLE_QUESTIONS.md` | 19 questions, pass rules and the 2026-12-01 results |
| `.gitignore` | Ignores `.env` again |

All questions passed with `claude-sonnet-5-5`; no code or description changed. The runner script was temporary and is not in the repository. Differences from the plan: question 16 asks about troponin; one pass rule was narrowed after the run (recorded in the results).

## What milestone 8 added

| Path | Purpose |
|---|---|
| `src/main/java/.../mcp/{tool,response,input,error}/` | Seven tools, response records, input parsing, error boundary |
| `.../application/service/{PatientSearchService,LabTestCatalogService}` | New use cases; `PatientAccess.readable` filters search matches |
| `src/main/resources/application.yaml` | 5-second query timeout |
| `src/test/java/...` | Tool, protocol, validation, outage, search and timeout tests |

No differences from the milestone 8 plan, apart from the accepted limitation `OQ-53`.

## What milestone 7 added

| Path | Purpose |
|---|---|
| `src/main/java/.../mcp/{tool,stdio}/` | `check_health` tool; STDIO session handling |
| `.../application/service/HealthService`, its repository interface and JDBC implementation | Health use case |
| `src/main/resources/{application-stdio.yaml,logback-spring.xml}` | `stdio` profile and logging |
| `src/test/java/.../mcp/`, `support/{ServerCommand,RunningServer}` | Protocol, process, outage and profile tests |

No differences from the milestone 7 plan.

## What milestone 6 added

| Path | Purpose |
|---|---|
| `src/main/java/.../loader/{catalog,model,scenario,generator,writer,run}/` | Synthetic dataset and its loader |
| `src/main/resources/application-load.yaml` | `load` profile |
| `src/test/java/.../loader/` | Rule, loading, startup and scenario tests |

Differences from the milestone 6 plan:

- A `model` sub-package was added for the in-memory dataset.
- LOINC codes were checked through the US National Library of Medicine, because `loinc.org` refused automated requests.
- The "as of" setting is a date. Scenario histories are fixed; only generated patients and planned order ends follow it.
- The unit-difference case uses `10*9/L` for white cells, so the LOINC code stays correct.
- There is no rule check for textual flags: the database already enforces it.
- HDL cholesterol (`2085-9`) was added to have a lower-bound-only test.

## What milestone 5 added

| Path | Purpose |
|---|---|
| `src/main/java/.../domain/<subject>/` | Read models, enums and request values |
| `src/main/java/.../application/{service,access,repository,result,config}/` | Use cases, access check, repository interfaces |
| `src/main/java/.../persistence/{repository,health}/` | SQL repositories using `JdbcClient`; connection check |
| `src/test/java/.../support/` | Shared test base classes, including those from milestone 4 |
| `PROJECT_STRUCTURE.md` | Purpose of every package and file |

The sub-package layout is approved (architecture section 3.6).

## Differences from the milestone 5 plan

- `InvalidRequestException` is in `domain`, because `DateRange` and `ResultLimit` throw it.
- The medication types are named `MedicationOrderService` and `MedicationOrderRepository`.
- The query plan data was enlarged to 10,000 admissions. At 2,000 PostgreSQL scanned the whole table. No index was added.

## Last verification

2026-12-01 (milestone 11): `./mvnw clean verify` passed 627 tests and `./mvnw -f auth-server/pom.xml clean verify` 24; Claude Code expiry and rate limit checks and an isolated fresh setup (architecture section 2.14).

2026-12-01 (milestone 10B): `./mvnw clean verify` passed 604 tests and `./mvnw -f auth-server/pom.xml clean verify` 12; Claude Code over HTTP and STDIO behaved as expected.

2026-12-01 (milestone 10A): `./mvnw clean verify` passed 543 tests. With the owner's approval the database volume was recreated, migrated and loaded; two Claude Code sessions left the expected audit entries.

2026-12-01 (milestone 9): `./mvnw clean verify` passed 459 tests; 33 headless sessions passed (architecture section 2.10).

2026-12-01 (milestone 8): `./mvnw clean verify` on Java 21: 459 tests passed. With a temporary Compose project (since removed), Claude Code 2.1.333 called all eight tools on the packaged jar. Details in architecture section 2.9.

2026-11-30: With a temporary Compose project (since removed), Claude Code 2.1.332 called `check_health` on the packaged jar. Details in architecture section 2.8.

```sh
sdk env
docker compose up -d --wait
./mvnw verify
./mvnw spring-boot:run -Dspring-boot.run.profiles=migrate
./mvnw spring-boot:run -Dspring-boot.run.profiles=load
./mvnw spring-boot:run   # connects, then exits
docker compose down
```

Ports 5432 and 5433 belong to the owner's other containers. Do not touch them.

## Notes for later milestones

- `support/DatabaseTest` (test code) offers a migrated container and row builders.
- The test fixtures set explicit IDs, so default inserts after loading them collide. The loader lets the database assign IDs.
- The loader fills only an empty database; reload by recreating the volume.
- Scenario MRNs are listed in `README.md`.
- `QueryPlanTests` still generates its own rows.
- Each new table needs its own grants.
- The app does not check at startup that the schema is migrated.
- A new patient use case must call `PatientAccess.require` first, outside any transaction, and be added to `AccessControlTests` and `AuthorizationMatrixTests`.

## For later milestones (from milestone 8)

- Remove `mcp.stdio` when a Spring AI release fixes spring-ai #7490; keep `StdioProcessTests`.
- A new tool follows the existing pattern: response record (`@Nullable` plus `NON_NULL` for empty values), `ToolErrorBoundary`, `ToolCaller`, read-only annotations, entries in `McpProtocolTests`, `ToolCallTests` and `DatabaseOutageTests`.

## MCP trial findings (milestone 3; applied at milestone 7)

A temporary Spring AI 2.1.0 STDIO server (in a session scratchpad, not in the project) worked with Claude Code 2.1.332 over MCP 2026-07-28: `server/discover`, `tools/list`, `tools/call`.

| Finding | Action |
|---|---|
| Starter `spring-ai-starter-mcp-server`; `spring.ai.mcp.server.stdio=true`, `protocol=MODERN`; `web-application-type=none` | Starting configuration |
| Process exits at once without `spring.main.keep-alive=true` | Set it |
| With it set, the process does not exit when input closes; an orphan remained | Resolved without `keep-alive`, see architecture section 2.8 |
| Tools default to `readOnlyHint: false`, `destructiveHint: true` | Declare tools read-only |
| Only `2026-07-28` advertised | Older clients need other configuration |
| Console logging was disabled | Keep standard output for protocol messages only |


## Open decisions

None. `OQ-81` to `OQ-89` were approved on 2026-12-01 (architecture section 12.11).

The owner approved Spring Security and Claude Code as client (architecture section 2.1) on 2026-12-01.
