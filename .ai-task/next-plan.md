# Next Plan: Milestone 5, Repositories and Services

**Status: draft summary. Not approved.** Refine it, show it to the owner and wait for approval.

## Objective

Retrieval logic for the five proposed use cases (architecture section 7), without MCP.

## Done when

All five use cases pass integration tests without MCP.

## Scope

| Include | Exclude |
|---|---|
| Domain types, repository interfaces and SQL implementations | MCP (milestone 7) |
| Services with date rules, result limits and "more available" indicators | Synthetic dataset (milestone 6), apart from test fixtures |
| Access-policy interface in the service layer | Authentication and real authorization (milestone 10) |
| Query plan checks | Deferred indexes, unless a query needs them |

## Proposed steps

1. Settle the open questions below.
2. Domain records in `domain`; repository interfaces and services in `application`; SQL in `persistence`.
3. Access policy, initially "local developer may read all synthetic patients" (proposed in section 8.2).
4. Integration tests that reuse `DatabaseTest` and the section 6.7 fixtures, connecting as `healthdata_app` for reads.
5. A test for package dependency rules (ArchUnit is a proposed addition).
6. Update `README.md`, the architecture document and these notes.

## Design points to watch

- The app role is read-only; fixtures must be written as the loader.
- A patient summary runs several queries. Decide whether it needs one consistent snapshot (a read-only `REPEATABLE READ` transaction is fine, because the isolation rule applies to writes).
- Return "does not exist" and "not allowed" the same way.
- Date filters on lab results use `collected_at`. An empty abnormal flag is not "normal".
- Avoid layers that only forward calls.

## Questions to settle in the plan

| ID | Question | Suggestion |
|---|---|---|
| OQ-26 | JDBC library | `JdbcClient` |
| OQ-13 | Patient identifier | Internal number |
| OQ-16 | Date range | `fromDate`, `toDate`, UTC, inclusive of overlapping stays |
| OQ-17 | `testType` | LOINC code |
| OQ-18 | Authorization model | Interface now, assigned patients later |
| OQ-22 | Limits | Default 20, maximum 100 |
| OQ-1 | Patient search | Decide whether it belongs here; it needs a deferred index only at larger scale |
