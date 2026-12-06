#!/usr/bin/env python3
"""Create a portable markdown/JSON CI report, even after a failed task."""
from pathlib import Path
from datetime import datetime, timezone
import hashlib
import json
import os
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "ci-report"
OUT.mkdir(exist_ok=True)

statuses = []
status_file = OUT / "task-status.tsv"
if status_file.exists():
    for line in status_file.read_text(encoding="utf-8", errors="replace").splitlines():
        parts = line.split("\t")
        if len(parts) >= 4:
            statuses.append({"task": parts[0], "status": parts[1], "exit_code": parts[2], "duration_seconds": parts[3]})

results = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0, "xml_files": 0}
for xml_path in list((ROOT / "app/build/test-results").rglob("TEST-*.xml")) + list((ROOT / "app/build/outputs/androidTest-results").rglob("*.xml")):
    try:
        root = ET.parse(xml_path).getroot()
        results["tests"] += int(root.attrib.get("tests", 0))
        results["failures"] += int(root.attrib.get("failures", 0))
        results["errors"] += int(root.attrib.get("errors", 0))
        results["skipped"] += int(root.attrib.get("skipped", 0))
        results["xml_files"] += 1
    except (ET.ParseError, OSError, ValueError):
        pass

def describe_apks(directory):
    paths = sorted(directory.glob("*.apk")) if directory.exists() else []
    return [{
        "file": str(apk.relative_to(ROOT)),
        "size_bytes": apk.stat().st_size,
        "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
    } for apk in paths]

apks = describe_apks(ROOT / "app/build/outputs/apk/debug")
test_apks = describe_apks(ROOT / "app/build/outputs/apk/androidTest/debug")

lint_paths = [str(p.relative_to(ROOT)) for p in (ROOT / "app/build/reports").glob("lint-results-debug.*")] if (ROOT / "app/build/reports").exists() else []
if not any(row["task"] == "Instrumented UI tests" for row in statuses):
    statuses.append({"task": "Instrumented UI tests", "status": "NOT RUN", "exit_code": "n/a", "duration_seconds": "0"})
failures = [row for row in statuses if row["status"] != "PASS"]
overall = "PASS" if statuses and not failures and results["failures"] == 0 and results["errors"] == 0 else "CHECK REQUIRED"

meta = {
    "project": "MindNest Android",
    "generated_at_utc": datetime.now(timezone.utc).isoformat(),
    "git_sha": os.getenv("GITHUB_SHA", "local"),
    "run_number": os.getenv("GITHUB_RUN_NUMBER", "local"),
    "ref": os.getenv("GITHUB_REF", "local"),
    "overall": overall,
    "tasks": statuses,
    "test_summary": results,
    "debug_apks": apks,
    "instrumentation_test_apks": test_apks,
    "lint_reports": lint_paths,
}
(OUT / "summary.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")

lines = [
    "# MindNest Android CI Report", "", f"**Overall:** {overall}", "",
    f"- Generated: {meta['generated_at_utc']}", f"- Commit: `{meta['git_sha']}`", f"- Workflow run: `{meta['run_number']}`", f"- Ref: `{meta['ref']}`", "",
    "## Build and quality tasks", "", "| Task | Result | Exit code | Duration (s) |", "|---|---:|---:|---:|"
]
for row in statuses:
    lines.append(f"| {row['task']} | {row['status']} | {row['exit_code']} | {row['duration_seconds']} |")
lines += ["", "## Test summary", "", f"- Test cases discovered: {results['tests']}", f"- Failures: {results['failures']}", f"- Errors: {results['errors']}", f"- Skipped: {results['skipped']}", f"- XML report files: {results['xml_files']}", "", "## Debug APKs", ""]
if apks:
    for apk in apks:
        lines.append(f"- `{apk['file']}` — {apk['size_bytes']} bytes — SHA-256 `{apk['sha256']}`")
else:
    lines.append("- No APK was produced. Review the build logs.")
lines += ["", "## Instrumentation Test APKs", ""]
if test_apks:
    for apk in test_apks:
        lines.append(f"- `{apk['file']}` — {apk['size_bytes']} bytes — SHA-256 `{apk['sha256']}`")
else:
    lines.append("- No instrumentation test APK was produced.")
lines += ["", "## Lint reports", ""]
lines.extend([f"- `{p}`" for p in lint_paths] or ["- No lint report was generated."])
lines += ["", "## Test and build logs", "", "See `logs/` for task logs, `dependencies-debugRuntimeClasspath.txt` for the resolved dependency tree, and Gradle's XML/HTML reports for individual diagnostics.", "", "## Interpretation", "", "A green CI result means the configured automated checks passed on the selected GitHub-hosted Android emulator. It does not replace testing on physical phones, accessibility review, battery/performance profiling, or manual acceptance testing."]
(OUT / "CI_REPORT.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
print(OUT / "CI_REPORT.md")
