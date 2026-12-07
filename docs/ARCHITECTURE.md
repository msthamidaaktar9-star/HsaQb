# Architecture

## Modules

- `MainActivity.kt`: Native Compose entry point and primary workspace UI.
- `data/Models.kt`: immutable local domain records.
- `data/MindNestDatabase.kt`: SQLiteOpenHelper, schema, CRUD, transactional JSON backup/restore.
- `domain/TreeOps.kt`: converts parent-linked topics into a depth-aware outline with orphan/cycle protection.
- `domain/MindMapLayoutEngine.kt`: non-recursive layout algorithm that places the root centrally, alternates first-level branches left/right, allocates vertical space by leaf count, and returns node/connector coordinates for the Compose canvas.
- `domain/CsvCodec.kt`: CSV parser/encoder for local sheet content.
- `scripts/`: CI guard, task runner, APK verifier and report generator.
- `.github/workflows/android-ci.yml`: push-triggered build, tests, emulator execution and artifact publication.

## Local-only data flow

Compose UI (Maps list → visual branch canvas / Outline view; Doc, Todo, Sheet, Mine) → SQLiteOpenHelper → app-private `mindnest-local.db`.

Backup/restore uses Android Storage Access Framework contracts (`CreateDocument` and `OpenDocument`). The app receives a temporary URI grant to the file selected by the user. No broad storage permission and no network permission are declared.

## Data safety

- All import rows are applied in a SQLite transaction.
- The backup format carries `format` and `schemaVersion` fields.
- Unknown format/schema is rejected before clearing tables.
- SQLite foreign keys connect maps to topics and parent topics to child topics.
- Auto Backup is disabled; user-triggered JSON export is the portable backup mechanism.

## CI flow

`push / pull_request / workflow_dispatch` → JDK 17 + pinned Gradle → unit tests + lint + debug APK + test APK + offline guard → Android API 35 emulator → instrumented tests → APK verification → Markdown/JSON report → GitHub Artifacts.
