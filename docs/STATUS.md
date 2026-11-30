# Implementation status
2026-11-27 · The reader now sharpens visible regions with cached tiles at 300% zoom and above. The full-page preview remains visible while detail loads.

## Progress summary

| Area | Progress | Current evidence |
|---|---:|---|
| **Overall roadmap** | █████████░░░░░░░░░░░ 45% | S1 lifecycle acceptance is complete. Physical performance and later roadmap phases remain. |
| Toolchain and baseline | ████████████████████ 100% | Gradle 8.13, JDK 21, Android SDK, modules, connected test lane, lint, and local 373-task verification gate pass |
| SAF Explorer | ███████████████████░ 95% | Browsing, roots, breadcrumbs, restore, filtering, sorting, recovery, and process-kill restore are verified |
| PDF Reader | ███████████████░░░░░ 75% | Page and zoom restore through Activity recreation and managed-PDF process death; synthetic-provider reading restores page 2/150% after process death on API 37. Physical benchmarks and broader provider coverage remain. |
| Multi-tab workspace | █████████████████░░░ 85% | The app switched through 50 PDFs, preserved the active renderer during an inactive close, and restored 48 surviving tabs in order with two independent reading positions in a new process. Physical memory measurements remain. |
| Review and selection | ░░░░░░░░░░░░░░░░░░░░ 0% | Planned for Phase 3 |
| Journaled organization | ███░░░░░░░░░░░░░░░░░ 15% | Non-overwriting local staging and integrity fault tests pass; durable journal, provider jobs, and organizer UI remain incomplete |
| Annotations and saving | ░░░░░░░░░░░░░░░░░░░░ 0% | Planned for Phase 5 |
| Similarity and collections | ░░░░░░░░░░░░░░░░░░░░ 0% | Planned for Phase 6 |
| Release hardening | ████████░░░░░░░░░░░░ 38% | Local build, unit tests, lint, and 48 connected tests on API 37 passed. Hosted API 35 CI, branch protection, and physical benchmarks remain. |

### Roadmap phases

| Phase | Progress |
|---|---:|
| Phase 0 — Bootstrap | ████████████████████ 100% |
| Phase 1 — SAF Explorer | ███████████████████░ 95% |
| Phase 2 — Reader and workspace | ███████████████░░░░░ 75% |
| Phase 3 — Recents and review | ░░░░░░░░░░░░░░░░░░░░ 0% |
| Phase 4 — Durable organization | ███░░░░░░░░░░░░░░░░░ 15% |
| Phase 5 — Annotations and save | ░░░░░░░░░░░░░░░░░░░░ 0% |
| Phase 6 — Similarity | ░░░░░░░░░░░░░░░░░░░░ 0% |
| Phase 7 — Release hardening | ████████░░░░░░░░░░░░ 38% |
| Phase 8 — Optional advanced features | ░░░░░░░░░░░░░░░░░░░░ 0% |

> Progress bars summarize implemented slices and verified evidence; they are planning indicators, not target-achievement claims. Component bars change only when implementation or evidence materially changes.

**Current sprint:** S2 — Viewport, cache, and Explorer performance. Sprint scope, acceptance criteria, and follow-up sequence are in [SPRINT-ROADMAP.md](SPRINT-ROADMAP.md).

### Current Phase 2 component bars

| Component | Progress | Evidence / remaining gap |
|---|---:|---|
| Framework PDF opening and rendering | ██████████████████░░ 90% | Both raster sizes pass on the emulator. A queued document rendered its own pages after each of 12 session cancellations. Native-handle counts, broader providers, and physical-device benchmarks remain open. |
| Zoom and reading position | ███████████████████▌ 98% | API 37 tests verify 2,400-pixel refinement at 150% zoom, visible tiles at 300% zoom, panning, pinch zoom, and reading position restoration. Physical latency remains unmeasured. |
| External PDF intents | ███████████████████▌ 98% | Resolver and synthetic-provider tests cover VIEW, SEND, and SEND_MULTIPLE, grant handling, Activity recreation, revocation/access-lost UI, failed-retention warning, duplicate collapse, and repeated process-death restoration. Broader real-provider compatibility remains. |
| Logical multi-tab state | ███████████████████▌ 98% | 50-tab app UI stress and coordinator round trips pass. The full-session host check preserves tab order, selection, closures, and independent page and zoom after confirmed process death. |
| Internal jump/return | █████████████████░░░ 85% | An embedded GoTo link opens its target. Return restores the source page and zoom after Activity recreation and confirmed process death. Exact anchors and broader link-format support remain. |
| Cache and physical performance | ██████████████░░░░░░ 70% | A shared 64 MiB budget covers page and tile caches. API 37 tests verify native crop placement, preview retention, tile reuse, and disposal of stale results. Physical frame timing, P95 latency, and PSS remain unmeasured. |

### Current Phase 4 integrity component bars

| Component | Progress | Evidence / remaining gap |
|---|---:|---|
| Staged move byte integrity | ███████████████░░░░░ 75% | Source/staged/destination hashes, source recheck, no-overwrite conflicts, ten concurrent same-destination races, concurrent source/destination change, simulated cross-volume fallback and cleanup-failure tests pass; real provider and crash recovery evidence remains |
| Reconciliation idempotency | ██████████████░░░░░░ 70% | Repeated and concurrent observations preserve UUIDs, content versions, page count, and unique locations; large provider and crash/reopen stress remain |
| End-to-end journaled organization | ███░░░░░░░░░░░░░░░░░ 15% | Local staging and a journal-phase/action enum exist; there is no persisted journal, recovery executor, SAF destination planning, durable job, recovery UI, or retry flow |

## Change log (chronological)

Append new records at the end of this list; do not rewrite or reorder prior entries. Dates use the project local date and entries are ordered oldest to newest.

- **2026-11-24** — Established the current verified baseline: Explore recovery and first-page PDF reading work; Phase 2 remains partial.
- **2026-11-25** — Added external PDF intent routing and URI-keyed tabs, tab switching and restoration, and independent per-tab reading positions. Verification evidence and remaining lifecycle limitations are recorded below.
- **2026-11-25** — Hardened saved-tab restoration against malformed and duplicate records; retained draft markers and added a close guard. Added temporary external-URI access notice policy. Focused JVM tests, all 8 connected workspace tests on `Medium_Phone`, and `scripts/check.ps1 --console=plain` passed (323 actionable tasks).
- **2026-11-25** — Connected the internal jump-origin stack to reader state and added the contextual “Return” control. Origins retain document identity, page, and zoom and persist through saved state. This slice is unit-compilable but still requires Compose/device verification of real target jumps and process restoration.
- **2026-11-25** — Rebased progress reporting onto component evidence: overall roadmap 40%, SAF Explorer 95%, PDF Reader 60%, multi-tab workspace 55%, Phase 2 60%, and Release hardening 25%. Bars now change only when implementation or verified evidence changes.
- **2026-11-25** — Hardened native PDF rendering cancellation: canceled viewport requests now propagate `CancellationException`, cancel pending native work, recycle created bitmaps, and keep the 64 MiB cache bounded. Added deterministic JVM tests proving cancellation propagation and preserving recoverable handling for closed-page state; both tests passed. The PDF emulator suite passed all 6 tests, and `scripts/check.ps1 --console=plain` passed (323 actionable tasks).
- **2026-11-25** — Expanded reliability/integrity/idempotency coverage. Staged moves now reject existing destinations without overwriting, use no-replace commit semantics with a verified same-destination-filesystem fallback, recheck source checksum before deletion, and report source cleanup failures. Added repeated-conflict preservation and destination SHA-256 checks; added repeated identical Room reconciliation assertions. Filesystem JVM tests and all 11 database connected tests passed.
- **2026-11-25** — Built a two-gate validation pipeline: local scripts now run app assembly, every module's JVM tests, and every module's Android lint; device scripts gate database, PDF, and workspace instrumentation on an online device. GitHub Actions now runs those gates separately, uploads reports/APK, and pins action SHAs. Local all-module check passed (373 actionable tasks); device script passed all 11 database, 6 PDF, and 8 workspace tests on `Medium_Phone`.
- **2026-11-25** — Documented local/CI/release gates in testing and operations docs; YAML parsed successfully and Bash scripts passed syntax validation. PowerShell verification passed locally; Bash entry points could not run in this Windows environment because its Bash is WSL and does not inherit the Windows JDK (the equivalent PowerShell pipeline passed). Hosted workflow execution and branch-protection enforcement remain unverified.
- **2026-11-25** — Extended staging reliability checks to assert failed/corrupt paths leave no staging artifacts and missing sources cannot create destinations. All 5 staging regression tests plus `SafDocumentTest` passed. Rebased progress: overall roadmap 41%, Phase 4 organization 15%; added explicit Phase 4 integrity/idempotency/organization component bars. Higher scores remain gated on crash injection, cross-volume provider evidence, and end-to-end jobs.
- **2026-11-25** — Added an injectable file-operation boundary for staging fault tests, unique staging temp files, and regression coverage for simulated cross-filesystem fallback, source cleanup failure, and a destination changed after commit. The latter is reported without deleting either copy. All 8 staging regression tests and 4 SAF document tests passed; `scripts/check.ps1` passed with 373 actionable tasks (45 executed). Staged-move integrity progress moved from 60% to 70%; overall roadmap (41%) and Phase 4 organization (15%) remain unchanged because no durable provider-backed job or recovery UI was added.
- **2026-11-25** — Added barrier-synchronized concurrent moves to a shared destination and source-mutation-during-commit tests. Ten same-destination races each produced one successful commit and one conflict while preserving the losing source; concurrent source/destination changes report mismatch without deleting either copy. All 10 staging regression cases and 4 SAF tests passed. Staged-move integrity moved from 70% to 75%; overall roadmap (41%) and Phase 4 organization (15%) remain unchanged pending provider-backed jobs and recovery.
- **2026-11-25** — Re-ran `scripts/check.ps1` after the concurrency slice: all-module verification passed (`BUILD SUCCESSFUL in 20s`, 373 actionable tasks; 10 executed, 363 up-to-date). Scoped `git diff --check` passed. No connected-device tests were needed for this JVM-only change.
- **2026-11-25** — Tightened the `COMMITTED` journal-phase action to require destination verification before source deletion, and corrected the QA/status description: the current job code maps phases to proposed actions only; it is not crash-recovery implementation. Added a unit assertion for the safer action. Recalibrated end-to-end journaled organization from 20% to 15%; overall roadmap (41%) and Phase 4 (15%) remain unchanged because no durable recovery flow exists.
- **2026-11-25** — Verification for the journal mapping correction passed: 4 `JobStateTransitionTest` cases, full `scripts/check.ps1` (`BUILD SUCCESSFUL in 27s`, 373 actionable tasks; 33 executed), and scoped `git diff --check`.
- **2026-11-25** — Reconfirmed the Windows toolchain with the Android SDK path resolved explicitly and reran the local full verification gate. `scripts/check.ps1 --console=plain` passed with `BUILD SUCCESSFUL in 14s` and 373 actionable tasks (8 executed, 365 up-to-date). No emulator or physical device was attached during the rerun, so connected-device evidence remains unchanged.
- **2026-11-25** — Hardened Compose reader restoration against the initial visible-page callback overwriting a restored page. Added a Compose instrumentation regression test and Compose test dependencies, while retaining the existing `SavedStateHandle` position store. `:feature:workspace:testDebugUnitTest` and `:feature:workspace:compileDebugAndroidTestKotlin` passed; the full `scripts/check.ps1 --console=plain` passed with `BUILD SUCCESSFUL in 37s` and 373 actionable tasks (33 executed, 340 up-to-date). The instrumentation test has not run until an Android device/emulator is available.
- **2026-11-25** — Hardened external-PDF intent resolution: blank URIs are rejected even when a PDF MIME type is supplied, and identical targets from ClipData and stream extras are deduplicated. Added focused resolver tests for both cases. The resolver test class passed and the full local gate passed with `BUILD SUCCESSFUL in 36s` and 373 actionable tasks (34 executed, 339 up-to-date). Real provider handoff, persistable-grant revocation, and device process restoration remain unverified.
- **2026-11-25** — Added an accessible Go-to-page control to the reader. Confirming a page records the current document, page, and zoom as an origin, then jumps within the same document; the existing contextual Return control restores that origin. Workspace JVM tests and instrumented-source compilation passed. Real PDF internal-link targets and process-death UI execution remain unverified.
- **2026-11-25** — Broke the remaining roadmap into 14 two-week planning sprints in [SPRINT-ROADMAP.md](SPRINT-ROADMAP.md), including dependencies, acceptance gates, deferred optional work, and a sprint log. Set S1 as the current focus: complete M2 lifecycle/provider/device verification. This planning update does not change implementation progress bars.
- **2026-11-25** — Added an explicit unsaved-draft close dialog with Keep editing and Discard draft choices; the close-prompt Compose test and saved-page initial-render regression now execute successfully. The first run exposed that the workspace test runtime was resolving Espresso 3.5.0 transitively despite the catalog pin, so the module now declares Espresso 3.7.0 directly. Added reader-position coverage across reconstruction of a `SavedStateHandle`; this is state-snapshot coverage, not an Activity/process-death test. `scripts/test-device.ps1 --console=plain` passed all 28 database/PDF/workspace tests on API 36 `M2_API36`, and `scripts/check.ps1 --console=plain` passed all 373 actionable tasks (10 executed). Raised multi-tab progress from 55% to 58% and its state component from 70% to 73% for the user-confirmed close flow; Activity/process-death restoration, external provider handoff, and physical performance remain open.

- **2026-11-26** — Fixed an Activity recreation bug where replaying the original PDF share selected the wrong tab or reopened a closed tab. The regression now verifies two synthetic PDFs launched through `ACTION_SEND_MULTIPLE`, a selected tab on page 4 at 150%, and closure of the other tab across a second recreation. `scripts/check.ps1 --console=plain` passed (373 tasks), and the expanded device gate passed 29 tests on `Medium_Phone` (API 37).
- **2026-11-26** — Opened two synthetic PDFs from a real SAF folder on `Medium_Phone`. After backgrounding the app, killing its process with `adb shell am kill`, and returning via Recents, both tabs returned and the selected PDF reopened on page 2 at 150% zoom. The test confirmed the process PID changed.

- **2026-11-26** — Updated the planning estimates after the lifecycle checks. Overall roadmap is 45%, Phase 2 and PDF Reader are 70%, and multi-tab workspace is 65%.
- **2026-11-26** — Added an instrumentation-only synthetic PDF provider and verified `ACTION_VIEW`, `ACTION_SEND`, and `ACTION_SEND_MULTIPLE` on `Medium_Phone`, API 37. VIEW tests cover temporary grants across Activity recreation, revocation/access-lost UI, and persistable-grant retention/reopen; SEND opens the provider-backed PDF, and SEND_MULTIPLE confirms duplicate URI collapse to one tab. Cleanup releases temporary and persisted grants even after test failures. At this point, `scripts/test-device.ps1 --console=plain` passed 33 connected tests (app 5, database 11, PDF 6, workspace 11), and `scripts/check.ps1 --console=plain` passed all 373 actionable tasks. S1 remains open for provider process-death coverage and the persistable-retention-failure warning Toast; physical performance evidence is still missing.
- **2026-11-26** — Added a Room reconciliation fault-injection regression based on AndroidX Room's documented rollback contract. A temporary SQLite trigger aborts location insertion after document writes; the connected test verifies surfaced failure, complete rollback, successful retry, and idempotent repeated reconciliation. Studied Nextcloud Android's move precondition/side-effect ordering as an adjacent codebase example and documented which patterns transfer versus why server-backed operations do not meet local SAF checksum/source-retention guarantees. Added the required project quality/review routine, public standards references, project gap register, and PR checklist. Focused database instrumentation passed (12 tests); `scripts/check.ps1 --console=plain` passed (373 tasks); `scripts/test-device.ps1 --console=plain` passed 34 connected tests on `Medium_Phone` API 37 (app 5, database 12, PDF 6, workspace 11). Progress bars unchanged because this adds a quality gate, not a roadmap feature. Release-variant testing, provider process-death/grant-denial coverage, branch protection, and physical-device performance remain open.
- **2026-11-26** — Re-ran the focused provider-grant class: all four tests passed on `Medium_Phone`, API 37. `scripts/test-device.ps1 --console=plain` passed all 34 connected tests (app 5, database 12, PDF 6, workspace 11); `scripts/check.ps1 --console=plain` passed all 373 actionable tasks. The access-lost screen is verified; an in-run process-death experiment was removed because `am kill` did not confirm target-process termination and `am force-stop` terminated instrumentation. Progress percentages remain unchanged: the provider process-death and persistable-retention-failure Toast gaps still block S1 closure.
- **2026-11-26** — Added `failedPersistableGrantRetentionShowsTemporaryAccessWarning`, an API 37 integration test using a real temporary-only provider grant. It delivers a persistable request through `Instrumentation.callActivityOnNewIntent`, asserts no persisted permission was recorded, and observes the warning Toast's accessibility event. All 5 provider tests passed; `scripts/test-device.ps1 --console=plain` passed 35 connected tests (app 6, database 12, PDF 6, workspace 11), and `scripts/check.ps1 --console=plain` passed all 373 actionable tasks. Raised external-intent evidence from 93% to 95%; external-provider process-death restoration remains open.
- **2026-11-26** — `scripts/test-provider-process-death.ps1` passed twice on `Medium_Phone`, API 37, restoring synthetic-provider page 2/150% after confirmed PID changes (31129→31487 and 31789→32163). The final `scripts/check.ps1 --console=plain` rerun passed all 373 actionable tasks (`BUILD SUCCESSFUL in 24s`); `scripts/test-device.ps1 --console=plain` passed all 35 connected tests (app 6, database 12, PDF 6, workspace 11). The script and instrumentation cleanup released grants; named local/device hierarchy dumps were removed and no synthetic URI grant records remained. S1 is closed; S2 is active. Physical-device performance evidence was not collected.
- **2026-11-26** — S2 viewport/lifecycle slices: visible pages are submitted to the renderer in descending visible-pixel area, with stable ties and zero-visible filtering covered by two JVM tests. A connected regression exercised 12 sequential open/render/close sessions through the same renderer. Final `scripts/check.ps1 --console=plain` passed all 373 tasks (`BUILD SUCCESSFUL in 38s`, 17 executed); `scripts/test-device.ps1 --console=plain` passed all 36 connected tests (app 6, database 12, PDF 7, workspace 11) on `Medium_Phone`, API 37. No physical-device frame/P95/PSS measurements or native-handle counts were collected; link-target restoration and broader inactive-renderer stress remain open.

- **2026-11-26** — Fixed PDF magnification and page navigation. Zoom scales both page dimensions and supports horizontal panning. Go and Return issue explicit page requests, including page 1, independently of scroll observations. A Compose test verified the page grows at 150%, pans horizontally, and accumulates pinch motion. The app test verified Go and Return to page 1 and preserved page and zoom across Activity recreation. `scripts/check.ps1 --console=plain` passed 373 tasks. `scripts/test-device.ps1 --console=plain` passed all 37 connected tests on `Medium_Phone` (API 37). The host-driven provider process-death scenario and physical performance benchmarks remain outside this run.

- **2026-11-26** — Deduplicated managed reader tabs across overlapping folder grants. The JVM regression verifies stable tab identity and the latest selected root. The connected regression restores legacy duplicate tabs and preserves selection, order, and draft protection. `scripts/check.ps1 --console=plain` passed 373 tasks. `scripts/test-device.ps1 --console=plain` passed 38 tests on `Medium_Phone`, API 37 (app 6, database 12, PDF 7, workspace 13).

- **2026-11-26** — Added reader support for embedded page-to-page GoTo links surfaced by the Android renderer on API 35+. An API 37 app test tapped a real link annotation, checked that blank space did not jump, exercised the accessibility action, and restored the source zoom after Activity recreation. `scripts/check.ps1 --console=plain` passed 373 tasks. `scripts/test-device.ps1 --console=plain` passed 39 tests on `Medium_Phone`, API 37 (app 7, database 12, PDF 7, workspace 13).
- **2026-11-26** — The API 37 host check killed the background app, confirmed the original PID exited, and restarted its retained task with the Android history-launch flag. The destination reopened on page 3 at 125% in a new process. Return restored page 1 at 150%.

- **2026-11-27** — Updated viewport scheduling to finish one in-flight render, skip obsolete queued pages, and discard unpublished offscreen bitmaps. Two connected workspace regressions verify reuse during viewport changes, cached links, and visible-page retention after eviction. `scripts/check.ps1 --console=plain` passed 373 tasks. `scripts/test-device.ps1 --console=plain` passed 41 tests on `Medium_Phone`, API 37 (app 7, database 12, PDF 7, workspace 15).

- **2026-11-27** — Added zoom refinement from a 1,600-pixel to a 2,400-pixel maximum edge, reused the sharper cached raster after zoom-out, and verified standard-resolution fallback. The renderer now recycles unpublished bitmaps when cancellation interrupts the worker handoff. A two-document stress test passed 12 cancellation and reopen cycles. `scripts/check.ps1 --console=plain` passed 373 tasks. `scripts/test-device.ps1 --console=plain` passed 44 tests on `Medium_Phone`, API 37 (app 7, database 12, PDF 8, workspace 17).

- **2026-11-27** — Shared 50 synthetic PDFs into the app and switched through every tab. Descriptor snapshots found only the selected fixture open at each rendered checkpoint. The test reproduced an active-reader restart when closing an inactive tab, then passed after the close handler stopped reopening the renderer. Closing the active tab selected its neighbor. Activity recreation preserved 48 remaining tabs and the saved page and zoom. The local gate passed 373 tasks, and the connected gate passed 45 tests on `Medium_Phone`, API 37 (app 8, database 12, PDF 8, workspace 17).

- **2026-11-27** — Added the host-driven `scripts/test-workspace-process-death.py` scenario. Two runs on `Medium_Phone`, API 37, confirmed the original process exited and Android reopened the same task in a new process. The final run scanned to the end of the tab strip and verified exactly 48 surviving tabs in order, with tab 2 active at page 3 and 150% zoom and tab 1 returning to page 2 and 125%. The local check passed 373 tasks. Release-like physical memory measurement remains open.

- **2026-11-27** — Added viewport tiles at 300% zoom and higher. The reader requests up to six intersecting tiles, each with a 768-pixel maximum edge, and keeps the preview beneath them. Device tests verify cropped PDF colors, on-screen overlay placement, pan updates, cache reuse, and disposal of stale unpublished bitmaps. `scripts/check.ps1 --console=plain` passed 373 tasks. `scripts/test-device.ps1 --console=plain` passed 48 tests on `Medium_Phone`, API 37 (app 8, database 12, PDF 9, workspace 19).
- **2026-11-28** — Extended API 35+ internal GoTo links to retain normalized destination X/Y, destination zoom, and same-page links. The reader request now scrolls the target page and offsets it toward the destination anchor, while the return stack still restores the source page and zoom. Focused PDF and workspace JVM suites pass with the Android SDK configured explicitly. A real same-page/coordinate fixture and physical scroll verification remain open.

## Phase 1 progress — ███████████████████░ 95%

- The app launches into Explore. The Android picker grants read access to the selected tree. Room stores the root and reuses its UUID when the same tree is authorized again.
- Explore lists folders and PDFs from one direct provider query per folder load. It supports switching roots, breadcrumbs, system Back, filtering, sorting, and distinct empty and error states.
- Android task restoration recovers the selected root, folder path, filter, sort, and the visible row ID and pixel offset. Room retains authorized roots across cold launches.
- `scripts/check.ps1 --console=plain testDebugUnitTest connectedDebugAndroidTest` passed on Windows. The connected suite on `Medium_Phone` verified that migration from Room schema 1 to 2 preserves existing document metadata and adds the roots table.
- On the same emulator, the Android picker authorized two synthetic roots. Reauthorizing the first kept one entry. Switching roots showed the correct directory. Returning through Recents after `adb shell am kill` restored the nested folder, filter, descending sort, and visible PDF row at the same offset.
- Room schema 3 links each discovered PDF to a stable workspace UUID and keeps a separate access URI per authorized tree. Explore uses the UUID for PDF row keys and scroll restoration. Folder loads reconcile only the files in the folder being displayed.
- The full check passed with the schema 2→3 migration, overlapping grant, distinct provider identity, and metadata refresh tests. After upgrading the installed debug app, browsing 35 synthetic PDFs through two overlapping SAF grants produced 35 document IDs and 70 location records.
- Explore uses a single location row, a root menu, a compact filter, and flat file rows with outlined icons. The [Explore UI wireframe](diagrams/05-explorer-ui-wireframe.md) shows the browsing, first-launch, and error states.
- The full check passed after the UI update. On `Medium_Phone`, the new controls switched roots, opened a nested folder, returned through a breadcrumb, sorted PDFs by name, and filtered the list to a single PDF.
- Explore offers **Choose folder again** when access is lost and **Retry** when the folder provider fails. A provider error stays distinct from an empty folder.
- Two connected Explore recovery tests passed on `Medium_Phone`. They cover lost access, missing cursors, provider-reported errors, and recovery without losing the nested folder or PDF identity. The real Android picker also restored read access to a saved synthetic folder. The grant survived a process restart, and Room retained the original root ID.
- Release-mode startup and large-folder performance still need measurements on a physical Android device.

## Phase 2 progress — ███████████████░░░░░ 75%

- Tapping a PDF in Explore opens its read-only SAF location from Room and renders page 1. The reader shows the file name and page count. It distinguishes inaccessible, unavailable, malformed, password-protected, and non-seekable inputs.
- The first-page render runs off the UI thread with one worker and a 1,600-pixel edge limit. Native handles close after rendering. Android task restoration reopens the selected PDF from its saved document and root IDs.
- `scripts/check.ps1 --console=plain testDebugUnitTest connectedDebugAndroidTest` passed. The PDF device suite verified bounded raster size and malformed or missing inputs.
- On `Medium_Phone`, a synthetic three-page PDF opened from Explore and rendered page 1. Returning through Recents after a process kill reopened the PDF. Back restored the folder and filter. A malformed PDF showed the error state, and system Back restored the original list scroll offset.
- The reader now supports bounded zoom (0.5x–5x), pinch and double-tap gestures, minus/plus controls, and a reset control. The current page and zoom are retained in SavedStateHandle and restored when reopening the same document after process restoration.
- `MainActivity` now handles `ACTION_VIEW` and `ACTION_SEND` PDFs in `singleTop` mode. Shared locations are resolved through the external-PDF resolver and intent coordinator, focusing an existing URI-backed tab or creating a distinct tab without duplicate URI instances.
- External sharing now reads both `EXTRA_STREAM` and `ClipData`; `ACTION_SEND_MULTIPLE` opens each distinct PDF as a logical tab and focuses the final PDF. When a provider advertises persistable read access but Android refuses to retain it, the app warns that the URI may only remain available during this session. API 37 instrumentation opens a three-page PDF from a synthetic `content://` provider via VIEW, SEND, and SEND_MULTIPLE; verifies temporary/persistable grants through Activity recreation, access-lost UI after revocation, and the failed-retention warning; and asserts duplicate URIs collapse to one tab. The host-driven process-death test passed twice, restoring page 2/150% through Recents with a changed PID.
- External-intent handling now checks that both read and persistable flags are present before attempting to retain a grant. Resolver tests cover multiple shared PDFs, non-PDF filtering, stream fallback, and malformed percent escapes without crashing.
- A horizontal reader tab strip now opens managed and external documents as logical tabs, switches between them, and closes tabs while promoting the adjacent active tab. Tab order, IDs, URI, document/root identity, and active selection are saved in Activity instance state.
- Opening one managed PDF through overlapping grants focuses its existing tab and selects the latest folder location. Restoring a session with duplicate managed tabs keeps the first tab ID and order, the active alias's location, and any unsaved-draft close guard.
- `MultiTabPersistenceTest` passed on `Medium_Phone`, verifying tab order, document identity, and active-tab restoration from the saved Bundle. Reader handles remain scoped to the active rendering session. The API 37 Recents test separately verified both tabs and per-tab position after process death for managed PDFs.
- Reading positions are now stored per managed document or external URI, so switching tabs no longer overwrites the previously active document's page/zoom. Retry preserves the external URI source instead of looking it up as a managed SAF document.
- `MultiTabPersistenceTest` now also exercises 50 logical tabs, checking unique document identity, one active tab, 49 suspended tabs, and order after state restoration. All 6 connected workspace tests passed on `Medium_Phone`. This validates state handling only; it is not evidence of 50 live PDF renderers or bounded PSS.
- Temporary external URI grants now trigger an explicit session-lifetime notice, while persistable read grants do not; failed attempts to retain an advertised persistable grant still show the same warning. The notice policy is covered for temporary, persistable, and absent read-grant flags.
- Saved-tab restoration now ignores malformed document UUIDs and duplicate tab IDs/URIs, normalizes to one active tab, and preserves unsaved-draft markers. Connected tests exercise those Bundle round trips and ensure draft tabs cannot close without an explicit force-close; this does not verify Activity process death or a user-facing draft prompt.
- `ReaderPositionPersistenceTest` passes on API 36 for independent per-URI page/zoom positions, invalid-state sanitization, and restoration into a reconstructed `SavedStateHandle`. `ReaderScreenRestoreTest` also passes, asserting initial composition does not overwrite the saved page. API 37 instrumentation verifies synthetic-provider VIEW/SEND/SEND_MULTIPLE handoff, temporary and persistable VIEW grants across Activity recreation, revocation/access-lost UI, failed-retention warning, and duplicate URI collapse. The process-death checks cover managed PDFs, a synthetic-provider PDF, and the origin of an embedded GoTo link in a synthetic PDF. The latest local gates passed 373 build tasks and 48 connected tests.

## Verified environment
| Component | Version | Evidence |
|---|---|---|
| OS | Windows 11 10.0.26200 (amd64) | `.\gradlew.bat --version` Daemon JVM line |
| JDK | OpenJDK 21.0.10 (Temurin-21.0.10+7-LTS) | `java -version` |
| Git | 2.53.0.windows.1 | `git --version` |
| ADB / platform-tools | 36.0.2-14143358 | `adb version` |
| Android SDK root | Local Android SDK | `$env:ANDROID_HOME` |
| SDK platforms installed | 28, 31, 33, 34, **35**, 36 | SDK directory listing |
| Build-tools installed | 34.0.0, 35.0.0, 36.1.0 | SDK directory listing |
| Gradle (wrapper) | **8.13** (bin, cached) | `.\gradlew.bat --version` → Gradle 8.13 |
| AGP | 8.9.2 | `gradle/libs.versions.toml` |
| Kotlin | 2.1.0 | `gradle/libs.versions.toml` |
| KSP | 2.1.0-1.0.29 | `gradle/libs.versions.toml` |
| Compose BOM | 2025.05.00 | `gradle/libs.versions.toml` |
| Room | 2.7.1 | `gradle/libs.versions.toml` |
| compileSdk / targetSdk | 35 | `app/build.gradle.kts` |
| minSdk | 26 (API 26 = Android 8.0) | `app/build.gradle.kts` |
| AVD active & verified | Medium_Phone — API 37, x86_64, PlayStore | `adb devices` → `emulator-5554` |
| Android Studio | 2025.2.2 | `%LOCALAPPDATA%\Google\AndroidStudio2025.2.2` |

## Completed tasks and evidence

### 1. Test Suite Verification
- **Unit Tests (JVM)** — `.\gradlew.bat testDebugUnitTest` passed:
  - `core:model:DocumentIdTest`: Identity equality, value class behavior, UUID round-trip.
  - `core:model:ConflictResolverTest`: Numerical suffix resolution (`Keep Both` policy, R11).
  - `core:model:FrecencyCalculatorTest`: Exponential decay scoring with 14-day half-life (R24).
  - `core:jobs:JobStateTransitionTest`: Valid state transitions & terminal state guards.
  - `JobStateTransitionTest.testJournalPhaseRecoveryActionMapping`: Unit-level mapping from journal phase to proposed recovery action only; no crash-recovery executor or durable journal is implemented.
  - `app:AppSmokeTest`: Project test harness baseline.
- **Regression & Fault-Injection Tests (JVM)**:
  - `core:filesystem:TwoPhaseStagingManagerRegressionTest`: Validated that in cases of bit rot/stream corruption or destination commit failure, **source files are guaranteed to remain 100% intact and uncorrupted** (R29, Invariant 19).
- **Connected Integration Tests (Active Emulator `emulator-5554`)** — `.\gradlew.bat connectedDebugAndroidTest` passed:
  - `core:database:DocumentDaoIntegrationTest`: Transactional Room upsert, Flow observation ordered by modified timestamp, deletion.
  - `core:database:WorkspaceDatabaseTest`: In-memory Room database setup & schema validation.
  - `core:pdf:SyntheticPdfMultiPageIntegrationTest`: 10-page synthetic PDF document generated and rendered sequentially with deterministic handle disposal.
  - `core:pdf:FrameworkPdfRendererSpikeTest`: Framework `PdfRenderer` render cycle and corrupted input rejection.
- **Full Verification Pipeline (`scripts/check.ps1`)**:
  - `BUILD SUCCESSFUL in 34s` across 323 actionable tasks (assembleDebug, testDebugUnitTest, lintDebug).

### 2. Mermaid Visual Architecture & Workflow Documentation
- **Architecture Diagrams** ([docs/diagrams/01-architecture-diagrams.md](diagrams/01-architecture-diagrams.md)):
  - 8-Module dependency graph.
  - Clean Architecture & Unidirectional Data Flow (UI -> ViewModel -> UseCase/Repo -> Infrastructure).
  - Room Database Entity-Relationship Diagram (ERD).
  - Two-Phase Journaled Staging Protocol (File move/copy consistency).
  - Viewport Tile Rendering & Byte-Weighted LRU Cache.
- **Workflow Diagrams** ([docs/diagrams/02-workflow-diagrams.md](diagrams/02-workflow-diagrams.md)):
  - External PDF Intent Open Workflow (`ACTION_VIEW` / `ACTION_SEND` single-instance coordinator).
  - 10-File Review & Shortlisting Workflow (Scenario T01).
  - Bulk Cross-Folder Selection & Move Workflow (Scenario T02, conflict resolution).
  - Annotation Overlay, Draft Journaling & Safe Save Pipeline (Scenario T05).
  - Background Durable Job & Crash Recovery Lifecycle (WorkManager state transitions).
- **Navigation Diagrams** ([docs/diagrams/03-navigation-diagrams.md](diagrams/03-navigation-diagrams.md)):
  - Primary 4-destination navigation architecture (Home, Explore, Workspace, Activity).
  - Explore hierarchical folder navigation & breadcrumbs.
  - Reader viewport chrome & immersive mode transitions with return-to-origin pill.
  - Multi-tab logical state machine (Active, Suspended, Closing with draft protection).
- **Actions & Controls Specification** ([docs/diagrams/04-actions-and-controls.md](diagrams/04-actions-and-controls.md)):
  - Interactive control hierarchy by screen.
  - Contextual action sheets & bottom bar transitions.
  - Gestures vs. accessible hardware/touch equivalents (48dp min targets, TalkBack support).
  - Touch target layout diagram.

## Blockers and decisions
- **ADR-009 (Versions)**: Resolved and pinned.
- **ADR-003 (PDF Backend Spike)**: Framework `PdfRenderer` verified for baseline viewing and error handling.

## Tracking documents

- [Task tracker](TASKS.md) — active work queue and milestone task board.
- [QA tracker](QA.md) — verification evidence, scenario coverage, gaps, and release gates.
- [Workflow/goal alignment](WORKFLOW-GOAL-ALIGNMENT.md) — action and goal alignment scores for every roadmap stage.

## Next action
Add and run a real PDF fixture with exact GoTo coordinates and same-page anchors. Then verify target offsets and Return behavior on an API 37 emulator/device. Physical-device benchmarks remain open for Explorer startup and large folders, and for Reader frame timing, zoom latency, and memory. Phase 4 still needs atomic no-replace commits before Move can ship.
