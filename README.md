# MindNest Android

**MindNest** is an offline-first native Android productivity and mind-mapping app starter, designed around a simple goal: maps, documents, tasks and small sheets should remain usable without an account, subscription, AI feature, advertising SDK or cloud service.

This is an Android Studio / Kotlin / Jetpack Compose project. It builds an Android **APK**. It is not a PWA or web app.

## Important project rules

- No `INTERNET` permission is declared.
- No cloud SDK, analytics SDK, ad SDK, account/login or billing dependency is included.
- Maps, topics, documents, tasks and sheets are stored in a private SQLite database on the device.
- Import and export use Android's Storage Access Framework file picker. No broad storage permission is required.
- Android Auto Backup is disabled so app data is not silently handed to system cloud backup.
- Export a JSON backup before uninstalling the app or clearing its data.

## Current app areas (v1.1.0)

- **Mind Map:** multiple maps; a visual two-sided branch canvas with a central root, alternating left/right first-level branches, nested branches, curved connectors and color-coded topic cards; root/child/sibling creation; topic selection, notes, seven colors, edit/delete; Map/Outline switch.
- **Doc:** create, edit and delete local plain-text documents.
- **Todo:** task details, priority, due date, completion and delete.
- **Sheet:** basic CSV text tables (not a formula spreadsheet yet).
- **Mine:** full-workspace JSON backup/restore and session dark-theme toggle.

## Known differences from Nice Mind

This is now a native Android app with a visual mind-map editor, but it is not complete feature parity. Drag-and-drop topic reposition/reorder, multiple layout engines, relationship/callout/boundary/summary objects, rich-text documents, formula spreadsheets, image/PDF attachments, presentation mode, OPML/FreeMind import-export, version history/trash and persistent appearance preferences are not implemented yet.

## Build an APK from GitHub using only your phone

1. Create a new GitHub repository.
2. For a phone-friendly one-file setup, upload `MindNest-Android-Native-CI-APK-Project.zip` to the repository root and commit it.
3. Create `.github/workflows/android-ci.yml` in GitHub and paste the contents of the separately provided `MindNest-Android-CI.yml` file; commit. That push starts the workflow, which extracts the source ZIP in the runner and builds it.
4. For later ZIP-only updates, replace the archive and commit. Alternatively, extract the project on your phone and upload all project files; then the runner builds those committed files directly.
5. Open the repository's **Actions** tab and open the latest `MindNest Android CI` run.
6. When the workflow finishes, open **Artifacts** and download:
   - `MindNest-Debug-APK` — installable debug APK.
   - `MindNest-Instrumentation-Test-APK` — Android test APK, useful for diagnostics (not the app to install).
   - `MindNest-CI-Report-and-Test-Results` — CI report, logs, lint report and JUnit XML/HTML test results.

The workflow also runs for pull requests and can be started manually from **Actions → MindNest Android CI → Run workflow**.

## Local build

Requirements: Android Studio with Android SDK Platform 37.1, JDK 17, and internet access for the first dependency download.

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew connectedDebugAndroidTest
```

The included `gradlew` bootstrap uses an installed Gradle when available, otherwise it downloads Gradle 9.6.0. The GitHub workflow provisions Gradle directly with `gradle/actions/setup-gradle`, so it does not depend on a committed wrapper JAR.

## CI checks

On each commit, GitHub Actions runs:

1. Gradle environment and dependency report.
2. Unit tests for tree traversal and CSV parsing.
3. Android Lint.
4. Debug APK assembly and instrumentation APK assembly.
5. Offline-policy guard (manifest permission and network/cloud dependency policy).
6. APK ZIP/package-structure verification and SHA-256 hashing.
7. Android emulator instrumented tests (launch, navigation, create-map UI flow, local database persistence, backup/restore, malformed-backup safety, offline permissions and private local storage).
8. Markdown/JSON CI report generation even if an earlier check fails.

A failed test does not prevent report and log artifacts from being uploaded. If the build stage fails, emulator tests are marked skipped and the CI report explains that outcome.

## Tech stack

- Kotlin 2.5.0
- Android Gradle Plugin 9.4.0 / Gradle 9.6.0 / JDK 17
- Jetpack Compose + Material 3
- SQLiteOpenHelper (local database; no remote database)
- JUnit 4 unit tests and AndroidX Compose/Espresso instrumented tests

Dependency versions are pinned, not dynamic. Upgrade them deliberately after checking their official compatibility notes.

## License

MIT. See [LICENSE](LICENSE). Third-party AndroidX/Gradle components retain their own licenses.
