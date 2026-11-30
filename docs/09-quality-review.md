# Quality Audit, Test, and Review Procedure

Status: project procedure, introduced 2026-11-26. Apply before implementation, test authoring, or code review; use `.github/pull_request_template.md` for proposed changes.

## Purpose and limits

This procedure makes correctness, failure handling, reliability, idempotency, privacy, and maintainability explicit in day-to-day work. It adapts public Android testing guidance, Google engineering review guidance, GitHub review/workflow guidance, and the published ISO/IEC 25010:2023 product-quality model to this offline-first Android app.

This is an internal engineering procedure, not a claim of ISO certification, formal verification, exhaustive test coverage, or compliance with a paid standard. The ISO public listing describes the model's use for requirements, testing objectives, acceptance criteria, and quality evaluation; use the licensed standard itself for any formal conformity claim.

## Routine A — Before implementation or review

1. Read [AGENTS.md](../AGENTS.md), this procedure, the relevant portions of [04-standards.md](./04-standards.md) and [05-testing.md](./05-testing.md), plus the current feature/architecture docs.
2. Inspect `git status` and the existing implementation/tests. Preserve unrelated work and read dirty files before editing.
3. State the user-visible contract and concrete acceptance criteria. Identify affected modules, persistence/provider/native boundaries, compatibility constraints, and failure consequences.
4. Map each criterion to its lowest-cost useful verification layer: local JVM, Room/instrumented integration, Compose/device, release-candidate, or manual physical-device evidence. Do not replace framework/provider behavior with a fake when the framework behavior itself is the requirement.
5. Add the expected failure cases and invariants to the implementation/review checklist below. If a risk is not testable yet, record it as an explicit gap with an owner/next action; do not imply it is covered.

For code review, also inspect all changed production and test lines in context. Reviewers should focus on design, functionality, concurrency, test quality, and code health; distinguish blocking defects from optional style feedback. For high-risk persistence, filesystem, native, privacy, or concurrency changes, request an independent review by someone qualified in that area where available.

## Routine B — Test-design and test-code audit

Choose a test that would fail for the bug being prevented, not a test that merely repeats implementation details. Prefer small, deterministic tests and fakes; use device/large-flow tests for behavior that requires Android, Room, ContentResolver, PdfRenderer, or real lifecycle semantics.

| Quality concern | Required test question and project-specific evidence |
|---|---|
| Correctness | Does each acceptance criterion have an observable assertion on returned values, persisted state, or user-visible behavior? Are boundaries, invalid input, stale state, and identity-vs-content semantics covered? |
| Failure safety | For an injected I/O, provider, SQLite, parse, render, permission, or cancellation failure, is the error surfaced and is the resulting state safe? Assert preserved source bytes, no partial database rows, no duplicate tabs/locations, and cleanup—not only that an exception occurred. |
| Reliability | Can cleanup, resource ownership, retry, cancellation, process recreation, and concurrent calls leave handles/resources bounded and state recoverable? Use barriers/fault injection rather than sleeps or race-prone timing assumptions. |
| Idempotency | Repeat the same observation or retry after an interruption. Assert stable document UUID/content version, exactly the intended location rows, deterministic results, and no repeated side effect. Specify which operation is idempotent and its idempotency key; do not assume every action should be idempotent. |
| Non-destructive file integrity | Inject failure before and after staging, during commit, on checksum mismatch, on source cleanup, and on destination conflict. The source must not be deleted before independently verifying destination bytes. Same filename or hash must not merge user-owned instances. |
| Migration/data correctness | Test every supported old schema with synthetic rows, preserve identity/data, verify the destination schema, and test repository invariants after migration. Never use destructive-migration fallback to make a test pass. |
| UI/accessibility correctness | Exercise critical controls and failure states using Compose/device tests; assert semantics, not just screenshots. Include revoked URI access, empty/error distinction, saved state, TalkBack labels, and touch-target/accessibility gates as applicable. |
| Test reliability | Is the fixture synthetic and hermetic? Are inputs, clock, dispatcher, random seed, device/API, and cleanup explicit? Does the test avoid network, real user files, secrets, arbitrary sleeps, broad catches, swallowed assertions, order dependence, and production-code changes made only to satisfy the test? |
| Test oracle | Would the assertion fail if the required behavior were removed or reversed? Does it check the externally meaningful invariant rather than a private helper call? Are false positives prevented by proving that the operation was actually attempted? |

Use the smallest useful test double. Android's guidance prefers lightweight fakes where suitable, and recommends running on device when framework behavior is the subject. Mocks are appropriate when an interaction contract itself matters, but avoid overspecifying incidental call order.

If a test is flaky, do not treat a retry as a pass. Reproduce and isolate it, remove timing/order dependence, and record a temporary quarantine only with an issue, owner, expiry, and still-running non-flaky substitute where possible. Do not silently skip, weaken, or broadly disable a regression test.

## Routine C — Development and code-review checklist

Review production code and tests separately:

- **Contract/design:** Does the change belong in the stated layer and fit existing APIs? Is scope minimal and does it preserve architecture boundaries?
- **State/correctness:** Are identity, ordering, transactions, error states, and persisted/restored values correct? Can partial failure leave an inconsistent DB/filesystem pair?
- **Failure/reliability:** Are expected errors handled at the correct boundary, cancellation propagated, resources deterministically closed, and recovery/retry decisions explicit? No broad catch, silent fallback, or success-shaped failure.
- **Concurrency:** Check races, duplicate delivery, cancellation windows, lock scope, bounded queues/memory, and destination/source mutations. Tests should assert the winner and loser outcomes.
- **Privacy/security:** Treat URI/PDF/name/text as untrusted; use least privilege; avoid paths, content, identifiers, or secrets in logs; no network or telemetry transmission beyond the product contract.
- **Compatibility/UX:** Check min/target API behavior, accessibility semantics, screen/process recreation, error messaging, and localization patterns.
- **Test diff:** Confirm tests are in the same change as behavior changes, non-vacuous, deterministic, isolated, readable, and assert cleanup/safety. Avoid tests of framework/library behavior or constants alone.
- **Documentation:** Update acceptance evidence, migration docs/schemas, operations, and this repository's status/QA records where applicable.
- **Complexity/style:** Follow local Kotlin/Compose patterns and pinned static checks. Avoid unrelated formatting churn and speculative abstractions.

Blocking findings include likely data loss/corruption, incorrect identity, unsafe permission handling, broken migrations, swallowed cancellation, resource leaks, unbounded work, missing tests for a critical changed invariant, or a pipeline failure. Report non-blocking polish as optional; do not delay a healthy change over personal style preference.

## Routine D — Test, development, and production gates

| Stage | Required gate | Current project command/evidence |
|---|---|---|
| Developer feedback | Run affected focused JVM tests while iterating; then the all-module build, JVM tests, and lint before handoff. | Windows: `.\scripts\check.ps1 --console=plain`; CI: `bash ./scripts/check.sh`. |
| Android integration | Run relevant instrumentation for database/provider/PDF/Compose/lifecycle behavior on an online device. Include failures, migrations, permissions, and state restoration when changed. | Windows: `.\scripts\test-device.ps1 --console=plain`; CI runs app, database, PDF, and workspace instrumentation on API 35. |
| Change review / merge | Acceptance criteria and regression tests reviewed; required CI checks green; report unrun gates explicitly. Repository owners must configure required reviews/status checks in branch protection; workflow YAML alone does not enforce that. | `.github/workflows/android-ci.yml`; hosted branch-protection state is currently unverified. |
| Release candidate | Test the actual optimized/minified release variant and upgrade path; verify install/launch, Room migration, offline behavior, permission loss, process recreation, supported API/device matrix, accessibility, privacy/log review, and non-destructive recovery. Measure release-like performance on named physical hardware; do not substitute emulator/debug timing. | This release-candidate suite is not currently automated. Record the missing gate in [QA.md](./QA.md) until implemented and run it before release. |
| Production operation | Preserve the offline/no-telemetry contract. Use only approved local diagnostics and explicit user export; do not introduce a network backend, account, analytics, or remote crash transmission. Release readiness includes actionable local error states and a safe update/migration path. | [07-operations.md](./07-operations.md), [QA.md](./QA.md), and release notes/evidence. |

### Change-level evidence record

For each reviewed implementation, capture in the PR description or task log:

1. Requirement/acceptance criteria and affected modules.
2. Failure, idempotency, data-integrity, privacy, and compatibility risks considered.
3. Tests added/changed and why that test layer is appropriate.
4. Exact commands, API/device/build variant, result counts, and any unrun checks.
5. Known gaps, owner/next action, and whether release/performance claims are intentionally withheld.

## Current project coverage and known gaps

The existing pipeline already runs JVM suites, lint, and connected app/database/PDF/workspace tests. Existing regression coverage includes staged-move corruption/commit failures, source/destination preservation, no-overwrite conflicts, simulated cross-volume fallback, concurrent destination claims, Room metadata reconciliation/idempotency, schema migrations, PDF cancellation/cleanup, reader/tab restoration, and external-provider grant behavior.

## Real-codebase examples applied to this project

These are design/test-pattern studies, not copied implementation. Source code is linked for traceability; follow each project's license before reusing any code.

### AndroidX Room: transaction failure contract

AndroidX Room 3's [`Transactor.withTransaction`](https://github.com/androidx/androidx/blob/androidx-main/room3/room3-runtime/src/commonMain/kotlin/androidx/room3/Transactor.kt) explicitly documents that an exception or explicit rollback prevents commit; nested transactions use savepoint semantics. This is a contract-level example only: this app uses Room 2.7.1 and does not depend on Room 3.

**Gap found and filled:** `DocumentMetadataRepository.recordFolder()` writes document metadata and locations inside one transaction, but previous tests only proved successful/idempotent reconciliation and did not force a failure after document rows had been written. `DocumentMetadataRepositoryTest.failedLocationWriteRollsBackDocumentReconciliation` installs a temporary SQLite trigger that aborts the location insert, asserts the exception surfaces, verifies both tables have no partial rows, removes the injected fault, retries successfully, and replays the observation to prove idempotency. It runs in the existing connected database test task. This checks our actual transaction boundary, not Room's general behavior.

### Nextcloud Android: ordered file-operation side effects

In [`MoveFileOperation`](https://github.com/nextcloud/android/blob/master/app/src/main/java/com/owncloud/android/operations/MoveFileOperation.java), the app rejects moving a folder into its descendant and checks that the source exists before attempting the remote move; it updates local storage only after the remote operation reports success. Its [`RemoveFileOperationIT`](https://github.com/nextcloud/android/blob/master/app/src/androidTest/java/com/owncloud/android/operations/RemoveFileOperationIT.java) exercises deletion against an integration server and checks resulting state.

**What transfers:** validate preconditions before side effects, order local state changes after the authoritative operation, and verify effects at the integration boundary. **What does not transfer:** these are server-backed operations, not a local SAF two-phase move. The integration test is primarily a success-path example and does not establish our required checksum-verified destination commit/source-retention guarantee. Our local staging manager therefore keeps its own injected-failure, checksum, conflict, and concurrent-writer tests; do not weaken that contract to imitate a cloud API.

This procedure does not claim complete reliability coverage. The durable job journal/recovery executor is not implemented, so crash recovery at every journal phase is not testable yet. Synthetic-provider process-death restoration now has a repeatable host-driven API 37 test; release-variant instrumentation, broad provider compatibility, fuzzing, real PDF link-target restoration, and physical-device performance evidence remain open in [QA.md](./QA.md). Keep those gaps visible; do not add placeholders or claim production readiness in their absence.

## Public references

- [ISO/IEC 25010:2023 — Product quality model (official ISO listing)](https://www.iso.org/standard/78176.html). The full standard is paywalled; this procedure does not reproduce it or claim conformity.
- [Android testing fundamentals](https://developer.android.com/training/testing/fundamentals) — test scope, testability, and local versus instrumented tests.
- [Android: What to test](https://developer.android.com/training/testing/fundamentals/what-to-test) — edge cases, useful unit/UI tests, and avoiding tests of framework behavior.
- [Android testing strategies](https://developer.android.com/training/testing/fundamentals/strategies) — test pyramid, feedback cost, test layers, and infrastructure triggers.
- [Android test doubles](https://developer.android.com/training/testing/fundamentals/test-doubles) — isolation, fakes, and hermetic tests.
- [Android instrumented tests](https://developer.android.com/training/testing/instrumented-tests) and [command-line test execution](https://developer.android.com/studio/test/command-line) — device fidelity and repeatable local/CI execution.
- [Google Engineering Practices: code review standard](https://google.github.io/eng-practices/review/reviewer/standard.html) and [what reviewers should look for](https://google.github.io/eng-practices/review/reviewer/looking-for.html) — code health, functionality, concurrency, useful tests, context, and review of every assigned line.
- [Google Engineering Practices: author guide](https://google.github.io/eng-practices/review/developer/) — small changes and effective review collaboration.
- [GitHub pull request reviews](https://docs.github.com/en/pull-requests/reference/pull-request-reviews) — review decisions and repository-configured required approvals.
- [GitHub Actions secure use](https://docs.github.com/en/actions/reference/security/secure-use) — least-privilege workflow permissions and workflow auditing.
