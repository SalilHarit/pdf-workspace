# Core Workflow Diagrams

This document formalizes the primary user workflows and technical execution flows for **PDF Workspace** using Mermaid diagrams.

---

## 1. External PDF Intent Open Workflow

Handles `android.intent.action.VIEW`, `SEND`, and `SEND_MULTIPLE`. Guarantees single-instance focus for previously opened documents and safe opening in new tabs without clobbering active state.

```mermaid
flowchart TD
    START(["External Intent Received<br/>(ACTION_VIEW / ACTION_SEND)"]) --> EXTRACT["Extract URI and MIME type"]
    EXTRACT --> VALIDATE{"Valid PDF MIME and URI grant?"}

    VALIDATE -- "No" --> ERR["Show Actionable Error<br/>'Invalid file or permission denied'"]
    ERR --> END_FAIL(["Exit Intent"])

    VALIDATE -- "Yes" --> RESOLVE["IntentCoordinator Resolves Content Identity"]
    RESOLVE --> QUERY_DB{"Does Document exist in Room DB?"}

    QUERY_DB -- "Yes" --> CHECK_TAB{"Is Document already open in a Tab?"}
    
    CHECK_TAB -- "Yes (Same Instance)" --> FOCUS_TAB["Focus Existing Tab<br/>(Preserve zoom, page, and uncommitted drafts)"]
    FOCUS_TAB --> NAV_READER["Navigate to Reader Screen"]

    CHECK_TAB -- "No" --> OPEN_NEW_TAB["Open in New Tab in Active Workspace"]
    OPEN_NEW_TAB --> LOAD_SAVED["Load Last Persisted ReaderState<br/>(Page, zoom, anchors)"]
    LOAD_SAVED --> NAV_READER

    QUERY_DB -- "No (New Document)" --> GEN_UUID["Generate New Stable DocumentId(UUID)"]
    GEN_UUID --> RECORD_LOC["Record Location & Create Initial Metadata"]
    RECORD_LOC --> OPEN_NEW_TAB
```

---

## 2. Ten-File Review & Shortlisting Workflow (Test Scenario T01)

Allows efficient triage across multiple similar or same-name files (e.g., invoices, drafts) with an immutable frozen review order and persistent shortlist tags.

```mermaid
sequenceDiagram
    autonumber
    actor User as User
    participant UI as Review Screen
    participant VM as ReviewViewModel
    participant DB as Room Database / Session
    participant PREV as Lazy Preview Engine

    User->>UI: Select 10 documents & tap "Start Review"
    UI->>VM: InitReviewSession(List&lt;DocumentId&gt;)
    VM->>DB: Persist ReviewSession(FrozenOrder, Status=IN_PROGRESS)
    VM->>UI: Render Review UI (Item 1 of 10)

    loop Review Each Document
        UI->>PREV: Request Lazy 1st Page Preview(CurrentId)
        PREV-->>UI: Deliver Low-Res Thumbnail (<= 150ms)
        User->>UI: Swipe / Tap "Next" or "Previous"
        
        alt User marks as Reviewed
            User->>UI: Tap "Mark Reviewed"
            UI->>VM: SetItemStatus(CurrentId, REVIEWED)
            VM->>DB: Persist Item State in ReviewSession
        else User shortlists file
            User->>UI: Tap "Shortlist"
            UI->>VM: SetItemStatus(CurrentId, SHORTLISTED)
            VM->>DB: Persist Item State in ReviewSession
        end
    end

    User->>UI: Navigate away or trigger Process Death
    Note over UI,DB: Session survives process death; order and status frozen
    User->>UI: Reopen App & Return to Review
    UI->>VM: ResumeReviewSession()
    VM->>DB: Query Active ReviewSession
    DB-->>VM: Restore Exact Item Index & Shortlist Counts
    VM-->>UI: Render Active Item at exact anchor
```

---

## 3. Bulk Cross-Folder Selection & Move Workflow (Test Scenario T02)

Files selected across multiple folders and roots are collected in a persistent selection basket. When moved, conflicts are detected and resolved safely without destructive defaults.

```mermaid
flowchart TD
    subgraph SelectionBasket ["1. Persistent Basket Selection"]
        BASKET_ADD["User selects files across Folder A, Folder B, Downloads"]
        BASKET_DB["Persist in Room SelectionBasket table<br/>(Survives back-navigation and process death)"]
        BASKET_ADD --> BASKET_DB
    end

    subgraph DestinationPicker ["2. Destination Selection"]
        PICK_DEST["Open Destination Sheet<br/>(Recent destinations / Pinned / Create Folder inline)"]
        CONFIRM_DEST["Select Target Folder in Authorized SAF Tree"]
        PICK_DEST --> CONFIRM_DEST
    end

    subgraph ConflictResolution ["3. Content-Aware Conflict Detection"]
        COLLISION{"Filename collision in Target Directory?"}
        CHOICE["Show Conflict Resolution Dialog<br/>- Keep Both (Default, append -1)<br/>- Replace (Requires explicit confirmation)<br/>- Skip<br/>- Compare Revisions"]
        CONFIRM_DEST --> COLLISION
        COLLISION -- "No Collision" --> STAGE_JOB
        COLLISION -- "Collision Detected" --> CHOICE
        CHOICE --> STAGE_JOB
    end

    subgraph Execution ["4. Durable Journaled Execution"]
        STAGE_JOB["Enqueue Move Job in JobManager & WorkManager"]
        JOB_JOURNAL["Persist Journal Record for Each File"]
        STAGE_BYTES["Stream source to temporary staging file"]
        VERIFY_HASH["Verify SHA-256 Checksum against source"]
        COMMIT_DEST["Commit staged file to target directory"]
        DEL_SRC["Delete source file ONLY after verified target commit"]
        STAGE_JOB --> JOB_JOURNAL --> STAGE_BYTES --> VERIFY_HASH --> COMMIT_DEST --> DEL_SRC
    end

    BASKET_DB --> PICK_DEST
```

---

## 4. Annotation Overlay, Draft Journaling & Safe Save Pipeline (Test Scenario T05)

Annotations are drawn on an isolated overlay without mutating the underlying PDF in real time. Edits are recorded in a local draft journal and committed only upon explicit user save.

```mermaid
sequenceDiagram
    autonumber
    actor User as User
    participant Canvas as Compose Annotation Canvas
    participant Draft as Draft Repository (Room)
    participant Engine as PDF Save Engine (Staging)
    participant SAF as Target SAF Provider

    User->>Canvas: Draw Pen Stroke / Add Highlight
    Canvas->>Canvas: Render instantly to overlay (<= 16ms)
    Canvas->>Draft: Journal Command(DocumentId, AddStrokeCommand)
    Draft->>Draft: Persist in DraftTable (UnsavedChanges = true)

    Note over Canvas,Draft: Interruptions, app suspension, or crashes preserve drafts

    User->>Canvas: Tap "Save"
    Canvas->>Engine: PrepareStagedSave(DocumentId, DraftCommands)
    
    rect rgb(240, 248, 255)
        Note over Engine,SAF: Safe Save / Save As Execution
        Engine->>Engine: Stream original bytes + bake annotations into Staging file
        Engine->>Engine: Validate output integrity & non-zero file size
        Engine->>SAF: Write / Replace Target Document
        SAF-->>Engine: Write Confirmed
        Engine->>Draft: Clear Committed Draft Commands
        Draft-->>Canvas: Reset Unsaved Changes Indicator
    end
```

---

## 5. Background Durable Job & Crash Recovery Lifecycle

Long-running jobs (bulk organization, OCR, indexing, export) are managed by WorkManager with cooperative cancellation and crash recovery.

```mermaid
stateDiagram-v2
    [*] --> QUEUED : Enqueued with persistent config

    QUEUED --> RUNNING : Worker claims lease
    
    RUNNING --> PAUSED : User pauses or low battery/thermal throttle
    PAUSED --> RUNNING : User resumes

    RUNNING --> INTERRUPTED : App force-stop / OS process kill
    INTERRUPTED --> RUNNING : App cold launch reconciles stale leases

    RUNNING --> CANCELLED : Cooperative cancellation requested
    
    RUNNING --> PARTIAL : Some items failed (permanent permission/disk error)
    PARTIAL --> RUNNING : User selects "Retry Failed Items"

    RUNNING --> COMPLETED : All items verified and finalized
    
    COMPLETED --> [*]
    CANCELLED --> [*]
```

