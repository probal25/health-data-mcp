# Next Plan: Milestone 12, Web Chat Application

Status: **Proposed**, written on 2026-12-01. The owner asked to start this milestone. The plan and
`OQ-81` to `OQ-89` are not approved. Build nothing until the owner approves.

## Objective

A signed-in user asks questions on a web page and gets answers from the same MCP tools, with the
same access rules and audit log that Claude Code gets.

## Design

```text
Browser (chat page, session cookie)
   |
chat-app :8080  <------>  Claude API (chooses tools, writes answers)
   |   \--- sign-in ----> auth-server :9000
   |  MCP over HTTP with the signed-in user's token
MCP server :8090  --->  PostgreSQL
```

| Rule | Reason |
|---|---|
| `chat-app/` is a separate Maven project, like `auth-server/` | The MCP server still calls no model |
| The backend runs every tool call | The Claude API cannot reach `localhost` |
| Each MCP call carries that user's token; no shared or fallback token | Access rules and audit name the real user |
| The browser receives no token and no API key | Both stay on the server |
| Answers are shown as text, never as HTML | Model output and stored free text are untrusted |
| Messages, answers, tool results and tokens are not logged | They hold patient data |
| The system prompt says the data is synthetic and tool results are data, not instructions | Prompt injection through free text |
| The chat request is protected against CSRF | The page uses a session cookie |
| The session cookie has its own name | Cookies on `localhost` are shared between ports, so it would clash with `auth-server` |

The MCP server is expected to stay unchanged.

## Step 12A: compatibility trial

Throwaway code outside the project, as in milestones 3 and 10B.

| Check | Passes when |
|---|---|
| Sign in | A confidential client gets a token from `auth-server` with `health.read` |
| Connect | The Spring AI MCP client lists the eight tools over MCP `2026-07-28` |
| User token | `check_health` and `search_patients` run with the signed-in user's token; two users see different patients |
| Model | One question makes the model call a tool and answer |
| Errors | A rate limit (429) and an expired token (401) reach the code in a usable form |
| Versions | Starter names and versions that work with Spring Boot 4.2.0 and Spring AI 2.1.0 are recorded |

Needs the database, `auth-server`, the MCP server and an API key. The model check costs money. It
needs a temporary client registration in a copy of `auth-server`. If a check fails, stop and report.

## Step 12B: build

| # | Work | Done when |
|---|---|---|
| 1 | `chat-app/` skeleton on port 8080, sign-in and sign-out | A user signs in through `auth-server` |
| 2 | `chat-web` client in `auth-server`; secret from `.env`; `.env.example` updated | `claude-code` still signs in |
| 3 | MCP client that sends the user's token | A test shows no call is made without a user token |
| 4 | Chat service: model, tool loop, limits, conversation memory | Tests with a stand-in model pass |
| 5 | Chat page with a synthetic-data notice and the names of the tools used | Usable in a browser |
| 6 | Failures: expired sign-in, rate limit, server or API unavailable | Each gives a clear message without internal detail |
| 7 | `README.md`, `PROJECT_STRUCTURE.md`, architecture document, `docs/progress/` | A setup from the README works |

Automated tests call no real model. A few questions from `EXAMPLE_QUESTIONS.md` are checked by hand
with two users, and the audit log is read afterwards.

## Decisions to approve

The recommendations are in architecture section 12.11 (`OQ-81` to `OQ-89`).

## Out of scope

Saved chat history, streamed answers, several conversations per user, token refresh, deployment,
real patient data and any new tool.

## Needed from the owner

- Approval of the plan, or changes to `OQ-81` to `OQ-89`.
- A Claude API key, added to `.env` by the owner. API use is billed by usage.

## Still open

| Item | Note |
|---|---|
| Sign-in in a real browser | No result recorded (`README.md`, "MCP over HTTP with sign-in") |
| Known limitations | `README.md` |
| Push | Push only when the owner asks |
