# MindNest feature matrix

| Feature | Current state | Notes |
|---|---|---|
| Native Android APK | Implemented | Kotlin + Jetpack Compose |
| Mind map list | Implemented | Local SQLite |
| Root / child / sibling topic | Implemented | Parent-linked tree |
| Topic note and color | Implemented | Basic topic editor and color metadata |
| Topic reordering / drag canvas | Planned | Tree order field exists; UI reorder not yet built |
| Unlimited nested map hierarchy | Implemented in data model | Rendering has a safe depth cap for indentation |
| Rich text documents | Basic | Plain text editor currently |
| Todo list | Implemented | Details, priority, due date, completion |
| Spreadsheet | Basic | CSV text editor; not a formula spreadsheet yet |
| Full local backup / restore | Implemented | Versioned JSON, transactional import |
| File picker import/export | Implemented | Android Storage Access Framework |
| Cloud sync / Google Drive | Intentionally excluded | Offline-only product requirement |
| AI / premium / ads / login | Intentionally excluded | No related SDKs or permissions |
| Dark theme | Implemented for current session | Persisting appearance setting is future work |
| OPML / FreeMind interchange | Planned | JSON workspace backup exists today |
| PDF / image attachments | Planned | No broad storage permission is used |
| Presentation mode | Planned | Future mind-map feature |
| Undo / redo | Planned | Future editor feature |

A planned feature must not be represented in release notes as already implemented.
