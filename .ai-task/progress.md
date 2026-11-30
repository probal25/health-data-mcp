# Progress

Last updated: 2026-11-30

## Status

| Milestone (architecture section 13) | State |
|---|---|
| 1. Domain model | Decisions approved |
| 2. PostgreSQL schema | Approved; run in a database by milestone 4 |
| 3. Project setup | Reviewed and accepted by the owner on 2026-11-30 |
| 4. Database migrations | Reviewed and accepted by the owner on 2026-11-30 |
| 5. Repositories and services | Reviewed and accepted by the owner on 2026-11-30 |
| 6. Synthetic data | **Next**: not planned in detail or approved |
| 7 to 11 | Not started |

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

## Repository state

- Branch `develop`, with remote `origin`; milestones 3 to 5 are committed and pushed.
- `.env`, `.idea/`, `out/` and `.mcp.json` are ignored by Git. Never copy `.env` values into notes or commits.
- On the machine used for milestone 5 there was no `.env` or project database volume. Follow "First run" in `README.md` to create them.
- `JAVA_HOME` on that machine did not point to Java 21; `C:\Program Files\Java\jdk-21` was used.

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

`./mvnw clean verify` on Java 21: 302 tests passed. In scratch copies, removing the access check or the summary transaction made tests fail. After the sub-package change, a temporary Compose project migrated, the app connected, and the project was removed.

```sh
sdk env
docker compose up -d --wait
./mvnw verify
./mvnw spring-boot:run -Dspring-boot.run.profiles=migrate
./mvnw spring-boot:run   # connects, then exits
docker compose down
```

Ports 5432 and 5433 belong to the owner's other containers. Do not touch them.

## Notes for later milestones

- `support/DatabaseTest` (test code) offers a migrated container and row builders.
- The fixtures set explicit IDs, so identity sequences do not advance. Default inserts after loading them collide. The milestone 6 loader must handle this.
- Loader has no `DELETE` or `TRUNCATE` (OQ-35, milestone 6).
- Each new table needs its own grants.
- The app does not check at startup that the schema is migrated.
- A new patient use case must call `PatientAccess.require` first and be added to `AccessControlTests`.

## For milestones 7 and 8

- Tools build `Caller`, `DateRange` and `ResultLimit`, and map `InvalidRequestException`, `PatientNotAccessibleException` and `UnknownLabTestException` to tool errors.
- Parsing date strings belongs to the tool layer.
- Still to design: patient search (OQ-1), listing available lab tests (OQ-17), a length limit on free text.
- Replace `LocalDeveloperAccessPolicy` at milestone 10.

## MCP trial findings

A temporary Spring AI 2.1.0 STDIO server (in a session scratchpad, not in the project) worked with Claude Code 2.1.332 over MCP 2026-07-28: `server/discover`, `tools/list`, `tools/call`.

| Finding | Action |
|---|---|
| Starter `spring-ai-starter-mcp-server`; `spring.ai.mcp.server.stdio=true`, `protocol=MODERN`; `web-application-type=none` | Starting configuration |
| Process exits at once without `spring.main.keep-alive=true` | Set it |
| **Unresolved:** with it set, the process does not exit when input closes; an orphan remained | Add and test clean shutdown |
| Tools default to `readOnlyHint: false`, `destructiveHint: true` | Declare tools read-only |
| Only `2026-07-28` advertised | Older clients need other configuration |
| Console logging was disabled | Keep standard output for protocol messages only |

The trial does not decide the transport (OQ-4).

## Open decisions

| ID | Topic | Recommendation |
|---|---|---|
| OQ-1 | How users find a `patientId` (milestone 8) | Limited patient search |
| OQ-4 | Transport and authentication | STDIO first, HTTP at milestone 10 |
| OQ-35 | Loader `DELETE` and `TRUNCATE` | Decide at milestone 6 |

Still Proposed: Spring Security, Claude Code as client, tool catalogue, remaining security and testing proposals, roadmap.
