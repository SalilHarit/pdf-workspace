# Explore UI wireframe

## Browse

```text
┌────────────────────────────────────────────┐
│ Explore                         Add folder │
│                                            │
│ Reports ▾ / 2026                           │
│                                            │
│ [ Filter by name                  ]   Sort │
│ ────────────────────────────────────────── │
│                                            │
│ ▱  Drafts                                  │
│                                            │
│ ▤  Annual summary.pdf               1.2 MB │
│                                            │
│ ▤  Budget notes.pdf                 480 kB │
│                                            │
└────────────────────────────────────────────┘
```

The location row shows the active root and tappable ancestors. With multiple roots, the root name opens a menu. Choosing the active root goes to its top level. **Add folder** opens Android’s folder picker.

Filter and sort apply to the current folder. Sort offers **Name A–Z**, **Name Z–A**, **Recently modified**, and **Largest first**. Tap a folder to browse it or a PDF to open the reader. PDF rows show size when available.

## PDF reader

```text
┌────────────────────────────────────────────┐
│ Back  Annual summary.pdf                   │
│ ────────────────────────────────────────── │
│                                            │
│     ┌────────────────────────────────┐     │
│     │ Annual summary                 │     │
│     │                                │     │
│     │                                │     │
│     └────────────────────────────────┘     │
│                                            │
│     ┌────────────────────────────────┐     │
│     │ Next page                      │     │
│  −      Page 1 of 3     +    100%    Go    │
└────────────────────────────────────────────┘
```

Pages are stacked vertically. Pinch, double-tap, or use **−** and **+** to zoom. Swipe horizontally to pan above 100%. Tap the zoom percentage to reset to 100%.

The footer follows the page that takes up the most space on screen. **Go** navigates to a page, and **Return** restores the previous page and zoom. Android task restoration reopens the PDF at its saved page and zoom. Back restores the Explore folder, filter, sort, and scroll anchor. Unavailable files and individual page render failures offer **Retry**.

## First launch

```text
┌────────────────────────────────────────────┐
│ Explore                                    │
│                                            │
│                                            │
│       Add a folder to browse its PDFs.     │
│                                            │
│                 [ Add folder ]             │
│                                            │
│                                            │
└────────────────────────────────────────────┘
```

## Folder access lost

```text
┌────────────────────────────────────────────┐
│ Explore                         Add folder │
│                                            │
│ Reports ▾                                  │
│                                            │
│ [ Filter by name                  ]   Sort │
│ ────────────────────────────────────────── │
│                                            │
│  Folder access was lost. Choose the folder │
│          again to restore access.          │
│                                            │
│             Choose folder again            │
│                                            │
└────────────────────────────────────────────┘
```

| List state | What appears |
|---|---|
| Loading | Centered progress indicator |
| Empty folder | “This folder contains no PDFs or subfolders.” and **Refresh** |
| No matches | “No matching files or folders.” |
| Provider error | “Couldn't load this folder.” and **Retry** |

Android task restoration recovers the selected root, folder path, filter, sort, and scroll anchor.
