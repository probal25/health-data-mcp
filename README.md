# Health Data MCP Server

Read-only retrieval of **synthetic** healthcare data through MCP.
Design: [PROPOSED_ARCHITECTURE.md](PROPOSED_ARCHITECTURE.md).
Purpose of each package and file: [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md).

Current stage: milestone 5 (repositories and services). There are no MCP tools yet.

The access policy currently allows every caller to read every synthetic patient. Keep the application local.

## Requirements

- JDK 21 (with SDKMAN: `sdk env`, which reads `.sdkmanrc`)
- Docker

Maven is provided by the wrapper (`./mvnw`).

## First run

Run all commands from the project root.

```sh
cp -n .env.example .env     # then set the four local passwords in .env
sdk env                     # select Java 21
docker compose up -d --wait # start PostgreSQL 18 on localhost:5434
./mvnw verify               # build and test (tests start their own database)
./mvnw spring-boot:run -Dspring-boot.run.profiles=migrate  # create or update the schema
./mvnw spring-boot:run      # connects read-only, logs the database version, then exits
```

## Database roles

| Role | Used by | Can |
|---|---|---|
| `DB_USER` (superuser) | Initialisation and manual inspection | Everything |
| `healthdata_owner` | `migrate` profile | Create and change the schema |
| `healthdata_loader` | Data loading (milestone 6) | Select, insert, update |
| `healthdata_app` | The application | Select |

`docker/initdb/01-roles.sql` creates the project roles **only when the database volume is empty**.

## Migrations

Migrations are in `src/main/resources/db/migration/`. Run the `migrate` command after adding one.
Grant the roles access to any new table in the same or a later migration.

Until the migrations are shared, they may be edited; then recreate the local database.
Afterwards, only add new versions.

Writes that touch admissions, or an encounter's class or times, must use `READ COMMITTED`
(the PostgreSQL default). Discharging a patient must update `admission` and `encounter`
in one transaction.

## Stop

```sh
docker compose down         # keeps the data
docker compose down -v      # deletes the local database volume
```

Changing a database password in `.env` after the first start has no effect on an existing volume.
A volume created before milestone 4 has no project roles, so recreate it.

## Maven settings

`.mvn/settings.xml` replaces your user-level Maven settings for this project, so dependencies come from Maven Central.
