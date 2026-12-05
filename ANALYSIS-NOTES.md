# Analysis notes

## Supplied input

The supplied `Nice Mind [11.6.0].zip` is an APK-root ZIP: it contains `AndroidManifest.xml`, `resources.arsc`, and `classes.dex`, `classes2.dex`, `classes3.dex` at its archive root rather than a Gradle source tree. A normal Android Gradle build cannot recreate the original application from this file.

## Two analysis methods

1. **Static + Deep Code Analysis:** JADX emits Java-like source; Apktool decodes Manifest, resources and Smali. Python scans UI IDs, event listener locations, navigation clues, SDK markers, storage, endpoints and heuristic call edges.
2. **Dynamic Emulator Exploration:** a temporary test APK is installed on a disposable GitHub-hosted Android Emulator. UIAutomator captures safe navigation screens, screenshots, hierarchy XML, runtime package information and logs.

For the raw APK-root ZIP, the Dynamic method repacks entries and applies a temporary debug signature. The result is not the original signed app and is only intended for the isolated test emulator.

## Evidence grading

- **Manifest evidence:** component/permission actually declared in the decoded manifest.
- **Resource evidence:** layout, string, asset or resource ID exists; does not prove it is visible in every state.
- **Decompiled-code evidence:** class/method/listener/navigation/SDK symbol exists in JADX or Smali output.
- **Call-edge clue:** method name match in a heuristically extracted method body; not a verified bytecode call graph.
- **Runtime observation:** a screen was actually captured in the test emulator; does not prove every button or backend flow works.
- **Feature candidate:** keyword/symbol match only; candidate until manually verified.

## Limitations

JADX output may be incomplete or obfuscated. Compose/Canvas UI may not appear as XML. Dynamic exploration is bounded and uses a strict navigation allowlist; it avoids destructive, financial, account, data-transfer and permission-grant actions. It does not bypass authentication, subscription checks, certificate pinning or TLS. Server-side and remote-config-controlled functionality may remain inaccessible.
