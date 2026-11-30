# Product requirements
## Goal and users
Personal Android PDF workspace; no advertisements, mandatory account, network dependency or external telemetry. User has scattered PDFs, repeated reading and editing needs, and wants fast discovery and zero avoidable rework. General-purpose file manager features are secondary to PDF tasks.

## Evidence discipline
Requirements derive from the user's own scenarios and qualitative complaints discussed earlier (ads, lag, crashes, save ambiguity, lost position, clutter, duplication). No prevalence or competitor benchmark is asserted. Validate external claims before publishing market research; prior conversation citations are not a verified research dataset.

## Requirement register
| ID | Pain point / required outcome | Priority |
|---|---|---|
| R01 | Ads, paywalls, account prompts; all supported features offline and ad-free | P0 |
| R02 | Slow start, blank pages, scrolling/zoom lag; progressive viewport render | P0 |
| R03 | Large/scanned/complex PDFs crash or exhaust RAM; bounded memory and cancellable work | P0 |
| R04 | PDFs scattered across Downloads, Documents, messaging providers; unified authorized library and hierarchical explorer | P0 |
| R05 | Folder/search/sort/scroll lost on return; persist exact logical state | P0 |
| R06 | New external PDF replaces current; durable tabs, focus existing instance | P0 |
| R07 | Reading page, zoom, search or jump origin lost; restore independently | P0 |
| R08 | Interruptions restart workflows; durable jobs, checkpoints, drafts, decisions | P0 |
| R09 | Files selected across paths cannot be moved together; persistent selection basket | P1 |
| R10 | Repeated destination selection; create folder inline, recent/pinned destinations | P1 |
| R11 | Same filenames, different content; path, preview, metadata, content-aware conflicts | P1 |
| R12 | Forget which file opened among 10; stable review order, last inspected, explicit reviewed/shortlist | P1 |
| R13 | Repeatedly opening files to identify contents; lazy preview, extracted title/snippet | P1 |
| R14 | Duplicate downloads; exact hash detection independent of filename | P1 |
| R15 | Similar revisions, annotated variants and unrelated same-name files; comparison without deletion inference | P2 |
| R16 | Finding known text across files; local indexed text search, direct page jump | P1 |
| R17 | Repeated deep navigation; pinned/recent/frequent files and folders, open containing folder | P1 |
| R18 | Mobile reading awkward; fit width, margin crop, axis lock, accessible controls, logical page labels | P1 |
| R19 | Editing lag/lost annotations; separate overlay, draft journal, undo/redo, verified save | P2 |
| R20 | Unclear copies/overwrite/share; explicit Save/Save As/Save Copy and destination | P2 |
| R21 | Merge/split/rotate/extract/reorder/compress; background tasks and safe output | P2 |
| R22 | User cannot see progress/failures; task center, retry, partial success, cancellation | P1 |
| R23 | Cannot diagnose performance; local technical metrics and optional dev overlay | P0 instrumentation, P2 UI |
| R24 | No useful usage history; recent/frequent, active duration, reading coverage | P1 |
| R25 | Too much on screen; contextual commands, progressive disclosure, no permanent advanced toolbar | P0 |
| R26 | Scanned text unsearchable; optional local OCR and reflow | P3 |
| R27 | Unclear document provenance or stale versions; observed location/history and explicit revision relationships | P2 |
| R28 | Loss of privacy through history/index; private mode, clear controls, no outbound telemetry | P0 |
| R29 | Accidental destructive operations; confirmation, safe defaults and recoverable deletion where feasible | P0 |
| R30 | File changes outside app; stale URI/content detection and reconciliation | P1 |
| R31 | Repeated workflow effort; local task duration, repeated inspection and context recovery measures | P2 |

## Non-goals
Cloud sync, collaboration, general-purpose filesystem manager, AI chatbot, mandatory broad storage permission, custom PDF parser, automatic deletion based on similarity, full content editing in MVP. Digital signatures are not equivalent to handwritten signature annotations. True redaction must remove underlying content and is deferred until verified.
