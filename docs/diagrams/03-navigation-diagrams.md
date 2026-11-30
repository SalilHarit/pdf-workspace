# Navigation and Screen State Diagrams

This document formalizes the navigation graph, back-stack behaviors, and screen lifecycle state machines for **PDF Workspace** using Mermaid diagrams.

---

## 1. Primary Navigation Architecture

The app uses a 4-destination core structure with contextual sub-flows. Global search, settings, and task centers are modal or top-level overlays without permanent bottom-tab clutter.

```mermaid
flowchart TD
    subgraph BottomNav ["Primary Bottom Navigation Bar"]
        HOME["Home<br/>(Continue reading, recents, pins, active tasks)"]
        EXPLORE["Explore<br/>(SAF folder tree, all PDFs, filters, basket)"]
        WORKSPACE["Workspace<br/>(Active document reader, tabs, review, compare)"]
        ACTIVITY["Activity<br/>(Task center, journal history, local metrics)"]
    end

    subgraph Modals ["Contextual Modal Overlays"]
        SETTINGS["Settings Screen<br/>(Permissions, storage, privacy, diagnostics)"]
        SEARCH["Global Search Screen<br/>(Indexed FTS text, file names, page jumps)"]
        TASK_DETAIL["Task Center Detail<br/>(Job progress, item failures, retry/cancel)"]
    end

    subgraph WorkspaceSubScreens ["Workspace Sub-Views"]
        READER["Reader Screen<br/>(Continuous/page viewport, annotations)"]
        TAB_GRID["Tab Switcher Grid<br/>(Visual tabs, close, pin, suspend)"]
        REVIEW["Review Mode Screen<br/>(Triage items, mark reviewed/shortlist)"]
        COMPARE["Compare Mode Screen<br/>(Side-by-side or overlay diff)"]
    end

    HOME <--> EXPLORE
    EXPLORE <--> WORKSPACE
    WORKSPACE <--> ACTIVITY
    HOME <--> WORKSPACE

    HOME -.-> SETTINGS
    HOME -.-> SEARCH
    ACTIVITY -.-> TASK_DETAIL

    WORKSPACE --> READER
    WORKSPACE --> TAB_GRID
    WORKSPACE --> REVIEW
    WORKSPACE --> COMPARE
```

---

## 2. Explore Hierarchical Navigation and Breadcrumbs

The folder browser in Explore allows drilling into subdirectories within authorized SAF roots. Breadcrumbs allow instant jumping to any ancestor, and scroll position is preserved per folder.

```mermaid
stateDiagram-v2
    [*] --> RootSelection : No SAF Roots Authorized

    RootSelection --> AuthorizedRootView : User grants SAF Tree URI
    
    state AuthorizedRootView {
        [*] --> FolderContentsList : Load Folder at root
        FolderContentsList --> SubFolderView : Tap Subfolder Row
        SubFolderView --> FolderContentsList : Tap Breadcrumb Ancestor
        SubFolderView --> SubFolderView : Drill deeper into nested folder
    }

    AuthorizedRootView --> SelectionActive : Long press item or tap select
    
    state SelectionActive {
        [*] --> MultiSelectMode
        MultiSelectMode --> MultiSelectMode : Toggle selection / Add to basket
        MultiSelectMode --> DestinationPickerSheet : Tap "Move" or "Copy"
    }

    SelectionActive --> AuthorizedRootView : Tap Back or clear selection
```

---

## 3. Reader Viewport Chrome and Immersive Mode Transitions

Reading mode defaults to progressive disclosure: chrome disappears during continuous reading to maximize screen area, while a single tap or gesture restores full controls.

```mermaid
stateDiagram-v2
    [*] --> ControlMode : Open Document

    state ControlMode {
        TopAppBarVisible : Top Bar (Filename, Page Index, Search, Menu)
        BottomBarVisible : Bottom Bar (Page Slider, Fit Mode, Annotate)
        TabsVisible : Top Tab Strip Visible
    }

    state ImmersiveReadingMode {
        ChromeHidden : Viewport Only (Full Screen)
        GesturesActive : Pan, Pinch-Zoom, Page Scroll Enabled
    }

    ControlMode --> ImmersiveReadingMode : Tap viewport content or scroll down
    ImmersiveReadingMode --> ControlMode : Single tap on viewport center

    state InternalJumpActive {
        JumpOriginStored : Return-to-origin pill visible
    }

    ControlMode --> InternalJumpActive : Tap Table of Contents or internal link
    ImmersiveReadingMode --> InternalJumpActive : Jump to search result
    InternalJumpActive --> ControlMode : Tap Return pill (restores exact origin)
```

---

## 4. Multi-Tab Logical State Machine

Tabs represent durable logical state. Inactive tabs release heavy native resources (`PdfRenderer` handles, large bitmaps) while preserving viewport coordinates and unsaved draft journals.

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : Open Document in New Tab

    ACTIVE --> SUSPENDED : Switch to different tab
    note right of SUSPENDED
        Native handles and bitmaps released.
        ReaderState and draft journal preserved in Room.
    end note

    SUSPENDED --> ACTIVE : User selects tab
    note left of ACTIVE
        Re-acquires file descriptor.
        Restores exact page, zoom, and drafts.
    end note

    ACTIVE --> CLOSING : Tap close 'X'
    
    state CLOSING {
        CheckDrafts : Any uncommitted annotations?
        ConfirmDiscard : Prompt 'Save, Discard, or Cancel'
    }

    CLOSING --> [*] : Draft saved or discarded
    CLOSING --> ACTIVE : User cancels close
```

