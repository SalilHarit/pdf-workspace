# Implementation plan
Work sequentially; each phase ends with runnable code, tests and updated STATUS.md. Do not attempt the entire backlog in one agent session.

| Phase | Deliverable | Exit gate |
|---|---|---|
| 0 | Toolchain, Gradle, CI, ADRs, storage/engine spikes, instrumentation baseline | Clean build and checks; device launch; capability matrix |
| 1 | SAF roots, metadata repository, explorer, stable identity, navigation persistence | Browse authorized folders offline; restore anchor; no startup scan |
| 2 | Render engine, viewport, cache, zoom, tabs, external intents, reading state | Open/scroll/zoom benchmark; process-death and tab tests |
| 3 | Recents/frecency, pins, previews, review sessions, search, selection basket | Ten-file review flow; cross-folder selection and search restoration |
| 4 | Durable job center, journal, bulk copy/move, destination creation, conflicts | Fault injection and partial success; source integrity verified |
| 5 | Annotation overlay/drafts, safe save, page operations and merge/split | Verified reopen and recovery; unsupported backend capabilities hidden |
| 6 | Exact duplicate discovery, content similarity, revision comparison, collections | Same-name/different-content and near-duplicate tests; no auto-delete |
| 7 | Metrics UI, diagnostics export, optimization and release hardening | Device measurements, privacy and release checklist |
| 8 | Optional OCR, reflow, compression, true redaction and content editing | Separate feasibility ADRs and verified support; no fake functionality |

Phase 0–4 constitute the initial usable viewer/explorer/organizer MVP. Job persistence primitives and observability begin in phase 0/1; full task UI comes later. Prioritize user value over infrastructure completeness. For each task, agent records requirement IDs, files/modules, acceptance tests, dependencies, risk, commands and evidence. Stop on failed integrity tests; do not proceed by disabling tests.
