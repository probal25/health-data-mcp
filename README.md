# Health Data MCP Server

Read-only retrieval of **synthetic** healthcare data through MCP.
Design: [PROPOSED_ARCHITECTURE.md](PROPOSED_ARCHITECTURE.md).
Purpose of each package and file: [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md).

Current stage: milestone 6 (synthetic data). There are no MCP tools yet.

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
./mvnw spring-boot:run -Dspring-boot.run.profiles=load     # fill the empty database
./mvnw spring-boot:run      # connects read-only, logs the database version, then exits
```

## Database roles

| Role | Used by | Can |
|---|---|---|
| `DB_USER` (superuser) | Initialisation and manual inspection | Everything |
| `healthdata_owner` | `migrate` profile | Create and change the schema |
| `healthdata_loader` | `load` profile | Select, insert, update |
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

## Synthetic data

All people and events are invented. The `load` profile fills an **empty**, migrated database:

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=load      # 50 patients
./mvnw spring-boot:run -Dspring-boot.run.profiles=load \
  -Dspring-boot.run.arguments=--healthdata.synthetic.size=large   # 2,000 patients
```

| Setting (`healthdata.synthetic.`) | Default | Meaning |
|---|---|---|
| `size` | `small` | `small` or `large` |
| `as-of-date` | `2026-11-30` | The day the data describes; from the default up to today (UTC) |
| `seed` | `20261130` | Fixes the generated patients |

To reload, delete the local database and start again:

```sh
docker compose down -v
docker compose up -d --wait
./mvnw spring-boot:run -Dspring-boot.run.profiles=migrate
./mvnw spring-boot:run -Dspring-boot.run.profiles=load
```

Patients with known cases (generated patients start at `SYN-000101`):

| MRN | Case |
|---|---|
| `SYN-000001` | Diabetes outpatient with an HbA1c trend (architecture section 6.7) |
| `SYN-000002` | Ongoing inpatient with a pending result (section 6.7) |
| `SYN-000003` | No encounters |
| `SYN-000004` | Encounters without clinical records |
| `SYN-000005` | Over 100 diagnoses, results and orders; 24 stays |
| `SYN-000006` | Emergency visit, back-to-back stays, stay over New Year, inpatient without admission |
| `SYN-000007` | Ongoing emergency visit |
| `SYN-000008` | Died during a stay |
| `SYN-000009` | Corrected, cancelled, critical, one-sided, unflagged and textual results |
| `SYN-000010` | Stopped, repeated and planned-to-end orders |
| `SYN-000011` | Newborn |
| `SYN-000012` | Born on 29 February, sex unknown |
| `SYN-000013`, `SYN-000014` | Identical names |
| `SYN-000015` | Very long and instruction-like free text |

## Code sets

Diagnosis codes are from ICD-10-CM (2027 release). Reference ranges and doses are illustrative and not for clinical use.

This material contains content from LOINC (http://loinc.org). LOINC is copyright © 1995-2026, Regenstrief Institute, Inc. and the Logical Observation Identifiers Names and Codes (LOINC) Committee and is available at no cost under the license at http://loinc.org/license. LOINC® is a registered United States trademark of Regenstrief Institute, Inc.

## Stop

```sh
docker compose down         # keeps the data
docker compose down -v      # deletes the local database volume
```

Changing a database password in `.env` after the first start has no effect on an existing volume.
A volume created before milestone 4 has no project roles, so recreate it.

## Maven settings

`.mvn/settings.xml` replaces your user-level Maven settings for this project, so dependencies come from Maven Central.
