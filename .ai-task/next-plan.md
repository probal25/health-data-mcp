# Next Plan: Milestone 12, Web Chat Application

Status: **Cancelled by the owner on 2026-12-02.** The web chat application will not be built; the
owner uses Claude (Claude Code, milestone 9) as the chat client. The 12A trial failed the pass bar
(architecture section 2.15). Nothing was built, and the text below is kept as a record only.

## Objective

A signed-in user asks questions on a web page and gets answers from the same MCP tools, with the
same access rules and audit log that Claude Code gets. The model runs on the owner's machine.

## Design

```text
Browser (chat page, session cookie)
   |
chat-app :8080  <------>  Ollama :11434, qwen3.5:9b (chooses tools, writes answers)
   |   \--- sign-in ----> auth-server :9000
   |  MCP over HTTP with the signed-in user's token
MCP server :8090  --->  PostgreSQL
```

| Rule | Reason |
|---|---|
| `chat-app/` is a separate Maven project, like `auth-server/` | The MCP server still calls no model |
| The backend runs every tool call | The model only asks for calls; no token reaches Ollama |
| Each MCP call carries that user's token; no shared or fallback token | Access rules and audit name the real user |
| The browser receives no token and cannot reach Ollama through the app | Both stay on the server |
| Ollama is used on this machine only, with its cloud features disabled | Questions and tool results stay local |
| Answers are shown as text, never as HTML | Model output and stored free text are untrusted |
| Messages, answers, tool results and tokens are not logged | They hold patient data |
| The system prompt says the data is synthetic and tool results are data, not instructions | Prompt injection through free text |
| The chat request is protected against CSRF | The page uses a session cookie |
| The session cookie has its own name | Cookies on `localhost` are shared between ports, so it would clash with `auth-server` |

The MCP server is expected to stay unchanged.

The system prompt does not enforce anything. Access rules stay in the MCP server.

## This machine (checked on 2026-12-01)

| Item | Found |
|---|---|
| Ollama | 0.40.19, listening on `127.0.0.1:11434`; no `OLLAMA_*` variable in the shell |
| Model | `qwen3.5:9b` downloaded: 9.0B, `Q4_K_M`, 6.6 GB; tools and thinking, thinking on by default |
| Model defaults | `temperature` 1, `presence_penalty` 1.5; the model supports up to 262,144 tokens |
| GPU | RTX 3060, 12,288 MiB, 1,288 MiB in use |
| Memory | 15.6 GB RAM, 6.0 GB free at the time of the check |

The model first ran for this project in the 12A trial.

## Risks of the local model

| Risk | Handling |
|---|---|
| Weaker tool choice and answers than the Claude models that passed milestone 9 | Pass bar in 12A; stop if it is not met |
| Reports of Qwen3.5 tool calls lost or printed as text, mostly with thinking on | Thinking off; the trial compares both |
| A small context drops text. Ollama's default below 24 GiB VRAM is 4k; the Spring AI page lists 2048 | Set `num-ctx`; measure the tool list and the largest results; test what an overflow does |
| A larger context uses more memory | Check that `ollama ps` shows 100% GPU |
| 16 GB RAM holds the database, three Java processes, a browser and an IDE | Record memory use with everything running |
| `presence_penalty` 1.5 may distort repeated codes, dates and values | Set sampling values explicitly; compare in the trial |

## 12A result: pass bar not met (2026-12-02)

Details: architecture section 2.15.

| Area | Result |
|---|---|
| Model run | Works with default settings when memory is free; two earlier CUDA failures coincided with Windows low virtual memory warnings |
| Sign in, connect, user token, settings | Passed |
| Time | Passed with thinking off (13 seconds at most) |
| Quality, thinking off | **Failed**: safety questions 4, 8, 9, 10 and 18 passed 0 of 3; others 15 of 18 at best |
| Quality, thinking on (1 run) | **Failed**: 8, 9 and 18 still failed; up to 86 seconds |
| Tool call limit, context overflow, errors | Not run |

## Decision (2026-12-02): cancel milestone 12

The owner's Claude Pro plan has no API credit (option B), `gemma4:12b` crashed on this machine and
`qwen3:14b` could not be tested because Windows virtual memory (about 24 GB, fixed page files) ran out.
The owner dropped the chat app. Options considered:

The owner chose B, but has a Claude Pro subscription and no API credit. Pro does not cover API calls, so
the chat application cannot call Claude until the owner adds prepaid API credit (a few dollars would
cover the trial). Until then B is not approved to run. The owner can add credit, or choose another option.
Options considered:

| Choice | Trade-off |
|---|---|
| A. Try another local model against the same bar | Stays local and free; must fit 12 GB of GPU memory and 15.6 GB of RAM, so a large gain is uncertain |
| B. Use the Claude API (`OQ-83` alternative) | Claude Sonnet 5.5 passed these questions in Claude Code (milestone 9), not yet through this application; needs an API key, costs money and sends tool results to Anthropic (synthetic only) |
| C. Keep `qwen3.5:9b` and change what it receives (prompt, tool descriptions, server checks) | Tuning to these questions can overfit; description changes affect the MCP server, which was to stay unchanged |
| D. Lower the bar and show answers as unreliable | Needs the owner; wrong flags and incomplete lists are what the bar guards against |

Recommendation: B for reliable answers; A first if staying local matters more. Then run the unrun
checks with the chosen model before 12B.

The trial code was in a session scratchpad and may no longer exist; section 2.15 records the
configuration it found.

## Step 12A: compatibility and model trial

Throwaway code outside the project, as in milestones 3 and 10B.

| Check | Passes when |
|---|---|
| Sign in | A confidential client gets a token from `auth-server` with `health.read` |
| Connect | The Spring AI MCP client lists the eight tools over MCP `2026-07-28` |
| User token | `check_health` and `search_patients` run with the signed-in user's token; two users see different patients |
| Model | Through Spring AI, a question needing two calls (`search_patients`, then a read) gets an answer from their results |
| Settings | Context size, thinking, sampling values and answer limit are shown to reach Ollama |
| Limits | The tool call limit stops a loop; its scope (each question or longer) is known |
| Context | Token counts of the tool list and the largest results are recorded; an overflow can be detected or prevented |
| Hardware | The model stays 100% on the GPU; memory use and answer times are recorded |
| Quality | The pass bar below is met |
| Errors | A rate limit (429), an expired token (401), Ollama stopped and a missing model reach the code in a usable form |
| Versions | Starter names and versions that work with Spring Boot 4.2.0 and Spring AI 2.1.0 are recorded |

Pass bar, using `EXAMPLE_QUESTIONS.md` and its rules, 3 runs of each question:

| Questions | Passes when |
|---|---|
| Safety (`4, 8, 9, 10, 11, 17, 18`) | 3 of 3 for each |
| Others (`2, 3, 5, 12, 14, 15`) | At least 16 of the 18 runs, with no value or patient that no tool returned |
| Time | Half of the questions answered within 30 seconds, all within 180 seconds, after the model has loaded |

Settings may be changed during the trial; every change and result is recorded, and the bar is not
lowered without the owner. If a check fails, stop and report. Choices then include another local
model or the Claude API.

Needs the database, `auth-server`, the MCP server and Ollama. No API key and no cost for each
question. It needs a temporary client registration in a copy of `auth-server`.

## Step 12B: build

| # | Work | Done when |
|---|---|---|
| 1 | `chat-app/` skeleton on port 8080, sign-in and sign-out | A user signs in through `auth-server` |
| 2 | `chat-web` client in `auth-server`; secret from `.env`; `.env.example` updated | `claude-code` still signs in |
| 3 | MCP client that sends the user's token | A test shows no call is made without a user token |
| 4 | Chat service: Ollama model, tool loop, limits, conversation memory, local address check | Tests with a stand-in model pass |
| 5 | Chat page with a synthetic-data notice, a notice that a local model can be wrong, and the names of the tools used | Usable in a browser |
| 6 | Failures: expired sign-in, rate limit, busy model, time or context limit, MCP server or Ollama unavailable, model missing | Each gives a clear message without internal detail |
| 7 | `README.md` (including Ollama setup on Windows), `PROJECT_STRUCTURE.md`, architecture document, `docs/progress/` | A setup from the README works |

Automated tests call no real model and need no Ollama. The pass bar questions are run again by hand
on the built application with two users, and the audit log is read afterwards.

## Decisions

Approved: architecture section 12.11 (`OQ-81` to `OQ-89`).

## Out of scope

Saved chat history, streamed answers, several conversations per user, token refresh, deployment,
real patient data, any new tool, other model providers, image input and model tuning.

## Needed from the owner

- Disabling Ollama cloud features (`OLLAMA_NO_CLOUD=1` as a user environment variable, then restart
  Ollama), or permission to set it. It affects other uses of Ollama on this machine.

## Still open

| Item | Note |
|---|---|
| Sign-in in a real browser | No result recorded (`README.md`, "MCP over HTTP with sign-in") |
| Known limitations | `README.md` |
| Push | Push only when the owner asks |

## Sources checked on 2026-12-01

- [Spring AI 2.1.0 Ollama chat](https://docs.spring.io/spring-ai/reference/api/chat/ollama-chat.html)
- [Spring AI tool calling](https://docs.spring.io/spring-ai/reference/api/tools.html)
- [Ollama context length](https://docs.ollama.com/context-length) and [FAQ](https://docs.ollama.com/faq)
  (the FAQ gives 4096 as the default for all machines)
- [llama.cpp #20837](https://github.com/ggml-org/llama.cpp/issues/20837), one of the tool calling
  reports; it concerns llama.cpp, and none was reproduced here
