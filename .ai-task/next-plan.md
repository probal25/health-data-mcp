# Next Plan: Milestone 4, Database Migrations

**Status: draft summary. Not approved.** Refine it, show it to the owner and wait for approval.

## Objective

Turn the approved schema (architecture sections 5 and 6) into Flyway migrations, and prove with tests that every rule rejects bad data.

## Done when

An empty database migrates cleanly and the constraint tests pass.

## Scope

| Include | Exclude |
|---|---|
| Nine tables, constraints, indexes | Repositories and services (milestone 5) |
| Triggers and database roles | Synthetic dataset (milestone 6), apart from small test fixtures |
| Constraint tests | MCP (milestone 7), access audit log (deferred, OQ-3), deferred indexes |

## Proposed steps

1. **Dependencies:** add Flyway support. Expected: `spring-boot-starter-flyway` and `flyway-database-postgresql`; verify names and versions against Spring Boot 4.2.0.
2. **Migrations** in `src/main/resources/db/migration/`:
   - `V1` extension `btree_gist` and the nine tables, reference tables before clinical tables
   - `V2` unique, partial unique and exclusion constraints, and the approved indexes
   - `V3` triggers
   - `V4` grants for database roles
3. **Triggers:**
   - `updated_at` on all nine tables
   - reject a future `date_of_birth`
   - admission only on an `INPATIENT` encounter, checked on both tables
   - `admitted_at >= started_at`
   - `discharged_at` equals `ended_at`, or both empty
4. **Roles:** migration owner, data loader, read-only application. Run the application as the read-only role and Flyway as the owner.
5. **Tests** with Testcontainers: clean migration; one valid and at least one invalid case per rule; the section 6.7 examples load; deletion is restricted; the application role cannot write.
6. **Finish:** update `README.md`, the architecture document and these notes.

## Design points to watch

- Discharging a patient updates two tables, so cross-table triggers must be **deferrable constraint triggers** checked at commit.
- Triggers that read a related row must lock it, or concurrent transactions can break the rule. Test this.
- `CHECK` passes on `NULL`. `numeric` accepts `NaN` and infinity, so reject them explicitly.
- `@ServiceConnection` gives the application and Flyway the container's superuser. Role tests need separate connections.
- The current Compose user is a superuser. Changing users may require recreating the local volume (`docker compose down -v`); ask first.

## Questions to settle in the plan

| Question | Suggestion |
|---|---|
| How are role passwords supplied? | Environment or a container init script, never in migrations |
| Exact MRN pattern? | `SYN-` plus six digits (inferred from examples; confirm) |
| Which time zone defines "future" birth date? | UTC |
| Allow editing a migration before the first commit? | Yes until shared; afterwards add new versions only |
