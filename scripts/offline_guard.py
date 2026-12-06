#!/usr/bin/env python3
"""Fail CI if the app accidentally gains network permissions or cloud SDKs."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
manifest = ROOT / "app/src/main/AndroidManifest.xml"
gradle = ROOT / "app/build.gradle.kts"
source = ROOT / "app/src/main"
errors = []

manifest_text = manifest.read_text(encoding="utf-8")
for permission in ("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
                   "android.permission.WRITE_EXTERNAL_STORAGE", "android.permission.READ_EXTERNAL_STORAGE",
                   "android.permission.MANAGE_EXTERNAL_STORAGE"):
    if permission in manifest_text:
        errors.append(f"Forbidden permission in AndroidManifest.xml: {permission}")
if not re.search(r'android:allowBackup="false"', manifest_text):
    errors.append("android:allowBackup must remain false for the local-only privacy policy")

gradle_text = gradle.read_text(encoding="utf-8").lower()
for dependency in ("firebase", "google-services", "play-services-drive", "retrofit", "okhttp", "ktor-client"):
    if dependency in gradle_text:
        errors.append(f"Cloud/network dependency found in app Gradle file: {dependency}")

network_patterns = [r"\bOkHttpClient\b", r"\bRetrofit\b", r"\bFirebase[A-Za-z]*\b",
                    r"\bHttpURLConnection\b", r"\bSocket\s*\("]
for path in source.rglob("*.kt"):
    text = path.read_text(encoding="utf-8")
    for pattern in network_patterns:
        if re.search(pattern, text):
            errors.append(f"Network API pattern {pattern} found in {path.relative_to(ROOT)}")

if errors:
    print("OFFLINE POLICY CHECK: FAIL")
    for error in errors:
        print(f"- {error}")
    sys.exit(1)

print("OFFLINE POLICY CHECK: PASS")
print("- No INTERNET or network-state permission")
print("- No cloud/network SDK dependency declared")
print("- Android Auto Backup remains disabled")
print("- User-selected file access is delegated to Android Storage Access Framework")
