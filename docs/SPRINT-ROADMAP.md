# Remaining Roadmap — Sprint Plan and Tracker

Baseline: 2026-11-25  
Planning assumption: two-week sprints, one Android engineer, with emulator access and occasional physical-device access. Sprint numbers are sequence estimates, not calendar commitments. Re-estimate after each sprint; device, provider, or native-backend blockers can extend a sprint.

## Current sprint focus

**Sprint S2 — Viewport, cache, and Explorer performance (In progress)**

S1 lifecycle acceptance is complete. The reader supports Android-rendered GoTo links between PDF pages. Continue Phase 2 with viewport and cache correctness. Physical-device performance measurements remain an exit gate.

**Sprint acceptance**

- When multiple pages intersect the viewport, submit pages for rendering in descending visible-pixel area; preserve layout order for ties and test zero-visible filtering.
- Reuse the result if a running render is still visible. Discard unpublished offscreen results and check that cache eviction never removes a page still on screen.
- Keep the current page visible during zoom refinement, check raster size limits and cache reuse, and exercise queued document opens after cancellation.
- Repeat open/render/close sessions on one renderer and confirm later sessions remain usable; report separately from native-handle/PSS measurements.
- Run the Compose regression on an emulator to confirm the saved page survives initial composition; separately verify page and zoom across Activity recreation and process death.
- Exercise `ACTION_VIEW`, `ACTION_SEND`, and `ACTION_SEND_MULTIPLE` with real synthetic PDFs; verify tab focus/de-duplication, grant persistence/temporary-access messaging, and behavior after grant revocation.
- Verify tab switching, closing, and draft protection after Activity recreation.
- Run `scripts/check.ps1` and `scripts/test-device.ps1`; record exact device/API and results in [STATUS.md](STATUS.md) and [QA.md](QA.md).
- Keep M2 open if lifecycle, provider-grant, or failure-path checks are missing. No physical performance claim without measurements.

**Current risks** include provider compatibility, additional PDF link formats, and physical-device performance. The API 37 GoTo fixture verifies Return after Activity recreation and after the retained task restarts in a new process.

**S1 checklist**

- [x] Add Compose restoration regression test; instrumented Kotlin source compiles.
- [x] Execute the saved-page initial-composition and explicit draft-close Compose tests on API 36 after pinning the workspace test runtime to Espresso 3.7.0.
- [x] Implement Go-to-page/Return and harden intent handling; focused JVM coverage passes.
- [x] Pass local full build/unit/lint gate (`scripts/check.ps1 --console=plain`, 373 actionable tasks) and connected database/PDF/workspace gate (28 tests on API 36).
- [x] Verify page, zoom, and closed-tab state through Activity recreation. The app regression test passed on `Medium_Phone`, API 37.
- [x] Verify page and zoom after process death for managed PDFs. Two SAF tabs, page 2, and 150% zoom restored through Recents on API 37.
- [x] Exercise `ACTION_VIEW`, `ACTION_SEND`, and `ACTION_SEND_MULTIPLE` with the synthetic Android provider; verify URI handoff, duplicate collapse, persistable/temporary grant behavior, and revocation.
- [x] Verify revoked/no-grant access displays the reader's access-lost state.
- [x] Verify the grant-retention-failure warning when only temporary access is available.
- [x] Verify provider-backed process-death restoration with the host driver; two API 37 runs restored page 2/150% after confirmed PID change.
- [x] Record provider-grant and lifecycle results.
- [x] Close S1 after provider process-death restoration evidence is complete.

## Sprint sequence

| Sprint | Status | Roadmap / issues | Goal and exit evidence |
|---|---|---|---|
| **S1 — M2 reader/workspace closure** | Done | Phase 2, ISSUE-006–009; lifecycle/provider verification | Provider VIEW/SEND/SEND_MULTIPLE, grant handling, recreation, and process-death restoration are verified; all S1 acceptance items are checked. Broader provider coverage and physical performance remain follow-ups. |
| **S2 — Viewport, cache, and Explorer performance** | **In progress (current)** | Phase 1 residual; ISSUE-005–006 | Complete byte-weighted viewport refinement, stale-work cancellation/priority and renderer lifecycle stress. Measure startup, 10k-item SAF browsing, scroll/zoom frame distribution, P95 latency, and PSS on named hardware. Close M1/M2 only against measured exit criteria. |
| **S3 — Recents and persistent selection** | Planned | Phase 3, ISSUE-010; recents/frecency/pins | Persist a cross-folder basket, pins, and recents/frecency. Verify identity stability, add/remove/clear semantics, process restoration, deletion/stale-location handling, and repository tests. |
| **S4 — Ten-file review workflow** | Planned | Phase 3, ISSUE-011; T01 | Implement frozen review order, preview/next/previous, reviewed vs. shortlisted states, and durable resume. Pass T01 with ten synthetic similar PDFs, process recreation, and no lost shortlist/order. |
| **S5 — Search and result return** | Planned | Phase 3, ISSUE-017; T06 | Build local extracted-text FTS indexing and page/result coordinates, progress/error handling, and search restoration. Verify index updates/removal, snippets, direct page jump/return origin, cancellation, and offline behavior. Complete M3 exit gate. |
| **S6 — Durable job and journal foundation** | Planned | Phase 4, ISSUE-012–013 | Define persisted job/journal schema and migrations, WorkManager orchestration, checkpoints, cancellation, and deterministic recovery decisions. Inject interruption at every journal phase; demonstrate idempotent restart before wiring destructive operations. |
| **S7 — SAF organization and conflict recovery** | Planned | Phase 4, ISSUE-013–014; T02 | Add destination planning/creation, verified staging/commit, Keep Both default, conflict/partial-success UI, retry, and recovery visibility. Run T02 fault injection across phases and providers. Never delete source before verified destination commit. Complete M4/MVP gate. |
| **S8 — Annotation overlay and durable drafts** | Planned | Phase 5, ISSUE-015; T05 preparation | Add a capability-gated annotation overlay, pen/highlighter/note commands, undo/redo, and draft journal. Verify draft restoration, cancellation, page coordinate stability, and unsupported-backend behavior without exposing fake controls. |
| **S9 — Verified save and page operations** | Planned | Phase 5, ISSUE-016; T05 | Implement staged save/Save As with non-zero output, reopen/checksum verification, destination conflict policy, and recoverable failure behavior. Add full-disk/crash fault injection; original remains intact. Include page operations only where backend support is proven. Complete M5 exit gate. |
| **S10 — Exact duplicate detection** | Planned | Phase 6, ISSUE-018; R14 | Stream SHA-256 through authorized locations with bounded I/O and resumable/cancellable jobs. Surface same-byte candidates without conflating document identity; test same-name/different-bytes, same-bytes/different instances, and provider errors. |
| **S11 — Similarity, revisions, and collections** | Planned | Phase 6 remainder | Add local text similarity/revision comparisons and collections only after exact-hash correctness. Communicate uncertainty, preserve user choice, and prohibit automatic deletion. Pass near-duplicate and no-auto-delete acceptance cases. Complete M6. |
| **S12 — Native compatibility and 16 KB readiness** | Planned | Phase 7, ISSUE-019 / ADR-003 | Confirm whether the selected PDF backend includes native code. If so, verify NDK/dependency 16 KB ELF alignment and test supported ABIs; if not, document evidence and residual risk. Do not introduce an unverified PDFium dependency. |
| **S13 — Accessibility, observability, and release** | Planned | Phase 7, ISSUE-020–021 | Add local-only startup/jank/PSS/cache diagnostics, accessibility and TalkBack pass (48dp, semantics, keyboard, font scaling, contrast), privacy/dependency/log review, supported-API matrix, and release-mode performance evidence. Complete release checklist; hosted CI/branch protections are repository-owner gates. |
| **S14 — Optional capability decisions** | Deferred | Phase 8 | For OCR, reflow, compression, true redaction, and editing, write separate feasibility/licensing/privacy/performance ADRs. Implement only a capability with verified backend support and focused acceptance tests; otherwise leave it absent. |

## Cross-sprint rules

- **Sequence:** S1–S2 close reader quality; S3–S5 deliver review/search; S6–S7 deliver safe organization; S8–S9 deliver editing/save; S10–S11 deliver comparison; S12–S13 harden release; S14 is optional.
- **Estimate:** about 14 two-week sprints (roughly 7 months of focused single-engineer work), excluding device procurement, external-provider delays, holidays, and major scope changes. Treat S1–S2 as variable because physical measurements depend on device access.
- **Gates:** no sprint is complete on code presence alone. Require its acceptance evidence, tests, error-path review, and a STATUS/QA update. Do not raise progress bars for planning work.
- **Integrity:** keep destructive move/delete/save controls hidden until relevant journal, checksum, recovery, and fault-injection gates pass.
- **Status meanings:** Planned = not started; In progress = active implementation/verification; Blocked = explicit external prerequisite; Done = all acceptance evidence recorded. Update this table at sprint start/end and whenever scope changes.

## Sprint log

| Date | Sprint | Update / evidence |
|---|---|---|
| 2026-11-25 | S1 | Current focus selected from open M2 acceptance gaps. Reader restore test is added and compiles; Go-to-page/Return and intent resolver behavior have JVM/full-build evidence. `adb devices -l` lists no connected device, so emulator lifecycle and real-provider handoff remain unverified. |
| 2026-11-25 | S1 | Fixed workspace instrumentation resolving Espresso 3.5.0 by declaring Espresso 3.7.0 directly; `dependencyInsight` confirms 3.7.0. All 11 workspace tests, all 28 connected database/PDF/workspace tests, and the 373-task local check pass on API 36. Initial restored-page composition, reconstructed SavedStateHandle position, and explicit draft-discard prompt are device-tested; Activity/process-death restoration and real provider URI-grant handoff remain open. |
| 2026-11-26 | S1 | Synthetic provider VIEW/SEND/SEND_MULTIPLE tests pass on `Medium_Phone` API 37, including temporary/persistable VIEW grant behavior, revocation/access-lost UI, and duplicate URI collapse. At that point, the full device gate passed 33 tests (app 5, database 11, PDF 6, workspace 11), and `scripts/check.ps1 --console=plain` passed 373 actionable tasks. Remaining S1 gaps: provider-backed process-death restoration and the persistable-retention-failure warning Toast. |
| 2026-11-26 | S1 | Confirmed the existing four `ExternalProviderGrantTest` cases pass on API 37, including no-grant access-lost UI. An in-process `am kill` attempt could not prove target-process death; `am force-stop` terminated the instrumentation run. Removed the unreliable test and kept process-death plus persistable-retention-failure Toast as explicit gaps; an external driver is required for the former. |
| 2026-11-26 | S1 | Re-ran all four `ExternalProviderGrantTest` cases successfully. The complete device gate passed 34 tests (app 5, database 12, PDF 6, workspace 11) on `Medium_Phone`, API 37; the local check passed all 373 actionable tasks. Access-lost UI is verified; provider process death and the persistable-retention-failure warning Toast remain open. |
| 2026-11-26 | S1 | Added a synthetic temporary-only-grant failure test that confirms no persisted permission is stored and the warning Toast emits its expected accessibility event. All 5 provider tests passed; the complete device gate passed 35 tests (app 6, database 12, PDF 6, workspace 11) on `Medium_Phone`, API 37. Provider-backed process-death restoration remains the only provider-grant gap. |
| 2026-11-26 | S1 | Added and ran `scripts/test-provider-process-death.ps1` twice on `Medium_Phone`, API 37. Both runs confirmed the original PID exited and the retained task restored provider-backed page 2 at 150% zoom in a new PID. The driver cleans persisted grants, provider access, the synthetic tab, and temporary UI dumps; S1 acceptance is complete and S2 is now active. |
| 2026-11-26 | S2 | Prioritized visible pages by descending viewport intersection, with stable tie/zero-visible JVM coverage. Added a connected regression for 12 sequential open/render/close cycles on one renderer. Full local verification passed (373 tasks); the device gate passed all 36 tests on `Medium_Phone`, API 37. Link-target restoration, broader inactive-renderer stress, native-handle/PSS measurements, and physical performance remain open. |
| 2026-11-27 | S2 | Kept useful in-flight page renders, skipped superseded work, and retained visible bitmaps across cache eviction. Both cache regressions passed in the 41-test API 37 device gate. Higher-resolution zoom and physical performance remain open. |
| 2026-11-27 | S2 | Added 2,400-pixel zoom refinement, detail cache reuse and fallback, and renderer cancellation handoff cleanup. The 44-test API 37 gate includes 12 queued document handoffs after cancellation. Tile-based refinement, 50-tab UI stress, and physical performance remain open. |
| 2026-11-27 | S2 | Switched through 50 real synthetic PDFs in the app and checked active-only fixture descriptors. Fixed the reader restart when an inactive tab closes. The 45-test API 37 gate includes closing and recreating the Activity with 48 tabs. Full-session process death and physical memory measurements remain open. |
| 2026-11-27 | S2 | Added a host-driven 50-tab process-death test. On API 37, the retained task reopened in a different app process with 48 surviving tabs in order and two independent saved reading positions. Physical memory measurements and high-zoom tiles remain open. |
| 2026-11-27 | S2 | Added visible-region tiles at 300% zoom. The 48-test API 37 gate verifies native crops, on-screen placement, pan updates, tile reuse, and stale-result cleanup. Physical frame timing, zoom latency, and memory measurements remain open. |
| 2026-11-28 | S2 | Added exact API 35+ GoTo destination coordinates and zoom to the PDF link model, allowed same-page targets, and applied target X/Y offsets in Compose. Focused PDF/workspace JVM suites pass; a real coordinate/same-page fixture and physical scroll verification remain open. |
