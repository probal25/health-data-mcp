# Next Plan: Milestone 8, Initial Tools

**Status: draft summary. Not approved.** Milestone 7 must be reviewed first. Refine this, show it to the owner and wait for approval.

## Objective

Useful retrieval through MCP.

## Done when

Protocol and tool tests pass; limits and errors are verified.

## Scope

| Include | Exclude |
|---|---|
| The tools of architecture section 7 over the existing services | HTTP and authentication (milestone 10) |
| A way to find a `patientId` (OQ-1) | Client documentation and example questions (milestone 9) |
| A way to list lab tests (OQ-17) | Writing data |
| Input parsing, error mapping and response shapes | Audit logging (OQ-3) |

## Design points to watch

See "For milestone 8" in `progress.md`.

- Tool descriptions are what the model reads; state caveats (orders are not administration, empty flag is not "normal", history is not current conditions).
- Never pass exception messages from unexpected failures to the client.
- Limit the length of free text (`SYN-000015`) and treat it as data.
- Unknown and refused patients must look the same.
- Output schemas for nested records, dates and missing values.

## Questions to settle in the plan

| Question | Suggestion |
|---|---|
| OQ-1: patient search | Limited search by MRN, or family name plus birth date |
| Which tools come first | One tool end to end, then the rest |
| Listing lab tests | A small separate tool |
| Maximum free-text length | To be proposed |
| Rate limiting (section 7.1) | Decide whether it waits for milestone 10 |
