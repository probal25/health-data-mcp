# Project Structure

What each package and file is for. Design reasons are in [PROPOSED_ARCHITECTURE.md](PROPOSED_ARCHITECTURE.md).

## Layers

| Package | Responsibility | May depend on |
|---|---|---|
| `domain` | What the healthcare data means | The JDK only |
| `application` | What the system does, and who may do it | `domain` |
| `persistence` | How data is read from PostgreSQL | `domain`, `application.repository` |
| `mcp` | How AI clients call the system (empty until milestone 7) | `domain`, `application` except `repository` |

`ArchitectureTests` checks these rules.

A request flows in one direction:

```text
caller -> application.service -> application.access      (may this caller read this patient?)
                              -> application.repository  (interface)
                                   -> persistence.repository (SQL) -> PostgreSQL
```

## Main code

Paths are below `src/main/java/ws/probal/healthdata/`.

| File | Purpose |
|---|---|
| `HealthDataMcpApplication` | Starts the application |

### `domain`: healthcare concepts

Plain Java records and enums, with no Spring or SQL.

| Package | File | Purpose |
|---|---|---|
| `patient` | `Patient` | A person receiving care; calculates age |
| | `SexAtBirth` | Sex recorded at birth |
| `encounter` | `EncounterRecord` | One contact with the health system |
| | `EncounterClass` | Outpatient, emergency or inpatient |
| | `AdmissionRecord` | An inpatient stay; knows whether it is ongoing |
| | `AdmissionType` | How urgent the admission was |
| | `AdmissionSource` | Where the patient came from |
| | `DischargeDisposition` | Where the patient went |
| `diagnosis` | `DiagnosisRecord` | A condition recorded in one encounter |
| | `DiagnosisRole` | Primary or secondary |
| `lab` | `LabTest` | A kind of test, identified by LOINC code |
| | `LabResult` | One result: value, unit, range, flag and times |
| | `LabResultStatus` | Pending, final, corrected or cancelled |
| | `AbnormalFlag` | The flag reported by the laboratory |
| `medication` | `MedicationOrder` | An order, not proof the drug was taken |
| | `MedicationStatus` | Active, completed or stopped |
| `query` | `DateRange` | Optional from and to dates, as whole UTC days |
| | `ResultLimit` | Maximum list size: default 20, at most 100 |
| | `Bounded` | A list plus a "more records exist" flag |
| | `InvalidRequestException` | A caller's value breaks a rule |

`query` holds what a caller may ask for. The other packages hold what the answer contains.

### `application`: use cases and rules

| Package | File | Purpose |
|---|---|---|
| `service` | `PatientSummaryService` | Use case: short summary of a patient, from one database snapshot |
| | `AdmissionService` | Use case: admission history |
| | `DiagnosisService` | Use case: diagnosis history |
| | `LabResultService` | Use case: lab results, optionally for one test |
| | `MedicationOrderService` | Use case: medication order history |
| | `UnknownLabTestException` | The requested LOINC code does not exist |
| `access` | `PatientAccess` | The gate every use case passes before reading patient data |
| | `AccessPolicy` | Interface: may this caller read this patient? |
| | `LocalDeveloperAccessPolicy` | Current policy: allows everything, for local use only |
| | `Caller` | Who is asking |
| | `PatientNotAccessibleException` | Patient unknown or refused; both look the same |
| `repository` | `PatientRepository` | Interface: read patients |
| | `EncounterRepository` | Interface: read encounters |
| | `AdmissionRepository` | Interface: read inpatient stays |
| | `DiagnosisRepository` | Interface: read diagnoses |
| | `LabResultRepository` | Interface: read lab tests and results |
| | `MedicationOrderRepository` | Interface: read medication orders |
| `result` | `PatientSummary` | What the summary use case returns |
| | `LabHistory` | What the lab result use case returns |
| `config` | `ApplicationConfiguration` | Provides the clock |

The repository interfaces belong to `application` because the services decide what they need.
`persistence` implements them, so services never depend on SQL.

### `persistence`: database access

| Package | File | Purpose |
|---|---|---|
| `repository` | `JdbcPatientRepository` | SQL for patients |
| | `JdbcEncounterRepository` | SQL for encounters |
| | `JdbcAdmissionRepository` | SQL for inpatient stays, including date overlap |
| | `JdbcDiagnosisRepository` | SQL for diagnoses |
| | `JdbcLabResultRepository` | SQL for lab tests and results |
| | `JdbcMedicationOrderRepository` | SQL for medication orders |
| | `Columns` | Shared column reading and time conversion |
| `health` | `DatabaseConnectionCheck` | Stops startup early if the database is unreachable |

### `mcp`

Empty until milestone 7. Tools will only translate requests and results.

## Configuration and database

| Path | Purpose |
|---|---|
| `pom.xml` | Build and dependencies |
| `compose.yaml` | Local PostgreSQL |
| `.env.example` | Template for local passwords |
| `docker/initdb/01-roles.sql` | Creates the owner, loader and read-only app roles |
| `src/main/resources/application.yaml` | Default settings: connect as the read-only role |
| `src/main/resources/application-migrate.yaml` | `migrate` profile: run Flyway as the owner |
| `src/main/resources/db/migration/V1__tables.sql` | Tables, keys and row rules |
| `.../V2__indexes_and_exclusion.sql` | Indexes and the inpatient overlap rule |
| `.../V3__triggers.sql` | Rules that need triggers |
| `.../V4__grants.sql` | Role privileges |

## Tests

Paths are below `src/test/java/ws/probal/healthdata/`.

| Package | File | What it checks or provides |
|---|---|---|
| `support` | `TestPostgres` | A PostgreSQL container with the project roles |
| | `DatabaseTest` | Base class: migrated, empty database and row builders |
| | `RetrievalTest` | Base class: the application on that database, reading as the app role |
| `architecture` | `ArchitectureTests` | Package dependency rules |
| `domain.patient` | `PatientTests` | Age calculation |
| `domain.query` | `QueryRuleTests` | Date ranges, limits and truncation |
| `application.service` | `UseCaseExampleTests` | The five use cases on the example data |
| | `RetrievalBoundaryTests` | Limits, ordering, date boundaries, patient isolation |
| | `AccessControlTests` | Every use case checks access first |
| | `PatientSummarySnapshotTests` | A summary is consistent during concurrent writes |
| `persistence.repository` | `QueryPlanTests` | Patient queries use indexes |
| `persistence.health` | `DatabaseConnectionTests` | The application connects |
| `database` | `PatientAndCatalogConstraintTests` | Rules for patients and reference tables |
| | `EncounterAndAdmissionConstraintTests` | Rules for encounters and admissions |
| | `ClinicalRecordConstraintTests` | Rules for diagnoses, results and medications |
| | `AdmissionConsistencyTests` | Trigger rules across encounter and admission |
| | `AdmissionConcurrencyTests` | Those rules under concurrent writes |
| | `SchemaIntegrityTests` | References, required columns, timestamps and indexes |
| | `DatabaseRoleTests` | Role privileges |
| | `MigrationStartupTests` | Migrations run only with the `migrate` profile |

`src/test/resources/fixtures/section-6-7-examples.sql` holds the example data of architecture section 6.7.

## Where to add something

| To add | Put it in |
|---|---|
| A healthcare concept | `domain.<subject>` |
| A use case | `application.service`; call `PatientAccess.require` first and add it to `AccessControlTests` |
| A new query | An interface method in `application.repository`, SQL in `persistence.repository`, a case in `QueryPlanTests` |
| An access rule | `application.access` |
| A schema change | A new migration with its grants |
| An MCP tool | `mcp` |
