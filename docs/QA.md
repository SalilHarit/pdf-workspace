# Quality assurance tracker
Baseline: 2026-11-26

This tracker separates verified evidence, pending execution, and known gaps. It does not treat mocks or target estimates as device measurements.

## Verification summary

| Gate | Result | Evidence | Remaining gap |
|---|---|---|---|
| Debug build | Pass | `scripts/check.ps1 --console=plain` BUILD SUCCESSFUL | Keep rerunning after subsequent changes |
| Unit tests | Pass | Latest `scripts/check.ps1 --console=plain` passed all 373 actionable tasks. `ReaderViewportPriorityTest` also verifies largest-visible-area-first ordering, stable ties, and exclusion of zero-visible candidates. | No current JVM-test blocker; provider lifecycle gaps are tracked in the connected/integration rows below |
| Reader restoration regression | Pass (initial composition, Activity recreation, managed-PDF and provider-backed process death, and provider grant lifecycle) | `ReaderScreenRestoreTest` passed on API 36. `WorkspaceRecreationTest` passed on API 37 with selected tab/page/zoom retained. Synthetic-provider VIEW/SEND/SEND_MULTIPLE tests cover grant lifecycle. The host driver restored provider-backed page 2 and 150% zoom after confirmed process termination on two API 37 runs. | Additional providers and PDF destination formats remain |
| Android lint | Pass | `:app:lintDebug` passed in full verification | Recheck changed UI/resources |
| Testing pipeline | Pass (local gates) | `scripts/check.ps1 --console=plain` passed 373 actionable tasks. `scripts/test-device.ps1 --console=plain` passed 48 connected tests (8 app, 12 database, 9 PDF, 19 workspace) on `Medium_Phone`, API 37. | Hosted GitHub Actions and branch protection remain unverified |
| Reader zoom and navigation | Pass (API 37 emulator) | The reader requests a 2,400-pixel raster at 150%. At 300%, native and Compose tests verify tile crop placement, visible preview coverage, and new tile requests after panning. Other tests cover gestures, Go, Return, and recreation. | Physical latency and performance at high zoom remain open |
| Internal PDF links | Partial — exact model implemented; emulator fixture pending | API 35+ extraction now retains normalized destination X/Y and zoom, permits same-page targets, and the Compose reader applies target offsets. Focused PDF/workspace JVM suites pass. The existing app test covers touch, accessibility, Activity recreation, and Return after process death. | A real exact-coordinate/same-page PDF fixture and physical scroll verification remain |
| Kotlin style check | Partial / failed | Workspace ktlint still reports existing Compose naming/formatting findings and legacy test formatting; the new viewport-priority test and its changed imports have no remaining ktlint findings | Full style cleanup is outside this slice; existing unrelated style findings remain |
| Room migrations | Pass | Schema 2→3 and synthetic migration tests passed on emulator | Force-stop/reboot matrix remains |
| Metadata reconciliation idempotency | Pass | Connected tests repeat identical folder observations (including duplicate provider IDs) and assert stable UUID/content version/page count with a single persisted location | Multi-root concurrent reconciliation stress remains |
| Metadata transaction rollback and retry | Pass | A SQLite trigger aborts a location insert after document reconciliation starts; the connected test asserts the exception surfaces, both table writes roll back, retry succeeds, and replay stays idempotent | Multi-root concurrent reconciliation stress and process interruption remain |
| Staging reliability/integrity | Pass (fault-injection baseline) | All 10 `TwoPhaseStagingManagerRegressionTest` cases pass: checksum-verified bytes, simulated cross-filesystem fallback, retained source on cleanup failure, source/destination concurrent-change preservation, ten barrier-synchronized same-destination races, corruption/commit-failure safety, no-overwrite conflicts, staging cleanup, and missing-source behavior | Fallback is simulated at the filesystem boundary rather than exercised across physical volumes; process/power loss and crash recovery remain |
| SAF explorer recovery | Pass | Lost access, missing cursor, provider error, real picker grant | Large-root and physical-provider stress remains |
| PDF rendering | Pass | API 37 tests verify both raster sizes, 12 open/render/close sessions, and 12 queued-document handoffs. The 50-tab app test checks that only the selected fixture file is open at every rendered checkpoint. | Native memory and physical frame/PSS evidence remain open. The handoff test cancels between native renders. |
| Tab persistence | Pass (50-tab Activity and process recovery) | The app test covers switching, closing, and Activity recreation. The API 37 host test confirms the original process exits, then checks the same task restores 48 surviving tabs in order and two independent page and zoom positions. Legacy managed alias restore and unsaved-draft prompts have separate coverage. | Physical memory measurements remain |
| Per-tab reading position | Pass (state layer and lifecycle samples) | `ReaderPositionPersistenceTest` passed on API 36 for independent URI page/zoom state, invalid-state sanitization, and restoring into a reconstructed `SavedStateHandle`; managed and synthetic-provider reader positions were restored after process death on API 37. | Cross-tab UI position restoration under full process death and renderer stress remain |
| External share resolution | Pass (resolver/policy, synthetic-provider VIEW/SEND/MULTIPLE handoff, and provider-backed process restoration) | Resolver tests cover VIEW, SEND ClipData, EXTRA_STREAM fallback, SEND_MULTIPLE ordering, non-PDF filtering, malformed URI escapes, blank-URI rejection, cross-source deduplication, read/persistable flag gating, and temporary-access notice policy. API 37 synthetic-provider tests verify all three actions, VIEW temporary/persistable grants, Activity recreation, revocation/access-lost UI, failed-retention warning, and duplicate URI collapse for SEND_MULTIPLE. The host driver restored page 2 and 150% zoom after a confirmed process kill on two runs. | Real-provider breadth remains |
| Process restoration | Pass for managed PDFs, the synthetic external provider, and the GoTo fixture | API 37 restored managed tabs and provider-backed page 2/150% through Recents after confirmed process termination. The link fixture restored its destination and Return history after starting the retained task with the Android history-launch flag. | Broader provider and PDF destination coverage remain |
| Accessibility | Partial | Existing controls include semantic PDF-page and text controls | Automated contrast, TalkBack, 48dp, dynamic type, and keyboard audit missing |
| Viewport render scheduling | Pass (API 37 emulator) | Controlled tests verify page and tile reuse, preview retention, offscreen disposal, and cache eviction. A panning test discards an unpublished tile and reuses cached detail when returning to its region. | Physical measurements remain |
| Performance | Blocked | Emulator tests verify render scheduling and bitmap reuse. | Record release-like startup, open, scroll, zoom, PSS, and frame distribution on a physical device |
| Offline/privacy | Partial | App architecture makes no mandatory network dependency | Review dependencies, logs, network calls, private mode, and history deletion |

## Automated evidence

### Passing commands

- `gradlew.bat :feature:workspace:testDebugUnitTest :feature:workspace:compileDebugAndroidTestKotlin --console=plain` — passed workspace JVM tests and compiled the Compose instrumentation test.
- `scripts/check.ps1 --console=plain` — passed after reader-restoration fix; `BUILD SUCCESSFUL in 37s`, 373 actionable tasks (33 executed, 340 up-to-date).
- `gradlew.bat :feature:workspace:testDebugUnitTest --tests '...ReaderZoomTest' --console=plain`
- `scripts/check.ps1 --console=plain`
- `gradlew.bat :feature:workspace:testDebugUnitTest --tests '...ExternalPdfIntentResolverTest' --tests '...IntentCoordinatorConnectiveWorkflowTest' --console=plain`
- `gradlew.bat :feature:workspace:testDebugUnitTest --tests '...MultiTabSessionTest' --tests '...ExternalPdfIntentResolverTest' :feature:workspace:connectedDebugAndroidTest --console=plain` — passed; 8 connected tests completed on Medium_Phone, covering saved-tab corruption filtering and draft-marker restoration in addition to existing persistence cases.
- `gradlew.bat :core:pdf:testDebugUnitTest --tests '...PdfPageRenderBoundaryTest' --console=plain` — passed; deterministic tests assert cancellation is not returned as a null page and invalid page state remains recoverable.
- `gradlew.bat :core:pdf:connectedDebugAndroidTest --console=plain` — passed all 6 PDF renderer instrumentation tests on Medium_Phone, including renderer cancellation/cleanup and follow-up session availability.
- `gradlew.bat :core:filesystem:testDebugUnitTest :core:database:connectedDebugAndroidTest --console=plain` — passed; filesystem unit tests completed and all 11 database instrumentation tests passed on Medium_Phone, including repeated reconciliation idempotency.
- `gradlew.bat :core:filesystem:testDebugUnitTest --console=plain` — passed; all 10 `TwoPhaseStagingManagerRegressionTest` cases and 4 `SafDocumentTest` cases passed, with zero failures/errors/skips.
- `gradlew.bat :core:jobs:testDebugUnitTest --console=plain` — passed all 4 `JobStateTransitionTest` cases, including the requirement to verify the committed destination before source deletion.
- `scripts/check.ps1` — passed after the concurrency/source-mutation regression additions; `BUILD SUCCESSFUL in 20s`, 373 actionable tasks (10 executed, 363 up-to-date).
- `scripts/check.ps1` — passed after the journal-action mapping change; `BUILD SUCCESSFUL in 27s`, 373 actionable tasks (33 executed, 340 up-to-date).
- `scripts/check.ps1` — passed after the staging fault-injection changes; `BUILD SUCCESSFUL in 41s`, 373 actionable tasks (45 executed, 328 up-to-date), including all-module JVM tests, lint, and app assembly.
- `scripts/check.ps1` — passed expanded all-module assembly, JVM test, and lint gates; 373 actionable tasks.
- `scripts/test-device.ps1` — passed database (11), PDF (6), and workspace (8) connected tests on Medium_Phone (25 total).
- `python -c "import yaml; yaml.load(open('.github/workflows/android-ci.yml'), Loader=yaml.BaseLoader)"` — passed workflow YAML parsing. Bash `-n` passed for both shell scripts; Bash execution could not be exercised on Windows because the available Bash is WSL without the Windows JDK.
- `scripts/check.ps1 --console=plain` — passed after the focused cancellation test was added; `BUILD SUCCESSFUL`, 323 actionable tasks, including app lint.
- `scripts/check.ps1 --console=plain` — latest required full verification passed; `BUILD SUCCESSFUL in 31s`, 373 actionable tasks (10 executed, 363 up-to-date), including app assembly, module JVM suites, and lint.
- `scripts/test-device.ps1 --console=plain` — passed all 35 connected tests on `Medium_Phone`, API 37 (app 6, database 12, PDF 6, workspace 11).
- `gradlew.bat :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=org.codeforgelabs.pdfworkspace.ExternalProviderGrantTest' --console=plain` — passed all 5 synthetic-provider grant tests on `Medium_Phone`, API 37, including the failed-retention warning assertion.
- `.\scripts\test-provider-process-death.ps1` — passed twice on `Medium_Phone`, API 37; each run confirmed page 2 and 150% zoom after the original app PID exited and the retained Recents task reopened in a new PID. The driver installs debug/test APKs and cleans synthetic grants and temporary hierarchy files.
- `python scripts/test-workspace-process-death.py` — passed twice on `Medium_Phone`, API 37. The final run verified exactly 48 ordered tabs and two saved reading positions after the retained task reopened in a new process. The driver removed its cache fixtures and UI hierarchy dump.
- `.\scripts\check.ps1 --console=plain` — latest rerun passed, `BUILD SUCCESSFUL in 24s`, 373 actionable tasks (10 executed, 363 up-to-date).
- `.\scripts\test-device.ps1 --console=plain` — latest rerun passed 35 connected tests on `Medium_Phone`, API 37 (app 6, database 12, PDF 6, workspace 11).
- `gradlew.bat :feature:workspace:testDebugUnitTest --tests "org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderViewportPriorityTest" --console=plain` — passed both viewport-ordering tests.
- `scripts/check.ps1 --console=plain` — passed after viewport-priority implementation; `BUILD SUCCESSFUL in 43s`, 373 actionable tasks (34 executed, 339 up-to-date).
- `scripts/test-device.ps1 --console=plain` — passed all 35 connected tests on `Medium_Phone`, API 37 (app 6, database 12, PDF 6, workspace 11).
- `gradlew.bat :core:pdf:connectedDebugAndroidTest --console=plain` — passed all 7 PDF instrumentation tests on `Medium_Phone`, API 37, including 12 sequential renderer open/render/close cycles.
- `scripts/check.ps1 --console=plain` — final rerun after implementation/format cleanup passed; `BUILD SUCCESSFUL in 38s`, 373 actionable tasks (17 executed, 356 up-to-date).
- `gradlew.bat :core:pdf:testDebugUnitTest :feature:workspace:testDebugUnitTest --console=plain` — passed focused exact-link model and workspace JVM suites after the 2026-11-28 anchor implementation.
- `scripts/test-device.ps1 --console=plain` — passed all 36 connected tests on `Medium_Phone`, API 37 (app 6, database 12, PDF 7, workspace 11).
- `gradlew.bat :feature:workspace:testDebugUnitTest --tests '...ExternalPdfIntentResolverTest' :feature:workspace:connectedDebugAndroidTest :app:assembleDebug --console=plain` — passed; includes external share-resolution tests and app build.
- `gradlew.bat :feature:workspace:testDebugUnitTest --tests '...ExternalPdfIntentResolverTest' --console=plain` — final 7 resolver/policy tests passed.
- `gradlew.bat :feature:workspace:testDebugUnitTest :feature:workspace:connectedDebugAndroidTest --console=plain` — passed; JVM and connected workspace suites completed.
- `gradlew.bat :feature:workspace:connectedDebugAndroidTest --console=plain` — passed all 10 tests on API 36 `M2_API36`, including Compose initial-page restoration and unsaved-draft close confirmation. The test runtime resolves Espresso 3.7.0 after adding an explicit module dependency; without it the transitive version was 3.5.0 and Compose failed before assertions.
- `scripts/test-device.ps1 --console=plain` — passed all 28 connected database (11), PDF (6), and workspace (11) tests on API 36 `M2_API36`.
- `scripts/test-device.ps1 --console=plain` — passed all 33 connected tests on `Medium_Phone` API 37: app (5, including synthetic-provider VIEW/SEND/SEND_MULTIPLE and grant lifecycle tests), database (11), PDF (6), and workspace (11).
- `gradlew.bat :app:connectedDebugAndroidTest --console=plain` — passed all 5 app instrumentation tests on `Medium_Phone` API 37, including synthetic-provider SEND and SEND_MULTIPLE delivery and duplicate-URI tab deduplication.
- `scripts/check.ps1 --console=plain` — passed after provider instrumentation changes; `BUILD SUCCESSFUL in 23s`, 373 actionable tasks (10 executed, 363 up-to-date).
- `scripts/check.ps1 --console=plain` — passed `BUILD SUCCESSFUL in 26s`, 373 actionable tasks (10 executed, 363 up-to-date), including app assembly, all module JVM tests, and lint.
- `gradlew.bat :feature:workspace:ktlintCheck :app:ktlintCheck --console=plain` and production-source-only ktlint check — both report existing formatting findings in app `MainActivity.kt`/`Theme.kt`, workspace Compose conventions and `IntentCoordinator.kt`, plus test/build-file findings. The modified `MultiTabSessionTest.kt` blank line and app import/when issues were corrected; remaining formatting debt is not a functional/build/lint failure.

The latest full verification produced `BUILD SUCCESSFUL in 31s` across 373 actionable tasks.

## Scenario coverage

| Scenario | Automated test | Device test | Status |
|---|---|---|---|
| T01 — ten similar PDFs review | None | None | Not started |
| T02 — bulk move with journal interruption | Staging fault-injection tests and unit-level phase/action mapping only | Not started | Not implemented: no durable journal or recovery executor |
| T03 — background work, external open, process kill | Tab and intent unit tests exist | Partial/none | Partial |
| T04 — 50 logical tabs and memory | API 37 app UI, coordinator, and host process tests | 50 PDFs switched, active-only fixture descriptors at rendered checkpoints, and 48 surviving tabs restored in order after confirmed process death. Physical PSS remains open. | Partial |
| T05 — save failure/disk/full/draft recovery | No save implementation | None | Not started |
| T06 — search jump and return origin | None | None | Not started |
| T07 — private mode and clear history | None | None | Not started |
| T08 — duplicate/similar-name revision compare | Conflict test only | None | Not started |

## QA risk matrix

| Risk | Severity | Current control | Follow-up |
|---|---|---|---|
| Slow or blank reader viewport | High | 64 MiB cache, bounded rendering, stale-work cancellation, and largest-visible-area-first page requests | Measure device frame performance and add release-mode viewport tests |
| Native handle leak | High | Session lock/close ownership and 12 sequential open/render/close cycles pass | Measure native handles and PSS under 50-renderer/inactive-tab stress |
| Lost reading position | Medium | SavedStateHandle page/zoom | Add SavedStateHandle + Activity + process-death tests |
| Duplicate external-document tabs | Medium | URI-keyed tab coordinator/resolver tests; synthetic-provider SEND_MULTIPLE test asserts duplicate URIs create one tab | Verify duplicate handling across multiple external providers |
| Accidental overwrite | High | `Keep Both` conflict policy documented | Implement guarded staging and explicit replacement confirmation |
| Source deletion before verified commit | Critical | Staging regression tests exist | Do not expose move/delete UI until full recovery workflow passes |
| Telemetry or network dependency | Medium | No current mandatory app network flow | Audit manifest, libraries, logs, and release build |
| Accessibility regression | High | Existing Compose text and icon structure | Run TalkBack and touch-target audit |

## Release QA gate

A release candidate requires:

- Zero Android lint errors.
- Unit and connected suites passing on a supported API matrix.
- Named physical-device startup/open/scroll/zoom/PSS evidence.
- T02 and T05 source-integrity fault injection passing before destructive file actions ship.
- TalkBack and 48dp critical-action checks.
- Privacy/network/log review complete.
- Migration tests for every Room schema change.

## Next QA actions

1. Broaden provider compatibility and PDF link-format coverage. Verify same-page and exact destination anchors when implemented.
2. Run repeat-open/PDF-handle stress.
3. Before organization UI, complete and run T02 fault injection.
4. Update this file after each verification command with exact result and environment.
