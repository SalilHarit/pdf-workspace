# GEMINI.md — Engineering Charter & Operational Guidance

## 1. Project Mission & Identity
**PDF Workspace** is an offline-first, personal, native Android application engineered to eliminate cognitive load, repeated work, latency, and paywalls when handling scattered PDF documents.

### Uncompromising Invariants
1. **Zero External Dependencies / Zero Telemetry**: Absolutely no ads, paywalls, mandatory account creation, or network telemetry transmissions.
2. **Stable Instance Identity**: A document UUID represents an app-managed logical document instance, preserved across moves. Content hashes (SHA-256) identify bytes, not user ownership.
3. **Durable Logical Workspaces**: Workspaces, open tabs, reading coordinates (normalized page index, zoom, anchor offsets), and uncommitted drafts survive process death and app restarts.
4. **Non-Destructive File Operations**: Two-phase journaled staging protocol. Source files are **never** deleted until destination commits are independently verified by checksum. Default conflict resolution is non-destructive ("Keep Both").
5. **Bounded Resource Concurrency**: Interactive rendering outranks background tasks (OCR, indexing). No synchronous filesystem crawling or database loading on the Main thread. Inactive tabs release native engine handles.
6. **16 KB Memory Page-Size Compliance**: All native code and NDK dependencies must support 16 KB ELF segment alignment (`-Wl,-z,max-page-size=16384`) per Android 15+ Google Play mandates.

---

## 2. Architecture & Module Boundaries

The project enforces Clean Architecture with Unidirectional Data Flow (UDF):

```
:app                    Application orchestrator, themes, launcher activity
:feature:workspace      UI Presentation (Compose), ViewModels, Tab Switcher, Reader Viewport
:core:model             Pure Kotlin immutable domain models, value classes, typed IDs
:core:database          Room SQLite database, DAOs, schema export, versioned migrations
:core:filesystem        Storage Access Framework (SAF) integration, Two-Phase Staging Protocol
:core:pdf               PDF Engine adapters (PdfRenderer / PDFium), tile rendering, synthetic fixtures
:core:jobs              WorkManager durable queues, journal recovery, cooperative cancellation
:core:observability     Local-only technical metrics, frame jank tracking, diagnostics export
```

### Dependency Hierarchy
- Feature modules depend only on `:core:model` and repository interfaces.
- Presentation layers receive immutable `UiState` and emit typed user events.
- Infrastructure APIs (`DocumentsContract`, `RoomDatabase`, native `.so` bridges) never leak into Composables.

---

## 3. Engineering & Coding Standards

### Kotlin & Coroutines
- **Immutability First**: Use `val`, `data class`, and immutable collections.
- **Typed IDs**: Use JvmInline value classes (e.g. `DocumentId(val value: UUID)`).
- **Structured Concurrency**: Explicit CoroutineDispatchers (`Dispatchers.IO`, `Dispatchers.Default`, `Dispatchers.Main.immediate`). No `GlobalScope` or unbounded thread creation.
- **Exception Boundary Discipline**: Catch expected I/O and SQLite exceptions at repository boundaries. Propagate `CancellationException` without swallowing.
- **Deterministic Resource Cleanup**: All `ParcelFileDescriptor`, `PdfRenderer`, `Cursor`, and streams must use `.use { ... }` or `try-finally`.

### Jetpack Compose UI/UX
- **Stateless Screens**: Route composables collect `StateFlow<UiState>` using `collectAsStateWithLifecycle()`; inner screens are stateless.
- **Touch Target Standard**: All interactive elements (buttons, checkboxes, tab close targets) must measure at least **48x48 dp**.
- **Progressive Disclosure**: Reading mode hides chrome automatically during continuous reading; taps restore top/bottom toolbars.
- **Accessibility**: Explicit `contentDescription` for all icon controls; support dynamic font scaling and TalkBack navigation. No color-only status indicators.

### Persistence & Storage Access Framework (SAF)
- **Direct Cursor Queries**: Avoid `DocumentFile.fromTreeUri().listFiles()` due to massive IPC overhead. Query `ContentResolver` directly using `DocumentsContract.buildChildDocumentsUriUsingTree()`.
- **Room Migrations**: All database schema changes require incremented version numbers, exported schema JSONs in `schemas/`, and automated migration tests. Never use `fallbackToDestructiveMigration()`.

---

## 4. Test Goals, Plans, and Action Protocols

Testing is structured into strict horizontal and vertical verification gates per `docs/05-testing.md`:

Before any implementation, test-authoring, or code-review work, first read and follow `docs/09-quality-review.md`. It defines the routine acceptance, correctness/failure/idempotency test audit, code/test review, and development/release evidence gates.

| Test Layer | Focus & Acceptance Target | Target Execution |
|---|---|---|
| **Fast Unit Tests** | Identity semantics, conflict resolution, frecency decay, state transitions | JVM (`testDebugUnitTest`) $\le 25\text{s}$ |
| **Fault-Injection / Regression** | Bit-rot corruption during staging, destination write crashes, zero lost files | JVM (`testDebugUnitTest`) |
| **Connected Integration** | Multi-page PDF rendering, Room transactions, handle cleanup, cold launch | On-Device (`connectedDebugAndroidTest`) |
| **Workflow & Navigation** | Intent coordination, breadcrumb ancestor jumping, multi-tab switching | JVM & Compose Unit Tests |

### Test Scenarios to Maintain (T01–T08)
- **T01**: Triage 10 similar PDFs with frozen review order and persistent shortlist.
- **T02**: Bulk move across folder roots with simulated crash at each journal phase; source remains safe.
- **T03**: Background tasks survive process kill; resume from last verified checkpoint.
- **T04**: 50 logical tabs open without OOM; inactive handles released.
- **T05**: Save failure / full disk leaves original file untouched and draft recoverable.
- **T06**: Search query jump with floating "Return to Page X" pill restoring exact anchor.

---

## 5. Verification Commands & CI Runbook

Always verify locally before committing:

```powershell
# 1. Environment Doctor
.\scripts\doctor.ps1

# 2. Local Full Verification Pipeline (Build + Unit Tests + Android Lint)
.\scripts\check.ps1

# 3. Connected Android Device Tests (Requires Emulator or Physical Device)
.\gradlew.bat :core:database:connectedDebugAndroidTest :core:pdf:connectedDebugAndroidTest
```

### Exit Gate Requirements for Every Change
1. Clean compilation across all 8 modules.
2. 100% unit and regression tests passing.
3. Android Lint reports zero errors.
4. `docs/STATUS.md` updated with empirical evidence and exact commands run.
5. Atomic Git commit with conventional message describing changes and rationale.

