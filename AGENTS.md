# AGENTS.md — repository contract
## Mission
Build an Android-native PDF workspace that minimizes computational latency, user interactions, cognitive load and repeated work while preserving document integrity. No ads, paywalls, mandatory network, account or telemetry transmission.

## Required workflow
- Before editing, read README and relevant docs; inspect existing code and git status. Preserve user changes. Do not overwrite an existing implementation with scaffolding.
- Before any implementation, test-authoring, or review task, read and follow [docs/09-quality-review.md](docs/09-quality-review.md). Treat its acceptance, test-quality, code-review, and release gates as a routine procedure, not an optional checklist.
- Work one roadmap slice at a time. Define acceptance criteria and affected modules before changes. Prefer vertical slices with tests over speculative abstractions.
- Establish toolchain and dependency compatibility using official documentation; pin verified versions in the version catalog and wrapper. Record decisions in docs/08-decisions.md. No dynamic versions, unverified libraries or silent licensing assumptions.
- Run scripts/check.sh (or scripts/check.ps1 on Windows) after changes. Run relevant device tests for Android behavior. Report commands, results and anything not run. Never claim a test passed without evidence.
- Update docs, schema migration tests and acceptance coverage when contracts change. Keep a short implementation log in docs/STATUS.md with completed work, evidence and next action.
- Do not commit credentials, local.properties, signing keys, user PDFs, extracted text, real document names or private metrics. Use synthetic fixtures.
- Do not push, deploy, delete user files, change signing credentials or enable broad storage access without explicit approval.

## Architectural invariants
- Kotlin + Compose + Room; Android native APIs behind narrow interfaces; no server. Android-only initially.
- UI -> ViewModel -> use case/repository -> infrastructure. No Android storage or PDF engine calls inside Composables. No blocking work on main thread.
- A document UUID is stable across app-managed moves; paths and content URIs are mutable locations. Identical bytes do not imply identical user-owned instances.
- A workspace is durable logical state, not an Activity or a set of open native handles. Open external documents in new tabs or focus the same existing instance. Keep inactive tabs resource-bounded.
- Persist intent, inputs, decisions and progress before irreversible operations. Filesystem and DB are not a single transaction. Recover using a journal; no source deletion before verified destination commit.
- Every long operation is cancellable where possible, checkpointed where feasible and independently observable. Android background execution is best effort; force-stop is not bypassed.
- Interactive rendering has priority over indexing/OCR. Bound concurrency, queues and memory. Never initialize every document on startup.
- Same filename never proves duplication; similarity never authorizes deletion. Default conflict policy preserves both files.
- Persist navigation state, selections, search, review and drafts; do not require repeating completed work. Protect private mode and allow local history deletion.

## Definition of done
Correct behavior + tests + static checks + failure handling + accessibility + documented tradeoffs. For performance-sensitive changes include before/after release-mode device measurements or explicitly identify missing device evidence. No placeholders presented as working functionality. See docs/04-standards.md and docs/05-testing.md.
