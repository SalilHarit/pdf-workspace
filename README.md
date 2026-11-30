# PDF Workspace

PDF Workspace is an offline-first Android app for browsing and reading PDFs. Open files from Android's share sheet or folders you authorize, keep several PDFs open, and resume each document at its saved page and zoom.

## What works today

- Browse authorized folders with breadcrumbs, filtering, and sorting.
- Open PDFs from Explore or through Android's open and share actions.
- Switch between tabs with separate reading positions. The workspace can recover after Android kills the app in the background.
- Use pinch zoom, horizontal panning, and sharper visible tiles at high zoom. Follow supported internal PDF links and return to the source page.

The project is in active development. See the [implementation status](docs/STATUS.md) and [roadmap](docs/06-roadmap.md) for verified behavior, known gaps, and planned features.

## Build and test

Use JDK 21, Android SDK Platform 35, and ADB. The app supports Android 8.0 and later. Embedded internal PDF links use an Android 15 or later API.

On macOS or Linux, run `bash ./scripts/check.sh`. On Windows, run `./scripts/check.ps1` in PowerShell. These commands assemble the debug APK and run JVM tests and Android lint. With an emulator or device connected, run `./gradlew :app:installDebug` on macOS or Linux, or `.\gradlew.bat :app:installDebug` in PowerShell. See [setup](docs/00-bootstrap.md) and [testing](docs/05-testing.md).

## How AI is used

PDF Workspace was built with AI-assisted development, including OpenAI Codex. AI helped draft code, tests, and documentation, investigate failures, and run local verification. The Android app runs locally and makes no AI model calls. See the [AI use disclosure](docs/AI-USE.md) for examples and contribution expectations.

## Core Documentation & Charters

1. [GEMINI.md](GEMINI.md) — Operational charter, AI guidance, invariants, and best-practice mandates.
2. [AGENTS.md](AGENTS.md) — Binding repository instructions and invariants.
3. [docs/00-bootstrap.md](docs/00-bootstrap.md) — Environment and Phase 0 runbook.
4. [docs/01-product.md](docs/01-product.md) — Product requirements and pain-point register.
5. [docs/02-ux.md](docs/02-ux.md) — Navigation, state, and end-to-end workflows.
6. [docs/03-architecture.md](docs/03-architecture.md) — System boundaries, data models, and recovery protocols.
7. [docs/04-standards.md](docs/04-standards.md) — Code, review, and engineering standards.
8. [docs/05-testing.md](docs/05-testing.md) — Acceptance gates, fixtures, and measurement scenarios.
9. [docs/06-roadmap.md](docs/06-roadmap.md) — Sequenced implementation backlog (Phases 0–8).
10. [docs/07-operations.md](docs/07-operations.md) — CI, diagnostics, security, and release.
11. [docs/08-decisions.md](docs/08-decisions.md) — Architecture Decision Records (ADRs).
12. [docs/STATUS.md](docs/STATUS.md) — Implementation status and empirical verification log.
13. [docs/TASKS.md](docs/TASKS.md) — Active task board and milestone work queue.
14. [docs/QA.md](docs/QA.md) — Verification coverage, QA risks, and release gates.
15. [docs/WORKFLOW-GOAL-ALIGNMENT.md](docs/WORKFLOW-GOAL-ALIGNMENT.md) — Workflow/action and workflow/goal scores by roadmap milestone.
16. [docs/SPRINT-ROADMAP.md](docs/SPRINT-ROADMAP.md) — Remaining roadmap split into sprint-sized goals, acceptance gates, and a current sprint tracker.
17. [docs/09-quality-review.md](docs/09-quality-review.md) — Mandatory quality audit and review routine, with industry guidance, real-codebase examples, project gaps, and test gates.

## Audits & Roadmaps

- [01-performance-targets.md](docs/benchmarks/01-performance-targets.md) — Quantitative SLOs (p50/p95/p99), 60/90/120 Hz frame budgets, PSS memory limits, and SAF I/O benchmarks.
- [01-naive-implementations-and-grounding.md](docs/audit/01-naive-implementations-and-grounding.md) — In-depth technical audit addressing SAF cursor performance, 16 KB ELF alignment, OOM prevention, and multi-tab durability.
- [timeline-and-issue-tracker.md](docs/roadmap/timeline-and-issue-tracker.md) — Milestones, phased timeline, issue tracker (`ISSUE-001` to `ISSUE-021`), effort estimates, and component ownership.

## Visual Specifications & Mermaid Diagrams

- [01-architecture-diagrams.md](docs/diagrams/01-architecture-diagrams.md) — Module hierarchy, clean architecture UDF, Room ERD, two-phase staging protocol, and viewport rendering cache.
- [02-workflow-diagrams.md](docs/diagrams/02-workflow-diagrams.md) — External intent routing, 10-file review flow, bulk cross-folder move, draft save pipeline, and job crash recovery.
- [03-navigation-diagrams.md](docs/diagrams/03-navigation-diagrams.md) — Primary 4-destination navigation graph, folder breadcrumbs, immersive reading transitions, and multi-tab lifecycle.
- [04-actions-and-controls.md](docs/diagrams/04-actions-and-controls.md) — Interactive control hierarchy, contextual action sheets, gestures vs. accessible equivalents, and 48dp touch target specifications.

- [05-explorer-ui-wireframe.md](docs/diagrams/05-explorer-ui-wireframe.md) — Current Explore layout, controls, empty and error states.

## Local Automation & Verification

- `.\scripts\doctor.ps1` — Validates environment prerequisites (Git, JDK 21, ADB, Android SDK, Gradle wrapper).
- `.\scripts\check.ps1` — Builds the app, runs JVM tests for every module, and runs Android lint for every module.
- `.\scripts\test-device.ps1` — Runs connected app, database, PDF renderer, and workspace instrumentation suites.
- `.\scripts\test-provider-process-death.ps1` — Runs the synthetic external-provider process-death/Recents restoration check on a connected Windows Android device or emulator.
- `python scripts/test-workspace-process-death.py` — Verifies 50-tab process-death recovery on a dedicated Android test device with the debug APK installed.
- `.github/pull_request_template.md` — Change-level audit and verification evidence checklist.

## License

PDF Workspace is publicly viewable. Salil Harit reserves all rights in the project-owned materials under the [copyright notice](LICENSE). The Gradle Wrapper retains its [upstream Apache-2.0 license](licenses/Apache-2.0.txt) and copyright notices.
