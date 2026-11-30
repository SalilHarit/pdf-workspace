# Architecture decisions
| ADR | Status | Decision / tradeoff |
|---|---|---|
| 001 | Accepted | Android-first Kotlin/Compose rather than Flutter; direct platform control, lose cross-platform portability |
| 002 | Accepted | Local Room metadata, no backend; preserve actual files in providers |
| 003 | Pending spike | PDF backend and edit capabilities; framework vs PDFium, verify license and device API range |
| 004 | Accepted | SAF default; broad storage optional only after approval, provider restrictions explicit |
| 005 | Accepted | Stable instance UUID distinct from content hash; location mutable |
| 006 | Accepted | Durable logical workspace and suspended tabs; memory bounded |
| 007 | Accepted | Journaled operations with per-item reconciliation, not cross-provider atomicity |
| 008 | Accepted | Local metrics only; opt-in detailed traces and privacy controls |
| 009 | Pending | Exact SDK/JDK/AGP/Kotlin/Gradle versions, minimum Android, native ABIs; verify environment |
| 010 | Pending | Background execution strategy per Android version and workload; verify restrictions |
| 011 | Pending | Draft representation, save backend and recovery format after editing spike |

For each new ADR record date, context, options, decision, consequences, evidence, rollback/revisit trigger. Do not silently resolve pending decisions without tests or documented rationale.

## ADR-004 explorer implementation

2026-11-24 · Explore persists the read grant returned for the chosen SAF tree and stores its root UUID in Room. Browsing requires read access only. Write access can be revisited when file operations are implemented. Folder queries run on demand. Android saved state restores the active explorer location and scroll anchor when the task is recreated. The picker and process-death flow were verified on `Medium_Phone`. [Android SAF documentation](https://developer.android.com/training/data-storage/shared/documents-files)

## ADR-005 SAF document identity

2026-11-24 · For each browsed folder, Room matches PDFs by provider authority and opaque document ID. A document can have a separate access URI for each authorized tree while sharing one workspace UUID. A new provider ID creates a distinct instance. App-managed moves that change a provider ID will need to reconcile the destination with the existing UUID after the move commits. Filename and metadata similarity do not determine identity. [Android document ID contract](https://developer.android.com/reference/android/provider/DocumentsContract.Document#COLUMN_DOCUMENT_ID)

## ADR-003 first-page reader

2026-11-24 · Explore opens the Room location for the selected document and tree. The initial reader uses framework `PdfRenderer` with a read-only, seekable descriptor and one worker. The bitmap is capped at 1,600 pixels per edge. The activity saves the document and root IDs and regenerates the bitmap on task restoration. The renderer currently runs in the app process. The tile viewport, isolated rendering, and bounded staging for non-seekable providers remain follow-up work. [Android PdfRenderer contract](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer)

## ADR-003 continuous viewport

2026-11-24 · The reader holds one native renderer while a PDF is open. It serializes page rasterization, closes each page after use, and closes the document when the reading session ends. Compose requests the pages in the visible list. A 64 MiB byte-weighted cache retains recent rasters for that document. The oversized-page limit and mixed-page placeholder dimensions keep list layout and bitmap allocation bounded. Android task state stores the list position and the anchor page's aspect ratio. [Compose lazy lists](https://developer.android.com/develop/ui/compose/lists) · [Android LruCache](https://developer.android.com/reference/android/util/LruCache)

## Decision log (chronological)

Append decisions at the end in date order. Preserve existing records; revisit a decision by adding a dated follow-up rather than silently replacing it.

### 2026-11-25 — Warn when external PDF access is temporary

- **Context:** A shared content URI may be readable for the current session without a persistable read grant. The workspace can retain logical tab metadata, but cannot promise that the provider URI remains available after the temporary grant ends.
- **Options:** Show no warning; show the same warning for all incoming shares; or notify only for temporary read access and when retaining an advertised persistable grant fails.
- **Decision:** Notify only when the incoming intent has a read grant without the persistable flag, or when attempting to retain a persistable grant fails. Do not warn when there is no read grant or the intent advertises persistable access and no retention error occurs.
- **Consequences:** Users are told access may end with the app session; the app does not imply the external content has been copied or durably retained. Persistable grant retention remains conditional on both read and persistable flags.
- **Evidence:** `ExternalUriAccessPolicy` JVM tests cover temporary, persistable, and absent read-grant flags. Resolver/policy JVM tests and all 8 workspace connected tests passed on `Medium_Phone`; `scripts/check.ps1 --console=plain` passed with 323 actionable tasks.
- **Revisit trigger:** Device handoff tests show provider behaviors or user feedback require different warning timing, wording, or grant-lifetime handling.

### 2026-11-25 — Never overwrite an existing staged-move destination

- **Context:** The staging implementation previously deleted an existing destination before committing the staged copy. That contradicted the documented non-destructive default and could silently destroy user data.
- **Options:** Continue replacing destinations; compare bytes and treat same-content as completed; or reject any existing destination and let a higher layer resolve a Keep Both/explicit replacement decision.
- **Decision:** `safeMove` returns `DestinationConflict` without modifying either file when the destination exists. Commit uses no-replace moves; cross-filesystem fallback copies to a temporary file beside the destination, verifies its checksum, then promotes it without replacement. Recheck source checksum before deletion and report source cleanup failures instead of returning success.
- **Consequences:** File identity or equal content does not authorize replacement. The caller must choose a distinct destination or obtain explicit replacement intent. Failures preserve the source; staging/temp files are cleaned up.
- **Evidence:** JVM staging regression tests verify successful destination SHA-256, corruption and commit-failure source preservation, and repeated conflict retries preserve both source and existing destination. Room instrumentation tests verify repeated identical folder reconciliation preserves UUID/content version/page count and a single location. Filesystem JVM tests passed, all 11 database connected tests passed on `Medium_Phone`, and `scripts/check.ps1 --console=plain` passed (323 actionable tasks).
- **Revisit trigger:** A future explicit replace flow is added with a separately verified backup/recovery protocol and user confirmation.

### 2026-11-25 — Preserve both copies when post-commit verification detects change

- **Context:** A destination can change between commit and checksum verification. Deleting it after a mismatch could erase data written or changed by another actor, while deleting the source would violate the integrity gate.
- **Options:** Delete the mismatched destination; attempt automatic repair; or report the mismatch and retain both source and destination for recovery.
- **Decision:** Report `ChecksumMismatch` and preserve both copies. Inject file-operation behavior at the staging boundary so fallback and source-cleanup failures can be tested deterministically. Allocate staging files with unique temporary names to prevent same-millisecond operations from sharing a staging path.
- **Consequences:** A mismatch may leave an unverified destination that requires user/recovery handling, but neither copy is silently discarded. Tests can simulate cross-filesystem move rejection and source deletion failure without claiming physical-volume or provider behavior.
- **Evidence:** `gradlew.bat :core:filesystem:testDebugUnitTest --console=plain` passed all 8 staging regression cases and 4 SAF document tests, including fallback checksum verification, source retention on cleanup failure, and destination-change preservation.
- **Revisit trigger:** A durable journal/recovery flow defines how unverified destination artifacts are surfaced and reconciled; provider-backed integration tests may require a richer I/O boundary.

### 2026-11-25 — Treat concurrent destination claims as conflicts

- **Context:** Two operations can both observe an absent destination before either commits. A preflight existence check alone does not enforce Keep Both under concurrency.
- **Options:** Serialize all moves globally; add process-wide lock management; or rely on atomic no-replace destination commit and verify concurrent behavior.
- **Decision:** Preserve atomic no-replace commit semantics and classify a losing commit as `DestinationConflict`; do not serialize unrelated file operations. Keep deterministic race tests at the file-operation boundary.
- **Consequences:** Concurrent moves may both stage bytes, but only one can commit to the same destination; the losing source remains available for retry/renaming. Tests cover ten barrier-synchronized collisions and mutation of either side around commit.
- **Evidence:** `gradlew.bat :core:filesystem:testDebugUnitTest --console=plain` passed all 10 staging regression tests and 4 SAF tests, with zero failures/errors/skips.
- **Revisit trigger:** A real SAF provider demonstrates weaker no-replace semantics or a durable move scheduler requires per-document operation coalescing.

### 2026-11-25 — Re-verify committed destination during recovery

- **Context:** The job model mapped `COMMITTED` directly to source deletion and finalization. A phase label alone is insufficient evidence that the final destination still exists and matches the expected bytes after a crash.
- **Options:** Delete source based on the recorded phase; or verify the final destination before source cleanup and finalization.
- **Decision:** Map `COMMITTED` to `VERIFY_DESTINATION_THEN_DELETE_SOURCE_AND_FINALIZE`. Treat the enum as a proposed action only; no recovery executor or durable journal is implemented yet.
- **Consequences:** Future recovery code must independently inspect destination state and must not infer safe deletion solely from the stored phase. Documentation and progress now distinguish this mapping test from crash-recovery integration.
- **Evidence:** `:core:jobs:testDebugUnitTest` passed all 4 `JobStateTransitionTest` cases, including `testJournalPhaseRecoveryActionMapping`.
- **Revisit trigger:** A durable journal executor is implemented with source/staging/final inspection, failure handling, and restart tests.

### 2026-11-25 — Update AndroidX UI-test dependencies for current Android APIs

- **Context:** Compose instrumentation tests failed before executing assertions on Android API 36 and 37 because the workspace test runtime resolved an older Espresso version that reflectively called the removed `InputManager.getInstance()` method.
- **Options:** Skip Compose UI tests on current API images; add a workaround around Espresso input injection; or update the AndroidX test stack to the current stable releases.
- **Decision:** Pin Espresso 3.7.0, AndroidX Test runner/rules 1.7.0, and AndroidX JUnit 1.3.0. Espresso 3.7.0's official release notes explicitly replace reflective `InputManager.getInstance` with `getSystemService`.
- **Consequences:** UI tests use supported Android APIs without a project-side reflection workaround. Re-run instrumentation on API 36/37 and the supported CI API matrix.
- **Evidence:** [Official AndroidX Test release notes](https://developer.android.com/jetpack/androidx/releases/test) list stable versions and document the Espresso fix. The workspace module now declares Espresso 3.7.0 directly because its transitive graph otherwise selected 3.5.0. `dependencyInsight` confirms 3.7.0; all 10 workspace connected tests, including both Compose tests, pass on API 36.
- **Revisit trigger:** A supported Android API exposes a new AndroidX Test incompatibility or the release stack requires a newer stable test artifact.

### 2026-11-26 — Magnify PDF pages inside the reader viewport

- **Decision:** Scale page width and height together and expose horizontal panning when the page exceeds the viewport. Keep the existing bounded raster cache and use two-finger motion for pinch scaling.
- **Navigation:** Distinguish page requests from visible-page updates. Go and Return issue one request that the reader acknowledges after scrolling, including requests for page 1.
- **Remaining work:** Higher-resolution refinement at large zoom levels and release-mode frame timing on physical hardware.

### 2026-11-26 — Identify managed reader tabs by document UUID

- A managed tab carries the latest selected root for provider access. Its document UUID identifies both the tab and its reading position across overlapping grants.
- Restoring legacy tabs keeps the first tab's ID and order, prefers the active alias's location, and carries forward any unsaved-draft marker. External tabs use the received URI as their identity.

### 2026-11-26 — Resolve internal PDF links with the Android renderer

- On API 35 and newer, read embedded GoTo link bounds during the same worker session that renders the page. Cache normalized link regions with their raster. Earlier Android versions keep manual Go and Return. [Android PdfRenderer.Page reference](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer.Page#getGotoLinks())
- Offer page-to-page navigation through the rendered link area and its accessibility action. Record the tapped source page and current zoom in the existing return history, bounded to 32 origins. Exact destination coordinates, same-page anchors, and extension-enabled older Android releases remain open.
- Link coverage follows the native renderer. The API 37 fixture with a direct `/Dest` and `/Fit` produced no link. The GoTo action with an `/XYZ` destination exposed a tappable region. The inspected AOSP implementation checks for a GoTo action before reading its destination. [AOSP PDF link implementation](https://android.googlesource.com/platform/packages/providers/MediaProvider/+/27239ab16144f9a770c6566d40c720f8ae44577f/pdf/framework/libs/pdfClient/page.cc)

### 2026-11-27 — Keep useful viewport renders when scroll order changes

- Let the one running page render finish across viewport updates. Pick the next page from the latest visible order, and discard any unpublished bitmap whose page has left the viewport. Reader close, tab switches, and retry still cancel the document session.
- Keep rendered pages and embedded links together in the 64 MiB byte-weighted cache. The UI retains pages that are still visible if the cache evicts them. This bounds cache entries by bytes while visible pages and active native work contribute separately to process memory.

### 2026-11-27 — Refine zoom with two bounded raster sizes

- Use a 1,600-pixel maximum edge for the default raster and a 2,400-pixel maximum edge for detail. At 150% zoom or higher, wait for 150 ms without a zoom change before requesting detail. The current raster scales immediately and stays visible during refinement.
- Cache one raster per page and reuse the detailed version at either zoom tier. A failed detail render retains the standard raster or falls back to it. Native page dimensions determine layout in both tiers so rounding differences do not move the reader.
- Keep bitmap ownership in the renderer until the result returns from its worker. If cancellation interrupts that handoff, recycle the unpublished bitmap. Published bitmaps remain owned by their callers.

### 2026-11-27 — Render bounded viewport tiles at high zoom

- At 300% zoom and higher, draw detail over the existing page preview. Select up to six intersecting cells using scroll position and the fitted page bounds. Whole zoom levels determine the grid so small scale changes can reuse tiles.
- Use the existing serial PDF worker and an affine page-to-bitmap transform. Each tile has a maximum edge of 768 pixels and uses the same ownership rules as a full-page raster. [Android PdfRenderer.Page reference](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer.Page)
- Split the 64 MiB cache budget into 48 MiB for pages and 16 MiB for tiles. The reader loads missing previews first, discards unpublished tiles that leave the viewport, and keeps the preview visible wherever tile detail is pending or unavailable.
