# MindNest — Mind Map & Idea Workspace

A mobile-friendly, offline-first Mind Map Progressive Web App (PWA). It can be installed from Android Chrome and deployed as a static site using GitHub Pages. No account, backend, paid API, or external JavaScript dependency is required.

## Quick start

### Deploy with GitHub Pages

1. Extract this project and upload all files to a new GitHub repository.
2. In the repository, open **Settings → Pages** and set the build/deployment source to **GitHub Actions**.
3. Push to the `main` branch. The included workflow checks JavaScript syntax, runs core tests, and deploys the static app.
4. Open the Pages URL shown in the workflow summary. On Android Chrome, use **Install app** or **Add to Home screen**.

### Run locally

```bash
python -m http.server 8000
```

Open `http://localhost:8000`. Use a local HTTP server rather than opening `index.html` directly, because ES modules and service workers require an HTTP(S) origin.

## Features

- Root, child and sibling topic editing
- Left/right hierarchical mind-map layout
- Node notes, colors, priority and completion state
- Collapse and expand branches
- Outline, search and task views
- Canvas pan and zoom; touch-friendly controls
- Undo and redo
- Multiple maps, duplicate, rename and delete
- Local auto-save (IndexedDB), crash-safe flush, recovery copy for unreadable data
- Big-map virtualised rendering
- Import MindNest JSON, Markdown and OPML
- Export MindNest JSON, Markdown, OPML, SVG and PNG
- Bengali and English interface, light and dark themes
- PWA manifest and offline app-shell cache
- GitHub Actions tests and Pages deployment

## Data and privacy

Maps are stored in the current browser profile's IndexedDB (large maps supported; older `localStorage` data is migrated automatically). The app does not upload map data to a server. There is no automatic multi-device sync. Export a MindNest JSON backup before clearing browser data or changing devices.

## Current limitations

This first release is a focused mind-map editor, not a complete Nice Mind replacement. It does not yet include a native Android APK, cloud sync, collaboration, AI generation, rich-text blocks, attachments, spreadsheet editing, arbitrary node drag positioning, or XMind/FreeMind import compatibility.

## Upstream research and licensing

The previous source-collector ZIP did not contain upstream repository source trees, and this build environment could not clone GitHub repositories. No upstream source code is copied into MindNest. The feature direction was informed by publicly available README and documentation pages for Orbit, TriliumNext, AFFiNE, Mindolph, Logseq, Drawnix, Pocket Trilium, and TriliumDroid. See [`UPSTREAM-SOURCE-REVIEW.md`](UPSTREAM-SOURCE-REVIEW.md) for links and design notes.

MindNest's own code is licensed under the MIT License. Review upstream licenses before incorporating any third-party code in future changes.

## Development checks

```bash
node --check src/core.js
node --check src/storage.js
node --check src/app.js
node --check sw.js
node --test tests/*.test.js
```
