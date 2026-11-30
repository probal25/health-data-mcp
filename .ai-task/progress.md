# Progress

Last updated: 2026-11-30

## Status

| Milestone (architecture section 13) | State |
|---|---|
| 1. Domain model | Decisions approved |
| 2. PostgreSQL schema | Approved; now run in a database by milestone 4 |
| 3. Project setup | Reviewed and accepted by the owner on 2026-11-30 |
| 4. Database migrations | Reviewed and accepted by the owner on 2026-11-30 |
| 5. Repositories and services | **Next**: not planned in detail or approved |
| 6 to 11 | Not started |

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

## Repository state

- Branch `master`; milestones 3 and 4 are committed. Nothing has been pushed.
- `.env` holds generated local database passwords and is ignored by Git. Never copy it into notes or commits.
- `.idea/`, `out/` and `.mcp.json` are ignored.
- The Compose database was running on `localhost:5434`, migrated to version 4, with no data.

## What milestone 4 added

| Path | Purpose |
|---|---|
| `docker/initdb/01-roles.sql` | Owner, loader and read-only app roles; shared by Compose and tests |
| `src/main/resources/db/migration/V1` to `V4` | Tables, indexes and exclusion, triggers, grants |
| `src/main/resources/application-migrate.yaml` | Flyway as the owner; disabled by default |
| `src/test/java/.../database/` | Constraint, trigger, concurrency, role and startup tests |
| `src/test/resources/fixtures/` | Architecture section 6.7 examples |

## Last verification

`./mvnw clean verify` on Java 21: 185 tests passed. With the row lock removed in a scratch copy, both concurrency tests failed as expected. The recreated local database migrated and the app connected.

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

- `DatabaseTest` (test code) offers a migrated container and row builders. Reuse it for repository tests.
- The fixtures set explicit IDs, so identity sequences do not advance. Default inserts after loading them collide. The milestone 6 loader must handle this.
- Loader has no `DELETE` or `TRUNCATE` (OQ-35, milestone 6).
- Each new table needs its own grants.
- The app does not check at startup that the schema is migrated.

## MCP trial findings (for milestones 7 and 8)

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
| OQ-26 | `JdbcClient` or Spring Data JDBC (milestone 5) | `JdbcClient` (the connection check already uses it, which does not decide this) |
| OQ-1 | How users find a `patientId` | Limited patient search |
| OQ-4 | Transport and authentication | STDIO first, HTTP at milestone 10 |
| OQ-13 | Patient identifier in tools | Internal number |
| OQ-16 | Date range format | `fromDate`, `toDate`, UTC |
| OQ-17 | `testType` meaning | LOINC code |
| OQ-18 | Authorization model | Assigned patients |
| OQ-22 | Result limits | Default 20, maximum 100 |

Still Proposed: Spring Security, Claude Code as client, tool catalogue, security and testing proposals, roadmap.
