# Project Roadmap, Milestones, and Issue Tracker

This document establishes the official project timeline, milestone deliverables, issue tracking register, and module ownership for **PDF Workspace**.

---

## 1. Project Timeline and Milestones

```mermaid
flowchart TD
    M0["Milestone 0: Bootstrap & Verified Toolchain<br/>(Phase 0 - DONE)"]
    M1["Milestone 1: SAF Explorer & Identity Persistence<br/>(Phase 1 - Target: Sprint 1-2)"]
    M2["Milestone 2: High-Performance Viewport & Multi-Tab<br/>(Phase 2 - Target: Sprint 3-4)"]
    M3["Milestone 3: Review Triage & Cross-Folder Selection<br/>(Phase 3 - Target: Sprint 5)"]
    M4["Milestone 4: Journaled File Organization & Conflicts<br/>(Phase 4 - Target: Sprint 6)"]
    M5["Milestone 5: Annotation Overlays & Safe Save Pipeline<br/>(Phase 5 - Target: Sprint 7-8)"]
    M6["Milestone 6: Content Similarity & Revision Compare<br/>(Phase 6 - Target: Sprint 9)"]
    M7["Milestone 7: Observability & Release Hardening<br/>(Phase 7 - Target: Sprint 10)"]

    M0 --> M1
    M1 --> M2
    M2 --> M3
    M3 --> M4
    M4 --> M5
    M5 --> M6
    M6 --> M7
```

| Milestone | Target Deliverable | Exit Criteria |
|---|---|---|
| **M0** (Done) | Scaffolding, 8 Modules, Gradle 8.13, Room v1, Connected Tests | `check.ps1` clean; cold launch verified; Room & spike tests green. |
| **M1** | SAF Explorer, Breadcrumbs, Root Permission Grants, Room Metadata | Browse authorized folders offline; restore scroll anchor; no startup crawl. |
| **M2** | Continuous Viewport, Matrix Gestures, Tile LRU Cache, Multi-Tab | 60 FPS viewport scrolling; process-death tab restoration; bounded PSS. |
| **M3** | 10-File Review Flow, Selection Basket, Pinned & Recent Frecency | Triage 10 similar files without state loss; persistent cross-folder basket. |
| **M4** | WorkManager Durable Jobs, Two-Phase Staging, Conflict Naming | Fault injection passes; zero lost source files during move/copy. |
| **M5** | Compose Annotation Canvas, Draft Journal, Verified Save / Save As | Unsaved draft recovery after crash; verified non-zero output save. |
| **M6** | Exact SHA-256 Duplication, Text MinHash Comparison, Revisions | Duplicate detection independent of name; non-destructive comparison. |
| **M7** | Diagnostics Export, Memory/Jank Benchmarks, Release Hardening | Startup $\le 1\text{s}$, cold render $\le 500\text{ms}$; TalkBack & 48dp compliance. |

---

## 2. Issue Tracker & Component Ownership

| Issue ID | Component | Title & Acceptance Criteria | Priority | Effort | Risk |
|---|---|---|---|---|---|
| **ISSUE-001** | `:core:filesystem` | **Direct DocumentsContract Cursor Traversal**: Implement optimized SAF folder listing without `DocumentFile` IPC overhead. Query only essential projection columns. | **P0** | 3 days | Medium |
| **ISSUE-002** | `:core:database` | **SAF Root & Folder Entity Schema**: Add `RootEntity` and `FolderEntity` to Room database with version 2 migration and transactional DAOs. | **P0** | 2 days | Low |
| **ISSUE-003** | `:feature:workspace` | **Hierarchical Folder Explorer Screen**: Compose list/grid view with breadcrumb navigation, search bar, sort options, and empty/error states. | **P0** | 4 days | Low |
| **ISSUE-004** | `:feature:workspace` | **Explorer State Restoration**: Restore exact folder path, scroll item index, and pixel offset upon returning from reader or process death. | **P0** | 2 days | Medium |
| **ISSUE-005** | `:core:pdf` | **Viewport Tile Engine**: Two-stage rendering (immediate matrix scaling + background tile refinement) with byte-weighted LRU cache (32–128 MiB). | **P0** | 5 days | High |
| **ISSUE-006** | `:feature:workspace` | **Continuous Reader Viewport**: Compose vertical/horizontal continuous scroll with pinch-to-zoom (0.5x–5.0x) and double-tap zoom toggle. | **P0** | 4 days | Medium |
| **ISSUE-007** | `:feature:workspace` | **Multi-Tab Workspace Switcher**: Horizontal tab strip with visual thumbnails, close prompt for unsaved edits, and background tab suspension. | **P0** | 3 days | Medium |
| **ISSUE-008** | `:feature:workspace` | **Central Intent Coordinator**: Handle `ACTION_VIEW` and `ACTION_SEND`. Single-instance detection to focus existing tab or open new tab. | **P0** | 2 days | Low |
| **ISSUE-009** | `:feature:workspace` | **Internal Link & Jump Navigation**: Store jump history stack; render floating "Return to Page X" pill after internal link navigation. | **P1** | 2 days | Low |
| **ISSUE-010** | `:core:model` | **Persistent Selection Basket**: Store selected document IDs across folder boundaries in Room database. Clear upon explicit user action. | **P1** | 2 days | Low |
| **ISSUE-011** | `:feature:workspace` | **Ten-File Review Mode (Scenario T01)**: Frozen review list, swipe navigation, "Mark Reviewed" vs. "Shortlist" status persistence. | **P1** | 3 days | Medium |
| **ISSUE-012** | `:core:jobs` | **WorkManager Durable Job Center**: Enqueue bulk move/copy jobs with progress notifications, pause, resume, and cooperative cancellation. | **P1** | 4 days | High |
| **ISSUE-013** | `:core:filesystem` | **Two-Phase Staging Protocol**: Implement staging, SHA-256 verification, destination commit, and guarded source deletion. | **P0** | 3 days | High |
| **ISSUE-014** | `:core:model` | **Content-Aware Conflict Resolution**: Dialog offering "Keep Both" (auto-numbering), "Replace", "Skip", and "Compare". Default to Keep Both. | **P1** | 2 days | Low |
| **ISSUE-015** | `:core:pdf` | **Annotation Overlay Canvas**: Freehand pen, highlighter, and note overlay with undo/redo stack and draft command journaling. | **P2** | 5 days | Medium |
| **ISSUE-016** | `:core:pdf` | **Verified Staged Save Pipeline**: Stream PDF with baked annotations to staging file; verify non-zero bytes before destination commit. | **P1** | 3 days | High |
| **ISSUE-017** | `:core:database` | **Extracted Text FTS SQLite Index**: Full-text search table with snippet extraction and direct page jump coordinates. | **P1** | 4 days | Medium |
| **ISSUE-018** | `:core:pdf` | **Exact Hash Duplicate Detection (R14)**: Streamed SHA-256 calculation to flag identical content across different folder paths. | **P1** | 2 days | Low |
| **ISSUE-019** | `:core:pdf` | **16 KB ELF Alignment Native Spike (ADR-003)**: Compile native PDFium library with NDK r28+ enforcing 16 KB ELF alignment. | **P2** | 5 days | High |
| **ISSUE-020** | `:core:observability` | **Local Technical Metrics & Diagnostics**: Track startup time, frame jank percentage, PSS memory, and cache hit ratio. Zero network transmission. | **P1** | 3 days | Low |
| **ISSUE-021** | `:feature:workspace` | **Accessibility & TalkBack Hardening**: Ensure 48dp minimum touch targets, semantic content descriptions, and keyboard navigation. | **P0** | 3 days | Medium |

