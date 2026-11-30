# Workflow and goal alignment scores
Baseline: 2026-11-25

This scorecard evaluates how current action options support the core workflows and how those workflows advance the product goals. Scores are evidence-based planning estimates, not user-study results.

## Scoring

- **Workflow-action alignment** — do the controls expose one clear, accessible path for completing the workflow with low rework?
- **Workflow-to-goal alignment** — does completing the workflow advance the mission's privacy, latency, integrity, cognitive-load, and repeat-work goals?
- **Scale** — 0 = absent/conflicting, 25 = conceptual only, 50 = partial implementation, 75 = mostly complete, 100 = verified end-to-end.

## Milestone scorecard

| Milestone | Stage | Status | Workflow-action alignment | Workflow-to-goal alignment | Weighted need | Evidence / main mismatch |
|---|---|---|---:|---:|---|---|
| M0 Bootstrap | Phase 0 | Done | 90 | 85 | P0 | Toolchain and device lane support future safe delivery; CI/release automation still needs hardening |
| M1 SAF Explorer | Phase 1 | Done | 85 | 88 | P0 | Actions support browse, restore, root recovery, filter, and sort; 10k/physical performance evidence is missing |
| M2 Reader | Phase 2 | Partial | 84 | 87 | P0 | Open, render, back, errors, zoom, per-tab page state, external URI routing, and a restorable tab strip exist; end-to-end process-death, jump, cache, and benchmarks remain |
| M3 Review and recents | Phase 3 | Not started | 15 | 55 | P1 | Models/test patterns exist, but no persistent basket, shortlist, recents, or ten-file frozen review workflow |
| M4 Organization | Phase 4 | Partial design/primitives | 25 | 72 | P0 for integrity | No-overwrite staging, checksum verification/recheck, conflict behavior and idempotent metadata reconciliation are tested; destination planning, durable jobs, recovery UI, partial retry, and guarded SAF commit are not end-to-end |
| M5 Annotation/save | Phase 5 | Not started | 0 | 35 | P2 | No annotation or save workflow, so goal alignment is theoretical rather than delivered |
| M6 Similarity | Phase 6 | Not started | 0 | 45 | P1 | SHA-256 and candidate planning exist conceptually; no user-visible safe compare/detect workflow |
| M7 Release | Phase 7 | Partial | 35 | 65 | P0/P1 | Checks and lint are running, but task-center and physical metrics/accessibility/privacy evidence are incomplete |
| M8 Optional capabilities | Phase 8 | Not started | 0 | 20 | P3 | OCR/redaction areas must remain hidden until verified; not required for MVP goal proof |

## Core workflow alignment

| Workflow | Action alignment | Goal alignment | Product outcome | Key gap |
|---|---:|---:|---|---|
| Find one of ten similar PDFs | 25 | 62 | R11–R13, R25, R31 | No shortlist, frozen order, preview, or persistent review state |
| Browse and return to a folder | 88 | 90 | R04, R05, R30 | Excellent root/folder state; physical large-folder and stale-location coverage remain |
| Open and read a PDF | 72 | 85 | R02, R03, R07, R18 | Rendering and restoration exist; full viewport cache, exact anchor, tab switch, and device benchmark remain |
| Open PDF from another app | 68 | 79 | R06, R08, R28 | Android VIEW/SEND/SEND_MULTIPLE routing accepts ClipData and EXTRA_STREAM; synthetic-provider grant lifecycle and process-death restoration are verified, while broader real-provider compatibility remains |
| Organize across folders | 18 | 70 | R09–R11, R29 | Safe local staging prevents destination overwrite and preserves source integrity; basket, SAF destination UI, job progress, and retry are not integrated |
| Resume interrupted work | 30 | 78 | R08, R22, R29 | Explore/reader and journal primitives exist; jobs/drafts/task center are incomplete |
| Save/edit with confidence | 0 | 25 | R19, R20, R29 | No annotation save workflow or verified destination/reopen flow |
| Diagnose or inspect activity | 20 | 60 | R22, R23 | Metrics are local/planned; task and diagnostics UI are not implemented |
| Private and low-friction use | 70 | 92 | R01, R28, R25 | Offline architecture and no account/telemetry design align well; private controls and network audit remain |

## Goal alignment by mission

| Goal | Evidence-backed score | Reason | Next increase |
|---|---:|---|---|
| Eliminate latency/repeated work | 58 | Explore restoration and direct reader opening reduce rework, but review/search/tabs/jobs remain missing | Complete viewport, search, recents, and exact reader restoration |
| Preserve document integrity | 75 | Stable document IDs, no-overwrite staging, checksum verification, and repeated reconciliation evidence are in place; provider-level journaled moves and crash recovery remain unverified | Complete T02 and T05 before destructive actions are exposed |
| Keep user in control/privacy | 82 | Offline-first, stable IDs, no account, and explicit permission model align strongly | Private mode, clear history/index, network/log audit |
| Minimize cognitive load | 68 | Flat Explore UI and contextual recovery states reduce complexity | Add contextual review/organizer/task states; avoid permanent advanced controls |
| Durable logical workspaces | 66 | Explore, per-document reader position, and tab metadata restore; selection, review, jump, draft, and job persistence remain | Verify whole Activity recreation and add durable selection/review/task state |

## Alignment findings

### Strongest alignment

- Explore matches the goal of fast, offline document discovery and restores useful navigation context.
- Stable document UUID/location identity prevents filename and content-hash collisions in discovered PDF instances.
- Reader error states and bounded native resources align with integrity and crash prevention.
- Default `Keep Both` policy and two-phase staging regressions strongly favor non-destructive behavior.

### Highest-mismatch actions

1. Roadmap review and organizer workflows promise outcomes that are not yet represented as visible user controls.
2. Tab and external-intent logic are only partially wired: adding tabs as UI without durable process state would create rework.
3. Annotation/save controls would create false confidence until the backend and verified staged-save pipeline are complete.
4. Metrics and task-center UI could increase screen clutter and should remain contextual or opt-in.

## Stage gates before score increases

- **M2:** process-death page/zoom test, external intent test, tab persistence test, and physical frame evidence.
- **M3:** T01 review test, basket restoration, search/result anchor, and deleted-item behavior.
- **M4:** T02 interruption at every journal phase, source checksum preservation, partial success and failed-item retry.
- **M5:** T05 save crash/full-disk tests and explicit destination verification.
- **M6:** duplicate-name/different-byte and near-duplicate uncertainty tests with no automatic deletion.
- **M7:** release startup/reader/PSS measurements, accessibility audit, and privacy review.
