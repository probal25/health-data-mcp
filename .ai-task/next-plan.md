# Next Plan: Milestone 7, MCP Server

**Status: draft summary. Not approved.** Milestone 6 must be reviewed first. Refine this, show it to the owner and wait for approval.

## Objective

A working protocol endpoint.

## Done when

A test client lists and calls a trivial health-check tool, and `OQ-4` is decided.

## Scope

| Include | Exclude |
|---|---|
| Spring AI MCP server on the chosen transport | Healthcare tools (milestone 8) |
| One health-check tool without patient data | Patient search (OQ-1) |
| Protocol test with a client | Authentication (milestone 10) |

## Design points to watch

See "MCP trial findings" in `progress.md`.

- Set `spring.main.keep-alive=true` for STDIO.
- **Unresolved:** the process did not exit when its input closed. Add and test a clean shutdown.
- Declare tools read-only; the defaults are not.
- Keep standard output for protocol messages only.
- The server must not run in the `migrate` or `load` profile, and those must still exit.
- `DatabaseConnectionCheck` and startup order.

## Questions to settle in the plan

| Question | Suggestion |
|---|---|
| OQ-4: transport | STDIO first, HTTP at milestone 10 |
| Client revisions | `2026-07-28` only, unless another client needs more |
