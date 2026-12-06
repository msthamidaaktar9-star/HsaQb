# MindNest Architecture

## Runtime

MindNest is a zero-build static PWA. It uses browser-native ES modules, SVG, IndexedDB (with a `localStorage` fallback), the File API, and a small service worker. There are no runtime packages to install and no API keys or backend services.

## Main files

- `index.html` — accessible page structure, editor controls, dialogs, SVG viewport.
- `styles.css` — workspace layout, responsive breakpoints, inspector, light/dark themes.
- `src/core.js` — pure data operations, validation, serialization, Markdown/OPML conversion, and tree layout.
- `src/app.js` — browser UI, SVG rendering, event handling, history, local persistence, file import/export.
- `src/storage.js` — IndexedDB key-value helpers and persistent-storage request.
- `sw.js` — network-first pages, stale-while-revalidate assets; cache name carries the build id so each deploy updates cleanly.
- `manifest.webmanifest` and `assets/` — installable PWA metadata and icons.
- `tests/core.test.js` — Node.js tests for the core graph model and transformations.

## Document model

```json
{
  "id": "map-id",
  "schemaVersion": 1,
  "title": "Project plan",
  "rootId": "node-root",
  "nodes": {
    "node-root": {
      "id": "node-root",
      "text": "Project plan",
      "parentId": null,
      "children": ["node-a"],
      "note": "",
      "color": "#7657e8",
      "priority": "normal",
      "isTask": false,
      "done": false,
      "collapsed": false
    }
  }
}
```

A map is a rooted tree. Each node has one parent, an ordered child-id array, an optional note and color, a priority, task flags and a collapse flag. `validateMap()` rejects missing nodes, wrong parent links, duplicate references, cycles and disconnected nodes before imported JSON is normalised.

## Layout algorithm

`getLayout()` calculates each branch's vertical footprint from its visible descendants. Root branches are alternated to the left and right. Nested nodes remain on their root branch's side, with a consistent horizontal depth gap. Edges are cubic Bézier paths. Collapsed nodes retain their own position but their descendants are omitted from the visible layout.

The visual layer is SVG so the map remains sharp at multiple zoom levels and supports browser-native hit testing. Panning and zooming operate on the SVG `viewBox` (kept at the canvas aspect ratio). Maps with more than 400 visible topics are virtualised: only on-screen nodes/edges are drawn and redrawn on pan/zoom; exports always use the full layout; node contents are rendered as text rather than injected HTML.

## Persistence and exports

The workspace (all maps + active map) is stored as one JSON string in IndexedDB (`mindnest` / `kv` / `workspace.v1`). Legacy v1.0.0 data in `localStorage` is read once and removed after the first successful IndexedDB save. Unreadable data is copied to a `recovery.<time>` entry before anything can overwrite it. Pending saves are flushed on `pagehide` / tab hide. The PWA service worker caches only the app shell; user map content is not uploaded or cached by the service worker.

- MindNest JSON: full data model, intended for lossless backup/restore.
- Markdown: nested outline, task checkboxes, notes and high-priority annotation.
- OPML: nested outline with note, task, status, priority and color attributes.
- SVG / PNG: visual snapshot of the current map layout.

Markdown and OPML are interoperability formats; applications vary in how they handle custom metadata attributes. Keep the JSON export as the canonical backup.

## Security and privacy

- No telemetry, analytics, third-party JavaScript or network API calls are included.
- Imported colors are restricted to six-digit hex values.
- User text is inserted with `textContent` or escaped before HTML templating.
- Imported map structure is validated before it enters the workspace.
- Data remains in local browser storage unless the user explicitly exports a file.
