#!/usr/bin/env python3
"""Verify APK structure, package identity, and the offline permission policy."""
from pathlib import Path
import hashlib
import os
import shutil
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
REPORT = ROOT / "ci-report"
REPORT.mkdir(exist_ok=True)
DEBUG_DIR = ROOT / "app/build/outputs/apk/debug"
TEST_DIR = ROOT / "app/build/outputs/apk/androidTest/debug"
apks = [(p, "com.mindnest.app") for p in sorted(DEBUG_DIR.glob("*.apk"))] if DEBUG_DIR.exists() else []
test_apks = [(p, None) for p in sorted(TEST_DIR.glob("*.apk"))] if TEST_DIR.exists() else []
if not apks:
    print("APK verification: no debug APK found")
    with (REPORT / "task-status.tsv").open("a", encoding="utf-8") as f:
        f.write("APK structural verification\tNOT RUN\t1\t0\n")
    sys.exit(1)

sdk = Path(os.environ.get("ANDROID_HOME", os.environ.get("ANDROID_SDK_ROOT", "")))
aapt = shutil.which("aapt")
apksigner = shutil.which("apksigner")
if sdk.exists():
    build_tools = sorted((sdk / "build-tools").glob("*"), reverse=True)
    if not aapt:
        candidates = [directory / "aapt" for directory in build_tools if (directory / "aapt").exists()]
        aapt = str(candidates[0]) if candidates else None
    if not apksigner:
        candidates = [directory / "apksigner" for directory in build_tools if (directory / "apksigner").exists()]
        apksigner = str(candidates[0]) if candidates else None

lines = []
failed = False
for apk, expected_package in apks + test_apks:
    try:
        with zipfile.ZipFile(apk) as archive:
            names = set(archive.namelist())
            required = {"AndroidManifest.xml", "classes.dex", "resources.arsc"}
            missing = required - names
            if missing:
                failed = True
                lines.append(f"FAIL {apk.name}: missing {', '.join(sorted(missing))}")
            else:
                lines.append(f"PASS {apk.name}: valid APK ZIP structure ({apk.stat().st_size} bytes)")
    except (zipfile.BadZipFile, OSError) as exc:
        failed = True
        lines.append(f"FAIL {apk.name}: invalid APK archive: {exc}")
        continue

    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    lines.append(f"SHA-256 {apk.name}: {digest}")
    if apksigner:
        signature = subprocess.run([apksigner, "verify", "--verbose", str(apk)], text=True, capture_output=True)
        if signature.returncode != 0:
            failed = True
            lines.append(f"FAIL APK signature verification: {signature.stderr.strip() or signature.stdout.strip()}")
        else:
            lines.append("PASS APK signature verification")
    else:
        lines.append("INFO apksigner unavailable; signature check skipped")
    if aapt:
        result = subprocess.run([aapt, "dump", "badging", str(apk)], text=True, capture_output=True)
        if result.returncode != 0:
            failed = True
            lines.append(f"FAIL package metadata: {result.stderr.strip() or 'aapt badging failed'}")
        else:
            package_line = next((line for line in result.stdout.splitlines() if line.startswith("package:")), "")
            if expected_package and f"name='{expected_package}'" not in package_line:
                failed = True
                lines.append(f"FAIL package metadata: expected {expected_package}; got {package_line}")
            else:
                lines.append(f"PASS package metadata: {package_line or 'test package metadata found'}")
        if expected_package:
            permissions = subprocess.run([aapt, "dump", "permissions", str(apk)], text=True, capture_output=True)
            if permissions.returncode != 0:
                failed = True
                lines.append("FAIL could not inspect merged APK permissions")
            elif "android.permission.INTERNET" in permissions.stdout or "android.permission.ACCESS_NETWORK_STATE" in permissions.stdout:
                failed = True
                lines.append("FAIL offline policy: APK requests a network permission")
            else:
                lines.append("PASS offline policy: no INTERNET or ACCESS_NETWORK_STATE permission in APK")
    else:
        lines.append("INFO aapt unavailable; package/merged-permission checks skipped")

(REPORT / "apk-verification.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
with (REPORT / "task-status.tsv").open("a", encoding="utf-8") as f:
    f.write(f"APK structural verification\t{'FAIL' if failed else 'PASS'}\t{1 if failed else 0}\t0\n")
print("\n".join(lines))
sys.exit(1 if failed else 0)
