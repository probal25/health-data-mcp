# Progress

Last updated: 2026-11-30

## Status

| Milestone (architecture section 13) | State |
|---|---|
| 1. Domain model | Decisions approved |
| 2. PostgreSQL schema | Approved; reviewed on paper only, never run in a database |
| 3. Project setup | Reviewed and accepted by the owner on 2026-11-30 |
| 4. Database migrations | Plan approved on 2026-11-30; not implemented |
| 5 to 11 | Not started |

## History

1. Designed the domain and schema in chat.
2. Wrote `PROPOSED_ARCHITECTURE.md`.
3. Owner approved the schema recommendations (OQ-2, 3, 5-9, 14, 15, 19, 20).
4. Owner approved project setup (OQ-10, 11, 12, 21, 23, 24) and later PostgreSQL 18 (OQ-25), Flyway, JUnit.
5. Owner approved the milestone 3 plan with package `ws.probal.healthdata`, JUnit 6 and the four-package layout.
6. Built milestone 3 and ran the Claude Code connection trial.
7. Created these handoff notes.

## Repository state

- Branch `master`; the first commit holds milestone 3.
- `.env` holds a generated local database password and is ignored by Git. Never copy it into notes or commits.
- `.idea/` is ignored. `.ai-prompts/` and `.ai-task/` are not ignored.
- The Compose database was running and healthy on `localhost:5434` when these notes were written. It had no project tables.

## What exists

| Path | Purpose |
|---|---|
| `pom.xml`, `mvnw`, `.mvn/` | Maven 3.9.16 wrapper, Spring Boot 4.2.0, project-level Maven settings |
| `.sdkmanrc` | JDK 21.0.6 (machine default is Java 8) |
| `compose.yaml`, `.env.example` | PostgreSQL 18, volume at `/var/lib/postgresql` |
| `src/main/java/ws/probal/healthdata/` | Application class; `domain`, `application`, `persistence`, `mcp` packages |
| `persistence/DatabaseConnectionCheck.java` | Logs the database version at startup |
| `src/main/resources/application.yaml` | Datasource; imports `.env` |
| `src/test/java/.../DatabaseConnectionTests.java` | Testcontainers connection test |
| `README.md` | Run and stop instructions |

## Last verification

`./mvnw clean verify` on Java 21: 1 test passed. The application connected to PostgreSQL 18.7.

```sh
sdk env
docker compose up -d --wait
./mvnw verify
./mvnw spring-boot:run   # connects, then exits
docker compose down
```

Ports 5432 and 5433 belong to the owner's other containers. Do not touch them.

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
