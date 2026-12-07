# MindNest automated test plan

| Layer | Test group | Coverage |
|---|---|---|
| Unit | `TreeOpsTest` | Parent-before-child ordering, stable depth values, orphan/cycle safety, 10,000-level tree traversal without recursion |
| Unit | `MindMapLayoutEngineTest` | Node/connector mapping, alternating left/right branches, 10,000-level non-recursive layout |
| Unit | `CsvCodecTest` | Quoted cells, commas, quotes, embedded newlines, CRLF/empty cells and malformed quote rejection |
| Android feature | `MainActivityFeatureTest` | App launch, Nice Mind-style workspace tabs, create map, select root, add child, show canvas and switch to Outline |
| Android data | `LocalDataFeatureTest` | SQLite create/edit/delete, completion state, persistence for all areas; full JSON backup/restore; malformed backup and failed transaction safety |
| Android privacy | `OfflinePrivacyFeatureTest` | Installed package requests no network/broad-storage permissions, disables Android Auto Backup and stores DB under app-private data |
| Static policy | `offline_guard.py` | No network/storage permission, no network/cloud SDKs, Android Auto Backup remains disabled |
| Android Lint | `lintDebug` | Android API, resource, manifest and code-quality diagnostics |
| Build | `assembleDebug` | Installable debug APK |
| Test APK | `assembleDebugAndroidTest` | Instrumentation test package compiles |
| Emulator | `connectedDebugAndroidTest` | Actual Android runtime UI and feature execution on API 35 emulator |
| Artifact | `verify_apk.py` | APK ZIP structure, package identity and merged network permissions when `aapt` is available, SHA-256 digest |
| CI reporting | `generate_ci_report.py` | Task outcomes, JUnit totals, APK path/hash, lint report references |

## Additional manual acceptance checks recommended before release

- Install and launch on at least one Android 8/9 device and one current Android device.
- Force-stop and relaunch; confirm all maps, documents, tasks and sheets remain.
- Export a backup, clear app data on a test device, import the backup and compare all content.
- Import malformed or unsupported JSON; confirm the existing workspace remains unchanged.
- Use very long topic titles, emoji, Bengali text, RTL text and multi-line notes.
- Open a map with many branches; confirm the central root is visible on first entry and both sides can be scrolled into view.
- Verify selected topic color, note, child/sibling insertion and delete behavior after app relaunch.
- Create a deep tree (10+ levels) and a large tree (1,000+ nodes); profile scrolling and rendering.
- Rotate the device and switch dark/light theme; check dialogs and unsaved changes.
- Test low-storage behavior and failed file-picker destinations.
- Use Android Accessibility Scanner / TalkBack and verify minimum touch targets.
- Run manual offline verification with airplane mode enabled after installation.
- Review privacy policy and exported backup contents before public release.

## Test limitations

The CI emulator run is a repeatable baseline, not a substitute for real-device testing. A green build does not certify usability, accessibility, performance, battery behavior, Play policy compliance or complete feature parity with another app.
