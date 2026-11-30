# Actions, Gestures, and Interactive Controls Specification

This document defines the interactive controls, touch targets, contextual action sheets, and gestures across **PDF Workspace**. All interactive components follow Android Material 3 and accessibility standards (minimum 48dp touch targets, semantic descriptions for screen readers, and clear visual state indicators).

---

## 1. Interactive Control Hierarchy by Screen

```mermaid
flowchart TD
    subgraph ExploreScreen ["Explore Screen Controls"]
        EX_TOP["Top App Bar<br/>• Search (48dp icon)<br/>• Filter/Sort dropdown (48dp)<br/>• Authorize Root button"]
        EX_LIST["File/Folder List Item<br/>• Row tap: Open / Navigate<br/>• Long press: Enter Multi-Select<br/>• Context Menu (3-dots): Details, Pin, Rename"]
        EX_BASKET["Floating Selection Basket Bar (Active during selection)<br/>• Selection Count indicator<br/>• Move button (48dp)<br/>• Copy button (48dp)<br/>• Clear button (48dp)"]
    end

    subgraph ReaderScreen ["Reader Screen Controls"]
        RD_TOP["Top App Bar (Auto-hiding)<br/>• Back / Close button (48dp)<br/>• Document Title (Truncated with tooltip)<br/>• Page Indicator 'Page X of Y'<br/>• Bookmark toggle (48dp)<br/>• Overflow Menu: Info, Share, Print"]
        RD_TABS["Scrollable Tab Strip<br/>• Active Tab (Bold label, Close 'X' 48dp)<br/>• Inactive Tab (Tap to switch)<br/>• New Tab '+' button"]
        RD_BOT["Bottom Control Bar (Auto-hiding)<br/>• Fit Mode toggle: Fit Width / Fit Page<br/>• Page Scrubber Slider<br/>• Annotation Pen / Highlight mode toggle<br/>• Search in Document button"]
        RD_PILL["Floating Return-to-Origin Pill<br/>• 'Return to Page N' (Visible after link jump)"]
    end

    subgraph ReviewScreen ["Review Mode Controls"]
        RV_TOP["Review Top Bar<br/>• Progress indicator 'Item X of 10'<br/>• Exit Review button"]
        RV_BODY["Preview Viewport<br/>• Left / Right Swipe gestures<br/>• Zoomable First-Page Thumbnail"]
        RV_BOT["Action Bottom Bar<br/>• 'Previous' Button (48dp)<br/>• 'Mark Reviewed' Button (Outlined, 48dp)<br/>• 'Shortlist' Button (Filled, 48dp)<br/>• 'Next' Button (48dp)"]
    end
```

---

## 2. Contextual Action Sheet Transitions

Action sheets and bottom bars dynamically adapt to selection state and active workflows without cluttered permanent toolbars.

```mermaid
stateDiagram-v2
    [*] --> IdleListState

    state IdleListState {
        SearchAndFilterVisible
        BreadcrumbVisible
    }

    IdleListState --> SelectionActiveState : User long-presses file row or taps checkbox

    state SelectionActiveState {
        TopBarShowsCount : "N files selected"
        BottomBarShowsActions : [Move] [Copy] [Delete] [Review (if >= 2)]
    }

    SelectionActiveState --> DestinationSheetOpen : User taps [Move] or [Copy]

    state DestinationSheetOpen {
        ListRecentFolders
        InlineCreateFolderButton : "+ Create New Folder"
        ConfirmDestinationButton : "Confirm Destination"
    }

    DestinationSheetOpen --> ConflictDialogActive : File name collision detected

    state ConflictDialogActive {
        KeepBothButton : "Keep Both (Default)"
        ReplaceButton : "Replace (Explicit confirm)"
        SkipButton : "Skip this file"
    }

    ConflictDialogActive --> SelectionActiveState : Conflict resolved & Job enqueued
    SelectionActiveState --> IdleListState : Tap Back or Clear selection
```

---

## 3. Gestures vs. Accessible Hardware / Touch Equivalents

Every gesture interaction has a mandatory non-gesture equivalent for accessibility (TalkBack, switch devices, physical keyboards).

| Gesture Interaction | Primary Gesture | Accessible Touch / Keyboard Equivalent | Target Threshold / Constraint |
|---|---|---|---|
| **Viewport Zoom** | Two-finger pinch / spread | Double-tap to toggle 100% / Fit Width; Zoom In/Out buttons in overflow menu | Min scale 0.5x, max scale 5.0x |
| **Viewport Pan** | Single-finger drag | Arrow keys on physical keyboard; D-Pad accessibility navigation | Bounded by page boundaries |
| **Axis Lock** | Diagonal pan near horizontal axis locks to vertical scroll | Axis Lock toggle button in reading options | Prevents accidental horizontal jitter while reading text |
| **Page Flip** | Horizontal / vertical swipe | Next Page / Prev Page floating arrow buttons or Volume Keys | Minimum 50dp swipe delta |
| **Toggle Chrome** | Single tap on page center | Tap screen edge or press Escape key | Restores top and bottom toolbars |
| **Review Triage** | Swipe left/right on review card | Dedicated "Next" and "Previous" 48dp buttons | Immutable order preserved |
| **Multi-Select** | Long press on document row | Select Mode toggle in toolbar | Checked checkbox appears on row |

---

## 4. Touch Target & Layout Guidelines

```
+-------------------------------------------------------------+
| Top Bar: [<- Back] (48dp min)       Title       [Search] [:]|
+-------------------------------------------------------------+
| Tabs:    [Tab 1  [x]] (48dp)  [Tab 2  [x]]  [+] (48dp)      |
+-------------------------------------------------------------+
|                                                             |
|                                                             |
|                       PDF Viewport                          |
|                                                             |
|                                                             |
|                 [<- Return to Page 14] (Floating Pill)      |
|                                                             |
+-------------------------------------------------------------+
| Bottom:  [Fit Width] (48dp) ====[Slider]==== [Annotate] (48dp)|
+-------------------------------------------------------------+
```

1. **Touch Targets**: All clickable icons, buttons, tab close targets, and menu items must be at least **48x48 dp**.
2. **Semantic Descriptions**: All icon buttons include explicit `contentDescription` resources (e.g., `stringResource(R.string.action_return_to_origin)`).
3. **Color Independence**: Active states, selection, errors, and bookmarks are accompanied by text labels or distinctive icons, never color alone.
4. **Offline Indicators**: No network badges or cloud sync status cluttering the UI.

