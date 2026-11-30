# Technical Audit: Naive Implementations, Design Grounding, and Inventive Coverage

This document audits the codebase, data contracts, and architectural decisions to identify naive assumptions, performance bottlenecks, and inventive coverage areas, providing grounded best-practice mitigations.

---

## 1. Storage Access Framework (SAF) vs. Direct Filesystem

### The Naive Pattern
- **Problem**: Treating SAF content URIs like standard POSIX `java.io.File` paths or relying on AndroidX `DocumentFile`.
- **Root Cause & IPC Overhead**: `DocumentFile.fromTreeUri().listFiles()` performs an IPC call to the system `DocumentsProvider` for every single file and folder. For a directory with 500 PDFs, this generates hundreds of synchronous binder IPC transactions, taking 3–8 seconds and causing severe UI freezes or ANRs.
- **Grounded Best Practice**:
  1. **Direct `DocumentsContract` Cursor Queries**: Bypass `DocumentFile`. Query `ContentResolver` directly using `DocumentsContract.buildChildDocumentsUriUsingTree()` with a minimal projection:
     ```kotlin
     val projection = arrayOf(
         DocumentsContract.Document.COLUMN_DOCUMENT_ID,
         DocumentsContract.Document.COLUMN_DISPLAY_NAME,
         DocumentsContract.Document.COLUMN_MIME_TYPE,
         DocumentsContract.Document.COLUMN_SIZE,
         DocumentsContract.Document.COLUMN_LAST_MODIFIED
     )
     ```
  2. **Direct Sub-URI Construction**: Avoid crawling trees to find files. Reconstruct child URIs directly via `DocumentsContract.buildDocumentUriUsingTree(rootTreeUri, documentId)`.
  3. **Strict Dispatcher Offloading**: All SAF queries, file descriptor openings, and streaming must execute on `Dispatchers.IO` with bounded channel buffers.

---

## 2. PDF Rendering Engine: Framework `PdfRenderer` vs. Native PDFium & 16 KB Page Alignment

### The Naive Pattern
- **Problem**: Assuming Android's built-in `PdfRenderer` is sufficient for a complete PDF workspace.
- **Observed Constraints**:
  - Framework `android.graphics.pdf.PdfRenderer` (pre-API 35) can render pages to bitmaps, but **cannot extract text**, **cannot parse bookmarks**, **cannot search text**, and **cannot write/save annotations**.
  - Direct write support only exists in Android 15+ (API 35+) extensions; pre-API 35 devices require an external native engine (such as PDFium) for text extraction and editing.
- **16 KB Memory Page Size Mandate**:
  - Google Play mandates 16 KB page alignment for all apps targeting Android 15 (API 35)+ on 64-bit architectures.
  - Naive inclusion of prebuilt 32/64-bit native `.so` binaries compiled with 4 KB ELF alignment crashes on 16 KB kernels (such as Pixel 8/9 on Android 15 QPR1+).
- **Grounded Best Practice**:
  1. **Dual-Tier Adapter Architecture (`PdfEngineAdapter`)**:
     - *Tier 1 (MVP/Viewer)*: Framework `PdfRenderer` for fast, zero-footprint page viewing.
     - *Tier 2 (Text/Edit Spike)*: Native engine with explicit 16 KB ELF segment alignment (`-Wl,-z,max-page-size=16384`) compiled with NDK r28+.
  2. **Dynamic Page-Size Queries**: Eliminate all hardcoded `4096` constants. Native bridges must use `sysconf(_SC_PAGESIZE)` or `getpagesize()`.
  3. **Deterministic Memory & Handle Management**: `PdfRenderer.Page` and `PdfRenderer` instances must be strictly closed when tabs are suspended.

---

## 3. Viewport Memory Management & Rendering Latency

### The Naive Pattern
- **Problem**: Allocating full-resolution uncompressed bitmaps for every page or keeping bitmaps for all background tabs in memory.
- **Memory Math**: An uncompressed $2000 \times 3000$ ARGB_8888 bitmap consumes $\approx 24\text{ MB}$ of RAM. Holding 5 pages in memory per tab across 10 tabs requires $> 1.2\text{ GB}$ of RAM, leading directly to `OutOfMemoryError` (OOM).
- **Grounded Best Practice**:
  1. **Two-Stage Gesture Transform**:
     - *Stage 1 (Immediate)*: On pinch/pan, transform the existing low-resolution page bitmap using a hardware-accelerated Compose `graphicsLayer` matrix (latency $\le 16\text{ ms}$).
     - *Stage 2 (Refinement)*: As gesture settles, dispatch a background coroutine to render only the visible clipped viewport tile at the target scale bucket.
  2. **Byte-Weighted LRU Cache**:
     - Cap memory strictly between 32 MiB and 128 MiB based on `ActivityManager.memoryClass`.
     - Key: `(DocumentId, ContentVersion, PageIndex, ScaleBucket, TileBounds)`.
     - Generation token checks reject outdated tiles if the user rapidly scrolled past.

---

## 4. Multi-Tab Durability vs. Process Death

### The Naive Pattern
- **Problem**: Storing open tabs and reader positions only in memory (ViewModel state or Activity fields).
- **Failure Mode**: When the user switches to a messaging app or camera, Android kills the background process. Upon return, all tabs, uncommitted selections, and reading positions are lost.
- **Grounded Best Practice**:
  1. **Room-Backed Logical Workspaces**:
     - Workspaces and Tab states are persisted to Room SQLite immediately on change.
     - Viewport state (`ReaderState`: page index, zoom factor, normalized anchor offsets `anchorX`, `anchorY`) is written to Room on scroll pause (debounced 300 ms).
  2. **SavedStateHandle for Ephemeral Transient State**:
     - Active search query strings and UI sheet states are preserved in `SavedStateHandle`.
  3. **Zero Native Leaks on Suspension**: Inactive tabs release file descriptors and renderers, restoring them on demand from the persisted URI.

---

## 5. Non-Destructive File Consistency (R29 & Invariant 19)

### The Naive Pattern
- **Problem**: Streaming directly into a destination file, or deleting the source file as soon as the output stream closes.
- **Failure Mode**: If storage runs full at 95% or the app is killed mid-transfer, the destination is left truncated and corrupted while the original is lost.
- **Grounded Best Practice (Two-Phase Staging Protocol)**:
  1. **Phase 1 (Staging & Verification)**: Stream to an isolated temporary staging file. Compute SHA-256 during streaming. Verify hash against source.
  2. **Phase 2 (Destination Commit)**: Move or atomic-rename staged file into destination directory. Confirm destination existence and size.
  3. **Phase 3 (Guarded Source Cleanup)**: Source file is deleted **only and exclusively after** the destination file commit is verified. If anything fails, source remains untouched.

