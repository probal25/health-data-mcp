# Project Structure

What each package and file is for. Design reasons are in [PROPOSED_ARCHITECTURE.md](PROPOSED_ARCHITECTURE.md).

## Layers

| Package | Responsibility | May depend on |
|---|---|---|
| `domain` | What the healthcare data means | The JDK only |
| `application` | What the system does, and who may do it | `domain` |
| `persistence` | How data is read from PostgreSQL, and how access is recorded | `domain`, `application.repository` |
| `mcp` | How AI clients call the system | `domain`, `application` except `repository` |
| `loader` | How synthetic data is created and written; `load` profile only | `domain` |

`ArchitectureTests` checks these rules. Nothing depends on `loader`.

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
| `access` | `Operation` | What a caller asked to do with patient data |
| | `AccessOutcome` | What was decided |
| | `AccessEvent` | One audit log entry |
| | `ReadScope` | Which patients a search may look at |
| `query` | `DateRange` | Optional from and to dates, as whole UTC days |
| | `ResultLimit` | Maximum list size: default 20, at most 100 |
| | `Bounded` | A list plus a "more records exist" flag |
| | `InvalidRequestException` | A caller's value breaks a rule |

`query` holds what a caller may ask for and `access` the words of access control. The other
packages hold what the answer contains.

### `application`: use cases and rules

| Package | File | Purpose |
|---|---|---|
| `service` | `PatientSummaryService` | Use case: short summary of a patient, from one database snapshot |
| | `AdmissionService` | Use case: admission history |
| | `DiagnosisService` | Use case: diagnosis history |
| | `LabResultService` | Use case: lab results, optionally for one test |
| | `LabTestCatalogService` | Use case: which lab tests exist |
| | `PatientSearchService` | Use case: find a patient by MRN, or name and birth date |
| | `MedicationOrderService` | Use case: medication order history |
| | `UnknownLabTestException` | The requested LOINC code does not exist |
| | `HealthService` | Use case: can the database be reached? |
| `access` | `PatientAccess` | The gate every use case passes before reading or listing patient data; records each decision |
| | `AccessPolicy` | Interface: which patients may this caller read? |
| | `LocalDeveloperAccessPolicy` | Allows everything, for local use only; every profile except `http` |
| | `AssignedPatientPolicy` | Only assigned patients; `http` profile |
| | `Caller` | Who is asking, and in which request |
| | `PatientNotAccessibleException` | Patient unknown or refused; both look the same |
| `repository` | `PatientRepository` | Interface: read patients |
| | `EncounterRepository` | Interface: read encounters |
| | `AdmissionRepository` | Interface: read inpatient stays |
| | `DiagnosisRepository` | Interface: read diagnoses |
| | `LabResultRepository` | Interface: read lab tests and results |
| | `MedicationOrderRepository` | Interface: read medication orders |
| | `DatabaseStatusRepository` | Interface: is the database reachable? |
| | `AssignmentRepository` | Interface: is a caller assigned to a patient? |
| | `AccessAuditRepository` | Interface: add to the audit log |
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
| | `JdbcAssignmentRepository` | SQL for assignments |
| | `JdbcAccessAuditRepository` | The application's only write: audit entries, in their own transaction |
| | `Columns` | Shared column reading and time conversion |
| `health` | `DatabaseConnectionCheck` | Stops startup early if the database is unreachable |
| | `JdbcDatabaseStatusRepository` | Reports whether the database answers now |

### `mcp`: the protocol adapter

Tools only translate requests and results. `stdio` manages the process in the `stdio` profile, and
`http` secures the `http` profile.

| Package | File | Purpose |
|---|---|---|
| `tool` | `HealthTool` | The `check_health` tool |
| | `HealthStatus` | Its response |
| | `PatientTool` | The `search_patients` and `get_patient_summary` tools |
| | `AdmissionTool` | The `get_admission_history` tool |
| | `DiagnosisTool` | The `get_diagnosis_history` tool |
| | `LabResultTool` | The `get_lab_results` tool |
| | `LabTestTool` | The `list_lab_tests` tool |
| | `MedicationOrderTool` | The `get_medication_history` tool |
| `response` | `PatientSearchResponse`, `PatientSummaryResponse` | Responses of the patient tools |
| | `AdmissionHistoryResponse`, `DiagnosisHistoryResponse`, `LabResultsResponse`, `MedicationHistoryResponse`, `LabTestListResponse` | Responses of the other tools, with their notices |
| | `PatientInfo`, `EncounterEntry`, `AdmissionEntry`, `DiagnosisEntry`, `LabResultEntry`, `LabTestInfo`, `MedicationOrderEntry` | One item of a response; `EncounterEntry` cuts long free text |
| (root) | `ProfileCombinationCheck` | Refuses profiles that must not run together |
| `input` | `ToolCaller` | Interface: who is calling |
| | `LocalToolCaller` | The local developer; every profile except `http` |
| | `DateInputs` | Reads date arguments |
| `error` | `ToolErrorBoundary` | Turns failures into safe messages and logs unexpected ones |
| | `ToolFailure` | A failed call, as shown to the client |
| `http` | `HttpSecurityConfiguration`, `HttpProperties` | Token checks, sign-in metadata and the rate limit |
| | `TokenToolCaller` | The signed-in user, from the token |
| | `ToolCallRateLimitFilter`, `SlidingWindowLimiter` | Tool calls per user in any 60 seconds |
| | `RefusedRequestLog` | Logs refused requests without tokens |
| `stdio` | `StdioConfiguration` | Replaces the transport |
| | `StdioSessionLifecycle` | Keeps the process running until input ends, then closes the application |
| | `EndOfInputStream` | Signals the end of standard input |

### `loader`: synthetic data

`run` assembles a dataset from `catalog`, `scenario` and `generator`, expressed in `model`,
and hands it to `writer`.

| Package | File | Purpose |
|---|---|---|
| `catalog` | `ReferenceCatalog` | Diagnosis codes, lab tests and drugs |
| | `CatalogDiagnosisCode`, `CatalogLabTest`, `CatalogDrug` | One reference entry; a lab test also decides flags |
| | `DoseUnit`, `Route`, `Frequency` | The allowed order values |
| | `FakeNames` | Names for invented people |
| `model` | `SyntheticDataset` | Everything one load writes |
| | `SyntheticPatient`, `SyntheticEncounter`, `SyntheticAdmission` | A person, a contact and a stay |
| | `SyntheticDiagnosis`, `SyntheticLabResult`, `SyntheticOrder` | Records of an encounter |
| | `SyntheticAssignment` | A demonstration user who may read one patient |
| `scenario` | `ScenarioPatients` | The hand-written patients and their MRNs |
| | `ExampleScenarios` | The patients of architecture section 6.7 |
| | `RecordCountScenarios` | No, some and very many records |
| | `EncounterScenarios` | Stays, emergency visits and death |
| | `ClinicalRecordScenarios` | Awkward lab results and orders |
| | `DemographicScenarios` | Newborn, leap day, identical names |
| | `FreeTextScenarios` | Long and instruction-like text |
| | `ScenarioValues` | Short notation for dates and numbers |
| | `DemoAssignments` | Which demonstration users may read which patients |
| `generator` | `BackgroundPatientGenerator` | One generated patient |
| | `HistoryGenerator`, `HistoryDensity` | That patient's encounters, and how many |
| | `LabResultGenerator` | Values, statuses and times of results |
| | `ClinicalProfile`, `AcuteIllness` | Which diagnoses, tests and drugs belong together |
| | `SeededChoices` | Repeatable random choices |
| `writer` | `SyntheticDataWriter` | Inserts a dataset, reference data first |
| | `TargetDatabase` | The tables and whether they have rows |
| `run` | `LoaderConfiguration`, `LoaderProperties`, `DatasetSize` | The `load` profile and its settings |
| | `LoadRunner` | Loads once at startup and logs row counts |
| | `DatasetAssembler` | Combines reference data, scenarios and generated patients |
| | `SyntheticDataLoader` | One transaction into an empty database |
| | `DatabaseNotEmptyException` | A load was refused |

## Sign-in server (`auth-server/`)

A separate Maven project, used only for local sign-in. Paths are below
`auth-server/src/main/java/ws/probal/healthdata/auth/`; client and token settings are in its
`application.yaml`.

| File | Purpose |
|---|---|
| `AuthServerApplication`, `AuthProperties` | Starts the server; its users and the MCP address |
| `DemoUsersConfiguration` | Demonstration users with hashed passwords from `.env` |
| `LoginLockout` | Locks a user for a while after several wrong passwords |
| `TokenAudienceConfiguration` | Every token is for the MCP server |
| `ResourceIndicatorFilter` | Refuses a request for a token for another server |

Its tests run with `./mvnw -f auth-server/pom.xml verify`:

| Test file | What it checks or provides |
|---|---|
| `SignInTest` | Base class: the running server and the steps of a sign-in |
| `SignInTests` | PKCE, redirect address, token content and audience |
| `SignInLockoutTests` | The lock as a browser meets it |
| `LoginLockoutTests` | When a user is locked and when the lock ends |
| `DemoUsersTests` | Passwords are required, hashed and not printed |

## Configuration and database

| Path | Purpose |
|---|---|
| `pom.xml` | Build and dependencies |
| `compose.yaml` | Local PostgreSQL |
| `.env.example` | Template for local passwords; the `.env` copy is ignored by Git |
| `mcp/claude-code.json` | Starts the packaged server from Claude Code |
| `mcp/claude-code-http.json` | Connects Claude Code to the HTTP server; no secret |
| `.human-step/steps-to-run.html` | Terminal steps to run and test everything on your own machine |
| `EXAMPLE_QUESTIONS.md` | Questions with expected tool calls and answers, and the results of checking them |
| `docs/progress/index.html` | Visual tracker: status, current work and finished product |
| `docs/progress/architecture.html` | Diagrams of how the parts communicate |
| `docs/progress/milestones.html` | One section for each milestone |
| `docs/progress/styles.css` | Shared style of the tracker |
| `docker/initdb/01-roles.sql` | Creates the owner, loader and read-only app roles |
| `src/main/resources/application.yaml` | Default settings: connect as the read-only role |
| `src/main/resources/application-migrate.yaml` | `migrate` profile: run Flyway as the owner |
| `src/main/resources/application-load.yaml` | `load` profile: connect as the loader role |
| `src/main/resources/application-stdio.yaml` | `stdio` profile: serve MCP over standard input and output |
| `src/main/resources/application-http.yaml` | `http` profile: serve MCP over HTTP to signed-in users |
| `src/main/resources/logback-spring.xml` | Console logging; on standard error in the `stdio` profile |
| `src/main/resources/db/migration/V1__tables.sql` | Tables, keys and row rules |
| `.../V2__indexes_and_exclusion.sql` | Indexes and the inpatient overlap rule |
| `.../V3__triggers.sql` | Rules that need triggers |
| `.../V4__grants.sql` | Role privileges |
| `.../V5__access_control.sql` | Assignment and audit tables with their grants |

## Tests

Paths are below `src/test/java/ws/probal/healthdata/`.

| Package | File | What it checks or provides |
|---|---|---|
| `support` | `TestPostgres` | A PostgreSQL container with the project roles |
| | `DatabaseTest` | Base class: migrated, empty database and row builders |
| | `RetrievalTest` | Base class: the application on that database, reading as the app role |
| | `SyntheticData` | Builds and loads the synthetic dataset |
| | `HttpServerTest`, `TestIssuer` | The application over HTTP, trusting tokens signed by the test |
| | `ServerCommand`, `RunningServer` | Start the server as a separate process |
| | `TestDatabaseFaults` | Pause a test database or drop its connections |
| `mcp` | `McpProtocolTests` | The MCP SDK client discovers, lists and calls |
| | `StdioProcessTests` | Clean standard output, and when the process ends |
| | `ToolCallTests` | Every tool on the synthetic dataset, and rejected calls |
| | `DatabaseOutageTests` | A stopped database is reported without details |
| | `DatabaseRecoveryTests` | An unresponsive database ends calls in bounded time; the server recovers |
| | `McpStartupTests` | The default profile serves nothing; unsafe profile combinations are refused |
| `mcp.http` | `HttpAccessTests` | Token checks, `Origin`, and the access matrix over HTTP |
| | `HttpRateLimitTests`, `SlidingWindowLimiterTests` | The rate limit |
| | `TokenToolCallerTests` | The caller comes from a verified token or not at all |
| | `HttpFailureTests` | No data or internals when the database, audit log or request fails |
| | `SignInServerOutageTests` | Nobody gets in while the sign-in server is unreachable |
| `mcp.tool` | `HealthToolTests`, `LabResultToolTests`, `ClinicalToolTests` | Argument and response mapping |
| `mcp.input` | `DateInputsTests` | Accepted and rejected dates |
| `mcp.response` | `EncounterEntryTests` | The free-text length limit |
| `mcp.error` | `ToolErrorBoundaryTests` | What the client sees and what is logged |
| `mcp.stdio` | `EndOfInputStreamTests` | End of input is signalled once |
| `application.service` | `HealthServiceTests` | The health use case |
| `loader` | `SyntheticDataRuleTests` | Loaded data obeys every rule, and each rule detects a bad row |
| | `DataRule` | The rules the database does not enforce, as SQL |
| `loader.run` | `DatasetAssemblerTests` | Repeatability, MRNs and settings |
| | `SyntheticDataLoaderTests` | All or nothing, empty database only, same content twice |
| | `LoadStartupTests` | Only the `load` profile writes data |
| `loader.scenario` | `ScenarioRetrievalTests` | Services return each scenario case |
| `architecture` | `ArchitectureTests` | Package dependency rules |
| `domain.patient` | `PatientTests` | Age calculation |
| `domain.query` | `QueryRuleTests` | Date ranges, limits and truncation |
| `application.service` | `UseCaseExampleTests` | The five use cases on the example data |
| | `PatientSearchTests` | Search matching and limit, and the lab test list |
| | `RetrievalBoundaryTests` | Limits, ordering, date boundaries, patient isolation |
| | `AccessControlTests` | Every use case checks and records access first |
| | `AuthorizationMatrixTests` | Caller, operation and patient with the assignment policy on a real database |
| | `PatientSummarySnapshotTests` | A summary is consistent during concurrent writes |
| `persistence.repository` | `QueryPlanTests` | Patient queries use indexes |
| | `QueryTimeoutTests` | A query without an answer is cancelled |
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
| A use case | `application.service`; call `PatientAccess.require` first, outside any transaction, add an `Operation`, and add it to `AccessControlTests` and `AuthorizationMatrixTests` |
| A new query | An interface method in `application.repository`, SQL in `persistence.repository`, a case in `QueryPlanTests` |
| An access rule | `application.access` |
| A synthetic case | `loader.scenario`, with a test in `ScenarioRetrievalTests` |
| A reference code | `ReferenceCatalog`, after checking it against its official source |
| A schema change | A new migration with its grants |
| An MCP tool | `mcp.tool`; call a service, set the read-only annotations and add it to `McpProtocolTests` |
