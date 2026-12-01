# Next Plan: Review 10A, then Milestone 10B

## Now: finish milestone 10A

| Step | State |
|---|---|
| Build and tests | Done: 543 tests passed (architecture section 2.11) |
| Recreate this project's database volume, migrate, load | Done, with the owner's approval |
| Claude Code over STDIO: one known and one unknown patient, then read the audit log | Done: as expected |
| Owner review and acceptance | Waiting; commit only when asked |

## Then: milestone 10B, HTTP, sign-in and rate limiting

**Status: outline. Confirm with the owner before starting.**

1. Throwaway trial outside the project: Claude Code signs in through Spring Authorization Server and calls a Streamable HTTP server over MCP 2026-07-28. Stop and report if it fails.
2. `auth-server/`: separate Maven project on `localhost:9000`; one public client with PKCE and redirect `http://localhost:8765/callback`; three demo users with passwords from `.env`; token audience set to the MCP address.
3. `http` profile: `localhost:8090/mcp`; Spring Security resource server checking issuer, audience, expiry and one read scope; protected resource metadata; library `Origin` check kept.
4. `mcp/http` package: security setup, caller from the token (never the local developer), per-caller rate limit.
5. Web server off in other profiles; `http` refused with `stdio`, `migrate` or `load`.
6. `mcp/claude-code-http.json` with client ID and callback port, no secret.
7. Tests with locally signed tokens: 401, 403, wrong audience, bad `Origin`, 429, matrix over HTTP. Manual sign-in by the owner.

| To settle first | Suggestion |
|---|---|
| Token lifetime and signing keys | Short-lived tokens; keys generated at start |
| Rate limit | 60 per minute for each caller, in memory |
| `OQ-53` | Stays accepted while local |

Risks from documentation, not yet tried: no built-in RFC 8707 `resource` support found in Spring Authorization Server; no RFC 9207 `iss` support found; public clients may get no refresh token; local HTTP deviates from the HTTPS requirement. `spring-ai-community/mcp-security` lists no Spring AI 2.1 support, so use Spring Security directly.

## Still open from earlier milestones

| Item | Note |
|---|---|
| `OQ-60` | Pending; see architecture section 12.10 |
| Push | Nothing since milestone 8 is pushed; only when the owner asks |
