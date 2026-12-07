# MindNest feature matrix — v1.1.0

| Feature | Current state | Notes |
|---|---|---|
| Native Android APK | Implemented | Kotlin + Jetpack Compose |
| Mind map list | Implemented | Local SQLite |
| Visual two-sided mind-map canvas | Implemented | Root centred; first-level branches alternate left/right; curved connectors |
| Scrollable large canvas | Implemented | Horizontal and vertical scrolling; no pinch zoom yet |
| Root / child / sibling topic | Implemented | Parent-linked tree |
| Topic note and color | Implemented | Seven preset colors |
| Map / outline switch | Implemented | Same topic tree, two presentations |
| Topic selection / edit / delete | Implemented | Toolbar actions |
| Topic reordering / drag canvas | Planned | No drag-and-drop or sibling reorder yet |
| Unlimited nested map hierarchy | Implemented in data model | Layout engine is iterative; rendering very deep trees may be large |
| Multiple mind maps | Implemented | Local SQLite |
| Rich text documents | Basic | Plain text editor currently |
| Todo list | Implemented | Details, priority, due date, completion |
| Spreadsheet | Basic | CSV text editor; no formulas or cell grid editor yet |
| Full local backup / restore | Implemented | Versioned JSON, transactional import |
| File picker import/export | Implemented | Android Storage Access Framework |
| Cloud sync / Google Drive | Intentionally excluded | Offline-only product requirement |
| AI / premium / ads / login | Intentionally excluded | No related SDKs or permissions |
| Dark theme | Implemented for current session | Persisting appearance setting is future work |
| OPML / FreeMind interchange | Planned | JSON workspace backup exists today |
| Image / PDF attachments | Planned | No broad storage permission is used |
| Relationship / callout / boundary / summary | Planned | Not in current schema |
| Presentation mode | Planned | Future mind-map feature |
| Undo / redo | Planned | Future editor feature |
| Version history / trash | Planned | Future workspace feature |
