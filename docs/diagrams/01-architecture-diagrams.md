# System Architecture Diagrams

This document formalizes the technical and architectural invariants of **PDF Workspace** using Mermaid diagrams.

---

## 1. Module Boundaries and Dependency Graph

The project follows a modular Android architecture with clean separation of concerns. Feature modules never depend directly on infrastructure implementations; domain boundaries are strictly respected.

```mermaid
flowchart TD
    subgraph AppLayer [":app Application Module"]
        APP[":app<br/>(Application, MainActivity, Theme, NavHost)"]
    end

    subgraph FeatureLayer [Feature Modules]
        FEAT_WS[":feature:workspace<br/>(Tabs, Reader, Explorer, Review, Compare)"]
    end

    subgraph CoreLayer [Core Domain & Infrastructure Modules]
        CORE_MODEL[":core:model<br/>(DocumentId, Types, Immutable Domain States)"]
        CORE_DB[":core:database<br/>(Room, Entities, DAOs, Migrations)"]
        CORE_FS[":core:filesystem<br/>(SAF Tree, ContentResolver, Staging)"]
        CORE_PDF[":core:pdf<br/>(Engine Adapter, Tile Rendering, Text Extraction)"]
        CORE_JOBS[":core:jobs<br/>(WorkManager, Durable Queue, Journal, Recovery)"]
        CORE_OBS[":core:observability<br/>(Bounded Metrics, Latency Tracing, Diagnostics)"]
    end

    APP --> FEAT_WS
    APP --> CORE_MODEL
    APP --> CORE_DB
    APP --> CORE_FS
    APP --> CORE_PDF
    APP --> CORE_JOBS
    APP --> CORE_OBS

    FEAT_WS --> CORE_MODEL
    FEAT_WS --> CORE_DB

    CORE_DB --> CORE_MODEL
    CORE_FS --> CORE_MODEL
    CORE_PDF --> CORE_MODEL
    CORE_JOBS --> CORE_MODEL
    CORE_OBS --> CORE_MODEL
```

---

## 2. Layered Clean Architecture & Unidirectional Data Flow

Each feature enforces unidirectional data flow (UDF). Composables are stateless viewers consuming immutable `UiState` and emitting typed user events. Infrastructure APIs (SAF, SQLite, Native PDF engines) are isolated behind suspendable repositories.

```mermaid
flowchart LR
    subgraph UI ["Presentation Layer (Jetpack Compose)"]
        SCREEN["Screen Composable<br/>(Stateless, renders UiState)"]
        VM["ViewModel<br/>(StateFlow&lt;UiState&gt;, handles Events)"]
    end

    subgraph Domain ["Domain Layer (Coroutines / Pure Kotlin)"]
        USECASE["Use Cases & Coordinators<br/>(IntentCoordinator, OrganizeUseCase)"]
    end

    subgraph Data ["Data & Infrastructure Layer"]
        REPO_DOC["DocumentRepository"]
        REPO_FS["FileRepository (SAF)"]
        REPO_PDF["PdfRenderRepository"]
        REPO_JOB["JobQueueRepository"]
        ROOM_DB["(Room Database / SQLite)"]
        SAF_PRV["(Android DocumentsProvider / SAF)"]
        PDF_ENG["(PdfRenderer / PDFium Engine)"]
        WM_SYS["(WorkManager / Foreground Tasks)"]
    end

    SCREEN -->|"User Event (click, pan, select)"| VM
    VM -->|"Emits StateFlow&lt;UiState&gt;"| SCREEN
    VM -->|"Invoke"| USECASE

    USECASE --> REPO_DOC
    USECASE --> REPO_FS
    USECASE --> REPO_PDF
    USECASE --> REPO_JOB

    REPO_DOC --> ROOM_DB
    REPO_FS --> SAF_PRV
    REPO_PDF --> PDF_ENG
    REPO_JOB --> WM_SYS
```

---

## 3. Room Database Entity-Relationship Diagram (ERD)

Document metadata is maintained strictly in local SQLite via Room. Filesystem blobs remain in provider storage. Instance UUIDs are stable across moves, independent of file content hashes or mutable URIs.

```mermaid
erDiagram
    DOCUMENTS ||--o{ LOCATIONS : "observed at"
    DOCUMENTS ||--o{ FINGERPRINTS : "fingerprinted as"
    DOCUMENTS ||--o{ PAGE_FINGERPRINTS : "page hashes"
    DOCUMENTS ||--o{ ACCESS_EVENTS : "opened in"
    DOCUMENTS ||--o{ READING_SESSIONS : "read during"
    DOCUMENTS ||--o| READER_STATES : "current reading position"
    DOCUMENTS ||--o{ TABS : "referenced by tab"

    ROOTS ||--o{ FOLDERS : "contains"
    FOLDERS ||--o{ FOLDERS : "parent of"
    FOLDERS ||--o{ LOCATIONS : "contains location"

    WORKSPACES ||--o{ TABS : "contains"

    JOBS ||--o{ JOB_ITEMS : "executes"
    JOB_ITEMS ||--o| JOURNALS : "journaled by"

    DOCUMENTS {
        string id PK "UUID string"
        string displayName "File display name"
        string mimeType "MIME type (application/pdf)"
        int64 sizeBytes "Observed byte length"
        int64 modifiedAtEpochMs "Last modified UTC epoch"
        int pageCount "Calculated total pages"
        int64 contentVersion "Monotonic mutation counter"
        string status "ACTIVE, INDEXED, CORRUPTED"
    }

    LOCATIONS {
        string id PK "Location UUID"
        string documentId FK "Stable document UUID"
        string uri "SAF content URI / file path"
        string rootId FK "Associated SAF root"
        string folderId FK "Parent folder ID"
        string grantState "GRANTED, STALE, REVOKED"
        int64 observedAtEpochMs "Timestamp location confirmed"
    }

    ROOTS {
        string id PK "Root UUID"
        string treeUri "SAF tree content URI"
        int permissionFlags "Read/Write grant flags"
        int64 lastScannedEpochMs "Last folder crawl time"
    }

    FOLDERS {
        string id PK "Folder UUID"
        string rootId FK "Root UUID"
        string parentFolderId FK "Nullable parent UUID"
        string name "Folder display name"
        string uri "Folder content URI"
    }

    FINGERPRINTS {
        string documentId PK,FK "Document UUID"
        int64 contentVersion PK "Content version"
        string sha256Hash "Hex-encoded SHA-256"
        string textSimHash "MinHash/SimHash of normalized text"
        int algorithmVersion "Hash algorithm version"
    }

    PAGE_FINGERPRINTS {
        string documentId PK,FK "Document UUID"
        int64 contentVersion PK "Content version"
        int pageIndex PK "0-based page number"
        string perceptualHash "Visual perceptual image hash"
    }

    READER_STATES {
        string documentId PK,FK "Document UUID"
        int64 contentVersion "Content version at save"
        int pageIndex "Active viewport page"
        float zoomLevel "Current zoom factor"
        float anchorX "Viewport anchor normalized X"
        float anchorY "Viewport anchor normalized Y"
        string renderMode "FIT_WIDTH, CONTINUOUS, SPREAD"
    }

    WORKSPACES {
        string id PK "Workspace UUID"
        string name "Logical workspace label"
        int64 lastActiveEpochMs "Last used timestamp"
    }

    TABS {
        string id PK "Tab UUID"
        string workspaceId FK "Workspace UUID"
        string documentId FK "Document UUID"
        int displayOrder "Tab order index"
        string state "ACTIVE, SUSPENDED, PINNED"
    }

    JOBS {
        string id PK "Job UUID"
        string type "BULK_MOVE, BULK_COPY, MERGE, OCR"
        string status "QUEUED, RUNNING, PAUSED, FAILED, COMPLETED"
        int priority "Priority level"
        int64 createdAtEpochMs "Enqueue time"
    }

    JOB_ITEMS {
        string id PK "Item UUID"
        string jobId FK "Job UUID"
        string sourceUri "Source content URI"
        string status "PENDING, STAGED, VERIFIED, COMMITTED"
        int attempts "Retry attempt count"
    }

    JOURNALS {
        string id PK "Journal UUID"
        string jobItemId FK "Job item UUID"
        string sourceUri "Source content URI"
        string stagingUri "Intermediary staging URI"
        string destinationUri "Final destination URI"
        string expectedSha256 "Verified SHA-256 checksum"
        string phase "INTENT, STAGED, COMMITTED, FINALIZED"
    }
```

---

## 4. File Consistency and Staging Protocol

Filesystem modifications (moves, copies, saves) operate across isolated Storage Access Framework (SAF) providers that lack cross-provider atomicity. A two-phase journaled staging protocol guarantees zero file loss.

```mermaid
sequenceDiagram
    autonumber
    participant UI as Feature UI / Task Center
    participant JM as Job Manager & Journal
    participant FS as File System / SAF Provider
    participant DB as Room Database
    participant SRC as Source File
    participant STG as Staging Area (Cache/SAF)
    participant DST as Final Destination

    UI->>JM: Request File Move(DocumentId, TargetFolder)
    JM->>DB: Persist Job Intent & Journal Record (Phase: INTENT)
    
    rect rgb(240, 248, 255)
        Note over JM,FS: Phase 1: Stream to Staging & Verify
        JM->>STG: Allocate Unique Staged Output URI
        JM->>FS: Stream bytes from Source to Staging URI
        SRC-->>FS: Stream payload
        FS-->>STG: Write payload
        JM->>JM: Calculate & Verify Streamed SHA-256 Checksum
        JM->>DB: Update Journal (Phase: STAGED, Checksum: Valid)
    end

    rect rgb(245, 255, 245)
        Note over JM,DST: Phase 2: Commit to Destination
        JM->>DST: Move/Finalize Staged File into Destination Directory
        DST-->>JM: Final URI Confirmed
        JM->>DB: Update Location & Journal (Phase: COMMITTED)
    end

    rect rgb(255, 250, 240)
        Note over JM,SRC: Phase 3: Source Cleanup
        JM->>SRC: Delete Source File (Only AFTER Destination Verified)
        SRC-->>JM: Source Deleted
        JM->>DB: Mark Job & Journal (Phase: FINALIZED)
        JM->>UI: Notify Success & Expose Destination
    end
```

---

## 5. Viewport Tile Rendering & Memory Cache Architecture

Rendering prioritizes interactive smoothness. Viewport gestures update a low-resolution cached bitmap instantly, while background coroutines generate high-resolution clipped tiles with byte-weighted LRU caching and generation token cancellation.

```mermaid
flowchart TD
    subgraph Input ["User Gesture Input"]
        PINCH["Pinch-to-Zoom Gesture"]
        PAN["Pan / Scroll Gesture"]
    end

    subgraph Transformation ["Immediate Presentation"]
        FAST_MAT["Matrix Transform on Existing Low-Res Bitmap<br/>(Immediate UI response <= 16ms)"]
    end

    subgraph TileScheduler ["Tile Render Orchestrator"]
        GEN_TOKEN["Generation Token Incremented<br/>(Stale requests invalidated)"]
        VIEW_CALC["Calculate Visible Tile Bounds<br/>(Viewport + 1-page Lookahead)"]
        CACHE_CHECK{"Tile in LRU Cache?"}
    end

    subgraph StorageCache ["Byte-Weighted LRU Bitmap Cache (32-128 MiB)"]
        LRU["In-Memory LRU Cache<br/>Key: (DocId, Page, ScaleBucket, TileBounds)"]
    end

    subgraph EngineWorker ["Dedicated PDF Engine Dispatcher"]
        DISPATCH["Serialized Coroutine Worker"]
        NATIVE_RENDER["Native PdfRenderer / PDFium Render Tile"]
    end

    PINCH --> FAST_MAT
    PAN --> FAST_MAT
    FAST_MAT --> GEN_TOKEN
    GEN_TOKEN --> VIEW_CALC
    VIEW_CALC --> CACHE_CHECK

    CACHE_CHECK -- "Cache HIT" --> DRAW["Draw Refined Tile to Canvas (<= 50ms)"]
    CACHE_CHECK -- "Cache MISS" --> DISPATCH

    DISPATCH --> NATIVE_RENDER
    NATIVE_RENDER --> LRU
    LRU --> DRAW
```

