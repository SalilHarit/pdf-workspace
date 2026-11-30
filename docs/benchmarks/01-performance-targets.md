# Quantitative Performance Targets, Latency Budgets, and Benchmarking Standards

This document formalizes the performance targets, Service Level Objectives (SLOs), memory budgets, and benchmarking protocols for **PDF Workspace**.

All metrics are defined for a standard physical mid-range baseline device (e.g. Pixel 7a / Snapdragon 7 Gen 1 or equivalent, 6–8 GB RAM, Android 14+), measured in release-like benchmark builds (`isMinifyEnabled = true`, R8 full mode).

---

## 1. Master Performance SLO Register

| Subsystem | Metric & Description | Target p50 | Target p95 | Target p99 | Strict Hard Ceiling | Measurement Tool |
|---|---|---|---|---|---|---|
| **App Startup** | **Cold Start TTID** (Time to Initial Display) | $\le 600\text{ ms}$ | $\le 1000\text{ ms}$ | $\le 1400\text{ ms}$ | $< 1800\text{ ms}$ | AndroidX Macrobenchmark / Perfetto |
| **App Startup** | **Cold Start TTFD** (Time to Fully Drawn) | $\le 800\text{ ms}$ | $\le 1200\text{ ms}$ | $\le 1800\text{ ms}$ | $< 2500\text{ ms}$ | `reportFullyDrawn()` / Trace |
| **App Startup** | **Warm / Hot Resume** | $\le 150\text{ ms}$ | $\le 250\text{ ms}$ | $\le 400\text{ ms}$ | $< 600\text{ ms}$ | Macrobenchmark |
| **Document Open** | **Ordinary PDF First Visible Page** (< 50 MB, text/vector) | $\le 250\text{ ms}$ | $\le 450\text{ ms}$ | $\le 750\text{ ms}$ | $< 1000\text{ ms}$ | Custom Trace (`open_first_page`) |
| **Document Open** | **Complex Scanned PDF First Page** (80–500 MB) | $\le 800\text{ ms}$ | $\le 1600\text{ ms}$ | $\le 2000\text{ ms}$ | $< 3000\text{ ms}$ | Custom Trace (`open_complex_page`) |
| **Viewport Scrolling** | **Frame Render Time (60 Hz budget: 16.67 ms)** | $\le 8\text{ ms}$ | $\le 14\text{ ms}$ | $\le 16.6\text{ ms}$ | $\le 16.67\text{ ms}$ | AndroidX JankStats |
| **Viewport Scrolling** | **Frame Render Time (90/120 Hz high refresh)** | $\le 6\text{ ms}$ | $\le 9\text{ ms}$ | $\le 11\text{ ms}$ | $\le 11.1\text{ ms}$ | AndroidX JankStats |
| **Viewport Scrolling** | **Jank Percentage** (Dropped frame ratio) | $< 0.2\%$ | $< 0.8\%$ | $< 1.5\%$ | $< 2.0\%$ | JankStats listener |
| **Interactive Zoom** | **Matrix Low-Res Feedback** (Pinch response) | $\le 12\text{ ms}$ | $\le 16\text{ ms}$ | $\le 24\text{ ms}$ | $\le 32\text{ ms}$ | Compose `graphicsLayer` frame rate |
| **Interactive Zoom** | **High-Res Tile Refinement** | $\le 100\text{ ms}$ | $\le 220\text{ ms}$ | $\le 350\text{ ms}$ | $< 500\text{ ms}$ | Custom Trace (`tile_refinement`) |
| **Tab Management** | **Tab Switch Latency** (Active $\rightarrow$ Inactive) | $\le 80\text{ ms}$ | $\le 150\text{ ms}$ | $\le 250\text{ ms}$ | $< 400\text{ ms}$ | Tab switch state collector |
| **Tab Management** | **Process Death State Restore** | $\le 300\text{ ms}$ | $\le 600\text{ ms}$ | $\le 900\text{ ms}$ | $< 1200\text{ ms}$ | Activity relaunch test harness |
| **SAF Explorer** | **Folder Directory Traversal** (100 files, direct cursor) | $\le 40\text{ ms}$ | $\le 80\text{ ms}$ | $\le 150\text{ ms}$ | $< 250\text{ ms}$ | DocumentsContract query trace |
| **SAF Explorer** | **Folder Directory Traversal** (1000 files, direct cursor) | $\le 180\text{ ms}$ | $\le 350\text{ ms}$ | $\le 600\text{ ms}$ | $< 1000\text{ ms}$ | DocumentsContract query trace |
| **Search Engine** | **SQLite FTS Typical Query** (Indexed library) | $\le 50\text{ ms}$ | $\le 180\text{ ms}$ | $\le 300\text{ ms}$ | $< 500\text{ ms}$ | Room DAO Benchmark |
| **Annotation** | **Input Stroke Feedback** | $\le 16\text{ ms}$ | $\le 32\text{ ms}$ | $\le 48\text{ ms}$ | $\le 50\text{ ms}$ | Pointer input event callback |
| **Save Pipeline** | **Staged PDF Write & Hash Check** (10 MB PDF) | $\le 150\text{ ms}$ | $\le 300\text{ ms}$ | $\le 500\text{ ms}$ | $< 800\text{ ms}$ | TwoPhaseStagingManager timer |

---

## 2. Memory Footprint and Allocation Budgets

Memory growth must be strictly bounded. Repeated document opens, rapid zooming, and high tab counts must **never** lead to monotonic heap creep or OOM.

```mermaid
flowchart TD
    subgraph TotalMemoryBudget ["Total App PSS Memory Ceiling (Midrange Device: 256 MiB Hard Limit)"]
        DALVIK["Dalvik / ART Managed Heap<br/>(Target: 40 - 70 MiB)"]
        NATIVE["Native Heap / Graphics<br/>(Target: 30 - 60 MiB)"]
        LRU_CACHE["Byte-Weighted LRU Bitmap Cache<br/>(Hard Capped: 32 - 128 MiB)"]
        CORE_METADATA["Room DB Cache & Staging Buffers<br/>(Target: 10 - 25 MiB)"]
    end
```

| Operating State | Target PSS (p50) | Max PSS (p95) | Strict PSS Ceiling | Invariant Enforcement |
|---|---|---|---|---|
| **Idle / App Launch** | $45\text{ MB}$ | $65\text{ MB}$ | $90\text{ MB}$ | No background scanning or proactive file loading. |
| **Reading Single Document** (Fit Width) | $75\text{ MB}$ | $110\text{ MB}$ | $150\text{ MB}$ | Tiles outside viewport + 1 lookahead page evicted. |
| **Heavy Zooming / Rapid Panning** (5.0x scale) | $110\text{ MB}$ | $145\text{ MB}$ | $180\text{ MB}$ | Sub-page tile subdivision; LRU drops low-resolution tiles. |
| **10 Open Tabs** (1 active, 9 suspended) | $90\text{ MB}$ | $130\text{ MB}$ | $175\text{ MB}$ | Inactive tabs release native `PdfRenderer` handles and bitmaps. |
| **50 Logical Tabs** (1 active, 49 suspended) | $105\text{ MB}$ | $150\text{ MB}$ | $190\text{ MB}$ | Strictly bounded: only active tab retains viewport bitmap. |
| **Continuous 100 Document Open Stress Test** | Zero Net Growth | Zero Net Growth | $+ 5\text{ MB}$ delta | Verified via memory dump before & after 100 opens. |

---

## 3. Viewport Render Pipeline Latency Breakdown

```
User Touch Event (Pinch / Pan)
       │
       ▼ (≤ 4 ms)
Matrix Gesture Transform on Compose Canvas
       │
       ▼ (≤ 16 ms total - Guaranteed 60/90/120 Hz frame budget)
Immediate Low-Res Frame Drawn
       │
       ├── Background Tile Worker Dispatched (Generation Token: N)
       │          │
       │          ▼ (≤ 15 ms)
       │   Visible Viewport Bounds & Scale Bucket Computed
       │          │
       │          ▼ (≤ 25 ms)
       │   Native Engine Render Tile (PdfRenderer / PDFium)
       │          │
       │          ▼ (≤ 10 ms)
       │   Write Bitmap to LRU Cache
       │          │
       ▼ (≤ 220 ms p95)
Refined High-Resolution Tile Blitted to Viewport
```

---

## 4. File I/O & Storage Access Framework (SAF) Budgets

| Operation | Baseline Target | Maximum Budget | Critical Invariant |
|---|---|---|---|
| **SAF Single Directory Listing** (500 items) | $\le 120\text{ ms}$ | $\le 300\text{ ms}$ | Uses `DocumentsContract` cursor; never `DocumentFile`. |
| **Single PDF Move (Local Provider, 20 MB)** | $\le 180\text{ ms}$ | $\le 450\text{ ms}$ | Staged write $\rightarrow$ SHA-256 match $\rightarrow$ Atomic rename $\rightarrow$ Source delete. |
| **Bulk 50-File Reorganization (100 MB total)** | $\le 1800\text{ ms}$ | $\le 3500\text{ ms}$ | Checkpointed in Room journal; progress updated per file. |
| **Checksum Verification Overhead** | $\ge 120\text{ MB/s}$ | Streaming pass | Hashing occurs concurrently with streaming; zero extra disk read. |

---

## 5. Battery, Thermal, and Background Execution Limits

1. **Background CPU Usage**:
   - When app is in background and no durable jobs are queued: **$0.0\%$ CPU utilization**.
   - No permanent foreground services without active user-initiated task.
2. **Thermal Backoff Strategy**:
   - Under `PowerManager.THERMAL_STATUS_SEVERE` or higher:
     - Pause background OCR / text indexing jobs.
     - Cap viewport rendering scale bucket to 1.5x.
     - Throttle tile worker concurrency from 4 to 1.
3. **Battery Saver Mode**:
   - Disable speculative lookahead page rendering.
   - Restrict background WorkManager tasks to `Constraints.Builder().setRequiresBatteryNotLow(true)`.

---

## 6. Automated Benchmarking Protocols & Commands

Performance regressions are caught in CI and local benchmarking runs using AndroidX Macrobenchmark:

```powershell
# 1. Run local startup & frame timing trace
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.codeforgelabs.pdfworkspace.benchmark.StartupBenchmark

# 2. Check dropped frame and JankStats metrics
adb shell dumpsys gfxinfo org.codeforgelabs.pdfworkspace framestats

# 3. Check process memory (PSS)
adb shell dumpsys meminfo org.codeforgelabs.pdfworkspace
```
