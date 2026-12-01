# AI Task Tracking

Handoff notes so a new AI session can continue this project.

## Start a new session with this prompt

> Read `.ai-task/README.md`, `.ai-task/progress.md` and `.ai-task/next-plan.md`, then continue with the next plan. Wait for my approval before changing files for new work.

## Read in this order

| File | Contents |
|---|---|
| `README.md` | How to work on this project (this file) |
| `progress.md` | What is done, current state, decisions and findings |
| `next-plan.md` | The next work and its approval status |
| `../PROPOSED_ARCHITECTURE.md` | **Source of truth** for design and approval status |
| `../PROJECT_STRUCTURE.md` | Purpose of each package and file; update it when files change |
| `../.ai-prompts/project_defination.txt` | The original Step 2 prompt |

If these notes disagree with the architecture document or the code, trust the document and the code, then fix the notes.

## Project in one line

A learning project: a read-only MCP server that retrieves **synthetic** healthcare data (Java 21, Spring Boot 4.2, PostgreSQL 18).

## How the owner wants to work

- The owner is a Java/Spring Boot backend developer learning AI engineering, MCP and healthcare architecture.
- Act as a technical mentor: explain reasoning and trade-offs, challenge weak decisions, avoid unnecessary complexity.
- Show a plan and wait for approval before creating or changing project files for a new milestone.
- Never mark anything **Approved** without the owner's confirmation. Record unclear decisions as **Pending**.
- Commit or push only when asked.
- Keep concerns separated: packages with meaningful names, and a stated purpose for every file.
- Synthetic data only.

## Keep these notes current

At the end of each milestone, or before switching sessions, update `progress.md` and replace `next-plan.md`.

Update the visual tracker in `docs/progress/` (HTML and CSS only) when a milestone is planned, built or accepted:
the status and date on all three pages, the milestone's section in `milestones.html`, and `architecture.html`
when communication between parts changes. New plans fill in their milestone section.
