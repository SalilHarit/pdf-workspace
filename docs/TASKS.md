# Task tracker
Baseline: 2026-11-25

This file tracks implementation tasks, acceptance evidence, and the next roadmap slice. It complements [06-roadmap.md](06-roadmap.md) and [timeline-and-issue-tracker.md](roadmap/timeline-and-issue-tracker.md).

Sprint sequencing and the current focus are tracked in [SPRINT-ROADMAP.md](SPRINT-ROADMAP.md).

## Status legend

- **Done** — implemented and verified by the recorded check or device test.
- **In progress** — code exists but the milestone exit gate is not complete.
- **Blocked** — cannot proceed without external evidence or a required prerequisite.
- **Not started** — no implementation slice exists.

## Active milestone

**Milestone M2 — PDF Reader and Multi-Tab Foundation**

**Current sprint focus: S2 — Viewport, cache, and Explorer performance.** S1 lifecycle acceptance is complete. Continue Phase 2 with cache correctness and renderer performance evidence. See [Sprint S2 acceptance](SPRINT-ROADMAP.md#current-sprint-focus).

| Task | Status | Acceptance target | Evidence / remaining work |
|---|---|---|---|
| Framework PDF opening and page 1 rendering | Done | SAF location opens; malformed, missing, password, and provider failures are classified | JVM and connected PDF tests passed; synthetic PDF verified on Medium_Phone; 12 sequential open/render/close sessions remain usable |
| Continuous LazyColumn page viewport | Done (first slice) | Nearby pages render progressively and failed pages remain recoverable | Page viewport implemented; full tile/cache benchmark remains |
| Bounded raster rendering | Done | Edge limit prevents oversized native allocations | 1,600-pixel edge limit covered by PDF tests |
| Page/zoom state restoration | Done (lifecycle verified) | Exact page and zoom restore after process death | Managed PDFs and a synthetic-provider URI restore page 2/150% after confirmed process termination on API 37; the host test passed twice |
| Per-tab page/zoom state | Done (state and process restoration) | Switching documents restores each tab's independent reading position | ReaderPositionStore persists per document/URI; managed tabs and one provider-backed tab restore through Recents; 50 live renderer/PSS pressure remains |
| Fifty-tab state pressure test | Done (logical state) | Preserve identity/order and one active tab across saved-state round trip | Connected test passed on Medium_Phone; native renderer/PSS pressure test still required |
| Pinch and double-tap zoom | In progress | 0.5x–5x bounded zoom with accessible controls | Implemented; gesture/device verification remains |
| Internal jump/history | In progress | Jump origin restores in one action | ISSUE-009. The embedded GoTo fixture passes Activity recreation and process-death checks on API 37. Exact destinations and additional link formats remain. |
| External intent coordinator | Done (synthetic-provider verified) | VIEW/SEND/SEND_MULTIPLE focuses the correct logical instance and preserves readable access across process death where persistable grants are available | ISSUE-008; resolver/device tests cover ClipData/EXTRA_STREAM, deduplication, temporary/persistable grants, revocation, access-lost UI, retention warning, Activity recreation, and provider-backed page/zoom process restoration; broader real-provider compatibility remains |
| Persistent multi-tab switcher | In progress | Tab order, active tab, suspended handles, and draft protection survive lifecycle | Horizontal tab strip and Bundle state are implemented; emulator verifies 50 logical tabs, malformed-state filtering, one active tab, draft-marker restoration, Activity recreation, and managed/provider process restore; live-renderer/PSS stress remains |
| Tile cache and refinement | In progress (priority first slice) | Byte-weighted cache, stale-result cancellation, priority ordering | 64 MiB bitmap cache and `collectLatest` cancellation exist; visible pages now render largest viewport intersection first, with stable-tie/zero-visible JVM tests. Physical frame/P95/PSS benchmark remains |
| Physical scroll/zoom benchmarks | Blocked | Report 60 Hz frame distribution and P95 latency on a named device | Requires release build and physical device |

## Roadmap task board

| Phase | Task IDs | Status | Next action |
|---|---|---|---|
| 0 — Bootstrap | Environment, Gradle, modules, CI, ADRs | Done | Maintain pinned toolchain and remove environment assumptions |
| 1 — SAF Explorer | ISSUE-001 to ISSUE-004 | Done / evidence complete | Add physical startup and 10k-file benchmarks |
| 2 — Reader | ISSUE-005 to ISSUE-009 | In progress | Complete reading restoration, intent routing, tabs, and cache |
| 3 — Recents/review | ISSUE-010, ISSUE-011, ISSUE-017, recents/frecency | Not started | Implement persistent basket and frozen review session |
| 4 — Organization | ISSUE-012 to ISSUE-014 | Partly modeled | Add provider-backed destination staging with journal interruption/recovery tests, then durable WorkManager jobs and conflict/partial-success UI |
| 5 — Annotations/save | ISSUE-015 to ISSUE-016 | Not started | Spike backend capability before presenting annotation controls |
| 6 — Similarity | ISSUE-018 and revision/search work | Not started | Implement exact SHA-256 before semantic similarity |
| 7 — Observability/release | ISSUE-020, ISSUE-021 | Not started | Add measurements, privacy review, and accessibility pass |
| 8 — Optional advanced features | OCR, reflow, compression, redaction | Not started / not committed | Separate feasibility ADRs; expose only verified capabilities |

## Next vertical slice

**S2 acceptance: viewport, cache, and Explorer performance**

1. Refine byte-weighted viewport caching, stale-render cancellation/priority, and renderer lifecycle handling.
2. Verify real PDF internal-link targets and jump-origin restoration across process recreation.
3. Stress repeated open/close and inactive renderers; record handle and memory behavior.
4. Measure startup, large-root SAF browsing, scroll/zoom frames, P95 latency, and PSS on named physical hardware using a release-like build.
5. Run `scripts/check.ps1` and `scripts/test-device.ps1`; record exact device/API and results in [STATUS.md](STATUS.md) and [QA.md](QA.md).

## Definition of done for each task

- Acceptance criteria reference requirement IDs and milestone exit gate.
- Unit or instrumentation coverage exists for normal and failure paths.
- State survives the relevant process lifecycle.
- Main-thread I/O and native handle ownership are reviewed.
- Accessibility and 48dp touch targets are preserved where practical.
- `scripts/check.ps1` passes or the exact blocker is recorded.
- STATUS evidence and any contract/schema change are updated.
