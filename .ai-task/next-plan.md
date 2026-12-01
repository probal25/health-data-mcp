# Next Plan: Milestone 9, Connect Claude Code

**Status: draft summary. Not approved.** First get the owner's review of milestone 8. Then refine this, show it and wait for approval.

## Objective

End-to-end use from Claude Code.

## Done when

Example questions produce correct tool calls and answers.

## Scope

| Include | Exclude |
|---|---|
| Documented local configuration | HTTP and authentication (milestone 10) |
| Example questions with expected tool calls | New tools or schema changes, unless a question shows a gap |
| Reviewing tool descriptions against real model behaviour | Writing data |

## Questions to settle in the plan

| Question | Suggestion |
|---|---|
| Where are the example questions kept? | A document in the repository, reviewed when descriptions change |
| Shared client configuration | `.mcp.json` is ignored by Git; consider an example file without machine paths |
| How are answers checked? | A manual checklist first |
