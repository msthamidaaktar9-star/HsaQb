# Changelog

## 1.1.0

### Fixed
- Data loss: one corrupt map made the whole workspace fall back to the demo map and then overwrite saved data. Maps load individually and unreadable data is kept as a recovery copy.
- Storage: moved to IndexedDB (localStorage's ~5 MB limit failed on a few thousand topics); pending save flushed on tab hide/close.
- "Mark as task" never saved (only `done` was sent); the Completed switch now appears instantly.
- Enter / Tab / Delete fired while a button, dialog or field had focus (Enter on a toolbar button also added a topic). Shortcuts now act only on the canvas; Ctrl+Y added.
- Service worker was cache-first forever, so deployed updates never reached users. Now network-first pages, stale-while-revalidate assets, per-build cache name.
- Importing the same JSON twice created maps with duplicate ids.
- Markdown import flattened heading structure; OPML import dropped all but the first top-level outline.
- Editing the root topic did not update the map title (exports used the old title).
- Left-branch collapse buttons overlapped the incoming edge.
- Typed text in the inspector was lost when selecting another topic.
- Pan/zoom maths ignored canvas aspect ratio; resize/rotation now handled.
- PNG export failed on large maps (canvas limit); SVG export now has a white background and always exports the full map.
- Bengali text truncation split grapheme clusters.
- Recursion limits: validation, delete and descendant counting are iterative; `__proto__` node ids rejected.
- Stale pointers after releasing a finger outside the canvas; manifest maskable icon entry; undo history memory cap; undo keeps selection.

### Added
- Virtualised rendering for maps over 400 visible topics.
- Tests for the above (17 total).
