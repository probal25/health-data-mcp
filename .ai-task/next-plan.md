# Next Plan: Milestone 10, Security and Authorization

## Still open from earlier milestones

| Item | Note |
|---|---|
| `OQ-60` | Pending; see architecture section 12.9 |
| Push | Milestone 9 and the visual tracker are not pushed; only when the owner asks |
| Tracker | When milestone 10 is planned, fill in its section in `docs/progress/` |

## Scope

**Status: draft summary. Not approved.** Refine it, show it to the owner and wait for approval.

Done when (architecture section 13): the authorization matrix passes; unauthorized access is refused and logged.

| Include | Source |
|---|---|
| Streamable HTTP with authentication | `OQ-4` |
| Patient-level policy replacing `LocalDeveloperAccessPolicy` and `ToolCaller` | `OQ-18` |
| Audit log | `OQ-3` |
| Rate limiting | `OQ-50` |
| Search access filter moved into the query | Section 2.9 |
| Revisit oversized-number errors | `OQ-53` |

| Question to settle in the plan | Note |
|---|---|
| Which identity provider for local development? | |
| Who may read which patient? | Needs a data model and a migration |
| Does STDIO remain beside HTTP? | `EXAMPLE_QUESTIONS.md` and `mcp/claude-code.json` use it |
| Is this one milestone or several? | The scope is large |
