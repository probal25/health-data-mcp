# Health Data MCP Server

Read-only retrieval of **synthetic** healthcare data through MCP.
Design: [PROPOSED_ARCHITECTURE.md](PROPOSED_ARCHITECTURE.md).
Purpose of each package and file: [PROJECT_STRUCTURE.md](PROJECT_STRUCTURE.md).
Visual progress tracker: open [docs/progress/index.html](docs/progress/index.html) in a browser.

Current stage: milestone 11 (testing and documentation), awaiting review. Eight read-only MCP tools retrieve the synthetic data.

Over STDIO the local developer can read every synthetic patient. Over HTTP a signed-in user reads only
assigned patients. Both are for use on one machine only.

## Requirements

- JDK 21
- Docker
- Claude Code, to connect a client (checked with 2.1.333)

Maven is provided by the wrapper (`./mvnw`).

**Every new terminal needs Java 21** before any command in this file: with SDKMAN run `sdk env`
(it reads `.sdkmanrc`), otherwise set `JAVA_HOME` to a JDK 21. With an older Java the build fails
with `COMPILATION ERROR`.

## First run

Run all commands from the project root.

```sh
cp -n .env.example .env     # then set the local passwords in .env
sdk env                     # select Java 21
docker compose up -d --wait # start PostgreSQL 18 on localhost:5434
./mvnw verify               # build and test (tests start their own database)
./mvnw spring-boot:run -Dspring-boot.run.profiles=migrate  # create or update the schema
./mvnw spring-boot:run -Dspring-boot.run.profiles=load     # fill the empty database
./mvnw spring-boot:run      # connects read-only, logs the database version, then exits
```

Compose stops with `required variable ... is missing a value` when `.env` is missing or incomplete.
`./mvnw verify` does not test the sign-in server; see "Tests".

### Windows PowerShell

The other commands in this file are for a Unix shell. In PowerShell use `.\mvnw.cmd` instead of
`./mvnw`, and put quotes around each `-D...` argument. Set `JAVA_HOME` to a JDK 21.

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env                # set the local passwords
docker compose up -d --wait
.\mvnw.cmd verify
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=migrate"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=load"
.\mvnw.cmd spring-boot:run
```

## Tests

The project holds two separate Maven projects, so there are two commands. Both run from the project
root and need no `.env`. The first needs Docker.

```sh
./mvnw verify                            # the MCP server, loader and database
./mvnw -f auth-server/pom.xml verify     # the sign-in server
```

[EXAMPLE_QUESTIONS.md](EXAMPLE_QUESTIONS.md) checks by hand what tests cannot: how a model uses the tools.

## MCP server

The `stdio` profile serves MCP revision `2026-07-28` over standard input and output, to a client
that starts the process itself. It has no authentication: use it locally only.

### Connect Claude Code

The database must be migrated and loaded (see "First run"). From the project root:

```sh
sdk env                     # Java 21, which also sets JAVA_HOME
docker compose up -d --wait
./mvnw package              # builds target/health-data-mcp-0.1.0-SNAPSHOT.jar
claude --strict-mcp-config --mcp-config mcp/claude-code.json
```

Then ask, for example, to summarise the patient with MRN `SYN-000001`. `/mcp` shows the server and
its tools. `--strict-mcp-config` leaves out every other configured MCP server.

[mcp/claude-code.json](mcp/claude-code.json) holds no machine paths. It names the jar with its
version, so update it when the version in `pom.xml` changes.

To check how Claude Code uses the tools, follow [EXAMPLE_QUESTIONS.md](EXAMPLE_QUESTIONS.md). It
also removes the built-in tools, so that answers can only come from this server.

#### Register the server instead

To have the server available without those options, register it once, from the project root:

```sh
claude mcp add health-data -- "$JAVA_HOME/bin/java" \
  -jar "$PWD/target/health-data-mcp-0.1.0-SNAPSHOT.jar" --spring.profiles.active=stdio
```

In PowerShell, build with `.\mvnw.cmd package` and register on one line:

```powershell
claude mcp add health-data -- "$env:JAVA_HOME\bin\java.exe" -jar "$PWD\target\health-data-mcp-0.1.0-SNAPSHOT.jar" --spring.profiles.active=stdio
```

To remove it again: `claude mcp remove health-data`.

The configuration file has been tried on macOS only, not on Windows.

### Tools

| Tool | Returns |
|---|---|
| `check_health` | `status` and `database`, each `UP` or `DOWN` |
| `search_patients` | At most 10 patients. Arguments: `mrn`, or `familyName` and `dateOfBirth` |
| `list_lab_tests` | Lab tests with their LOINC codes |
| `get_patient_summary` | A short picture of one patient. Argument: `patientId` |
| `get_admission_history` | Inpatient stays. Arguments: `patientId`; optional `fromDate`, `toDate`, `limit` |
| `get_diagnosis_history` | Recorded diagnoses. Arguments: `patientId`; optional `limit` |
| `get_lab_results` | Results. Arguments: `patientId`; optional `testType` (LOINC code), `limit` |
| `get_medication_history` | Medication orders. Arguments: `patientId`; optional `limit` |

Lists are newest first, except the patient search and the test list, which are ordered by name.
`limit` is 1 to 100, default 20. Dates are written `2026-11-30`.

- Start the client from the project root, so that the server finds `.env`.
- Run the jar, not `spring-boot:run`: Maven writes to standard output, which carries only protocol messages.
- Logs go to standard error. A client may label them as errors.
- The server stops when the client closes its input. It does not start if the database is unreachable.
- On Windows a running server locks the jar; disconnect the client before rebuilding.
- `stdio` cannot be combined with the `migrate` or `load` profile.

## MCP over HTTP with sign-in

The `http` profile serves the same tools on `http://localhost:8090/mcp` to signed-in users.
`auth-server/` is a small separate application on `localhost:9000` that signs them in.

1. Set the three `AUTH_..._PASSWORD` values in `.env` (see `.env.example`).
2. The database must be migrated and loaded. Build: `./mvnw package`.
3. Start the sign-in server, and in a second terminal the MCP server, both from the project root:

```sh
sdk env
./mvnw -f auth-server/pom.xml spring-boot:run
```

```sh
sdk env
"$JAVA_HOME/bin/java" -jar target/health-data-mcp-0.1.0-SNAPSHOT.jar --spring.profiles.active=http
```

4. Register the server with Claude Code once, and sign in. A browser opens; use a user below.

```sh
claude mcp add --transport http --client-id claude-code --callback-port 8765 \
  health-data-http http://localhost:8090/mcp
claude mcp login health-data-http
```

5. Ask, using only this server:

```sh
claude --strict-mcp-config --mcp-config mcp/claude-code-http.json
```

| User | Password in `.env` | May read |
|---|---|---|
| `clinician-a` | `AUTH_CLINICIAN_A_PASSWORD` | `SYN-000001` to `SYN-000008` |
| `clinician-b` | `AUTH_CLINICIAN_B_PASSWORD` | `SYN-000009` to `SYN-000015` |
| `clinician-none` | `AUTH_CLINICIAN_NONE_PASSWORD` | Nobody |

- A sign-in lasts 1 hour. Afterwards `/mcp` shows that the server needs authentication, Claude has none
  of its tools and says it cannot answer. Run `claude mcp login health-data-http` again.
- Five wrong passwords in a row lock that user for 5 minutes, even for the right password. The page
  looks the same as for a wrong password; the sign-in server logs the lock. A restart clears it.
- To change user, run `claude mcp logout health-data-http` and restart the sign-in server, because the
  browser may still be signed in there. Then log in again.
- A user may make 60 tool calls in any 60 seconds; more are refused with status 429 and a message
  saying how long to wait.
- Refused requests are logged by the MCP server; refused patient access is in the audit log.
- To remove the registration: `claude mcp remove health-data-http`.

## Database roles

| Role | Used by | Can |
|---|---|---|
| `DB_USER` (superuser) | Initialisation and manual inspection | Everything |
| `healthdata_owner` | `migrate` profile | Create and change the schema |
| `healthdata_loader` | `load` profile | Select, insert, update |
| `healthdata_app` | The application | Select; add audit entries |

`docker/initdb/01-roles.sql` creates the project roles **only when the database volume is empty**.

## Access and audit

| Profile | Who may read which patient |
|---|---|
| Every profile except `http` | The caller reads every patient (`local-developer` over STDIO) |
| `http` | Only assigned patients, for the signed-in user |

The loader assigns `SYN-000001` to `SYN-000008` to `clinician-a`, `SYN-000009` to `SYN-000015` to
`clinician-b`, and nothing to `clinician-none`.

Every patient access decision and search is written to `access_audit` before data is returned; if
that fails, the request fails. The application cannot read the log. Read it as the administrator:

```sh
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c \
  "SELECT occurred_at, caller_id, operation, patient_id, outcome FROM access_audit ORDER BY audit_id DESC LIMIT 20"'
```

A database created before milestone 10A needs recreating (see "Synthetic data"): migrating adds
the tables, but only a load writes the assignments.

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

In PowerShell, the large load is:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=load" "-Dspring-boot.run.arguments=--healthdata.synthetic.size=large"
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

## Known limitations

| Area | Limitation |
|---|---|
| Use | One developer machine and synthetic data only. Not a medical or compliant system |
| Platforms | Checked on macOS. The last recorded use of Windows was at milestone 5; the sign-in server, HTTP and the client configurations have not been tried there |
| Transport security | Plain HTTP, although the MCP specification requires HTTPS for sign-in endpoints |
| Sign-in | No refresh token or token revocation; no `iss` in the sign-in answer; keys change when the sign-in server restarts, and old tokens work until the MCP server fetches the new keys |
| Lockout and rate limit | Kept in memory, for one server. Anyone on the machine can lock a demonstration user |
| STDIO | No authentication and no rate limit |
| Requests | The HTTP server sets no limit on the size of a request |
| Tool errors | A rejected argument may be reported twice in one message. A number too large for the argument type gives an unfiltered library message (`OQ-53`) |
| Lists | At most the 100 newest records (`OQ-60`) |
| Audit log | Read with SQL; the administrator can change it; no retention rules |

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
