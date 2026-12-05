#!/usr/bin/env python3
"""Bounded, non-destructive Android UI exploration using ADB/UIAutomator."""
from __future__ import annotations
import argparse
import csv
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Any

SAFE_LABELS = [
    re.compile(r"^(mind\s?map|mindmaps?|doc|docs|documents?|todo|to-do|sheet|sheets|mine|settings?|home|back|close|outline|templates?|search|folder|all files|menu|more|previous|next)$", re.I),
]
DENY_LABELS = re.compile(
    r"(exit|quit|delete|remove|clear|trash|purchase|buy|subscribe|upgrade|logout|sign\s*out|restore|backup|sync|export|share|send|submit|confirm|overwrite|reset|erase|format|allow|deny|grant|revoke|pay|checkout|import)",
    re.I,
)
BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")
REDACT = [
    (re.compile(r"(?i)(authorization\s*[:=]\s*bearer\s+)[^\s,;]+"), r"\1[REDACTED]"),
    (re.compile(r"(?i)(\b(?:access[_-]?token|refresh[_-]?token|api[_-]?key|secret|password)\b\s*[:=]\s*)[^\s,;]+"), r"\1[REDACTED]"),
]


def run(cmd: list[str], timeout: int = 45, check: bool = True) -> subprocess.CompletedProcess[str]:
    proc = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          text=True, errors="replace", timeout=timeout)
    if check and proc.returncode:
        raise RuntimeError(f"Command failed ({proc.returncode}): {' '.join(cmd)}\n{proc.stdout[-3000:]}")
    return proc


def adb(*args: str, timeout: int = 45, check: bool = True) -> subprocess.CompletedProcess[str]:
    return run(["adb", *args], timeout=timeout, check=check)


def redact(text: str) -> str:
    for pattern, replacement in REDACT:
        text = pattern.sub(replacement, text)
    return text


def parse_bounds(value: str) -> tuple[int, int] | None:
    match = BOUNDS_RE.fullmatch(value or "")
    if not match:
        return None
    x1, y1, x2, y2 = map(int, match.groups())
    if x2 <= x1 or y2 <= y1:
        return None
    return ((x1 + x2) // 2, (y1 + y2) // 2)


# First-run / blocking dialogs that are safe to dismiss (disposable emulator; permissions are DENIED, never granted).
INTRO_LABELS = re.compile(
    r"^(skip|not now|later|maybe later|no thanks|got it|ok|okay|agree|i agree|agree and continue|accept|accept and continue|continue|enter|enter app|get started|start|done|close|cancel|dismiss|i understand)$",
    re.I,
)
PERMISSION_DENY_IDS = ("permission_deny_button", "permission_deny_and_dont_ask_again_button", "permission_deny_dont_ask_again_button")
PERMISSION_PACKAGES = ("com.google.android.permissioncontroller", "com.android.permissioncontroller", "com.android.packageinstaller")
EXTRA_LABELS: list[re.Pattern[str]] = []


def load_extra_labels(path: Path | None) -> None:
    """Optional dynamic/labels.txt: one exact label per line (e.g. localized tab names). '#' starts a comment."""
    if not path or not path.exists():
        return
    for raw in path.read_text(encoding="utf-8", errors="replace").splitlines():
        line = raw.strip()
        if line and not line.startswith("#"):
            EXTRA_LABELS.append(re.compile("^" + re.escape(line) + "$", re.I))


def _is_nav_label(label: str) -> bool:
    label = label.strip()
    return bool(label) and (any(rx.fullmatch(label) for rx in SAFE_LABELS) or any(rx.fullmatch(label) for rx in EXTRA_LABELS))


def _subtree_text(node: ET.Element) -> str:
    return " ".join(x for n in node.iter("node") for x in (n.attrib.get("text", ""), n.attrib.get("content-desc", "")) if x)


def _area(bounds: str) -> int:
    m = BOUNDS_RE.fullmatch(bounds or "")
    if not m:
        return 0
    x1, y1, x2, y2 = map(int, m.groups())
    return max(0, x2 - x1) * max(0, y2 - y1)


def find_candidates(root: ET.Element) -> list[dict[str, str]]:
    """Safe tap targets, intro/permission dialog dismissers first, then allow-listed navigation.

    Compose often exposes a label on a non-clickable child while the *parent* is clickable, so a labelled node
    borrows its nearest clickable ancestor (if that ancestor is not huge and its subtree has no deny-listed word).
    """
    parent = {child: par for par in root.iter("node") for child in par}
    screen_area = max((_area(n.attrib.get("bounds", "")) for n in root.iter("node")), default=0) or 1
    intro: list[dict[str, str]] = []
    nav: list[dict[str, str]] = []
    seen: set[str] = set()
    for node in root.iter("node"):
        rid = node.attrib.get("resource-id", "")
        pkg = node.attrib.get("package", "")
        labels = [x.strip() for x in (node.attrib.get("text", ""), node.attrib.get("content-desc", "")) if x.strip()]
        kind = None
        label = ""
        if any(rid.endswith(x) for x in PERMISSION_DENY_IDS) and pkg in PERMISSION_PACKAGES + ("",):
            kind, label = "intro", "[permission dialog: deny]"
        else:
            for lb in labels:
                if DENY_LABELS.search(lb):
                    continue
                if INTRO_LABELS.fullmatch(lb):
                    kind, label = "intro", lb
                    break
                if _is_nav_label(lb):
                    kind, label = "nav", lb
                    break
        if not kind:
            continue
        target = node
        while target is not None and target.attrib.get("clickable", "false").lower() != "true":
            target = parent.get(target)
        if target is None:
            continue
        if target is not node:
            if _area(target.attrib.get("bounds", "")) > 0.6 * screen_area or DENY_LABELS.search(_subtree_text(target)):
                continue
        bounds = target.attrib.get("bounds", "")
        center = parse_bounds(bounds)
        if not center or bounds in seen:
            continue
        seen.add(bounds)
        cand = {"label": label, "kind": kind, "resource_id": target.attrib.get("resource-id", "") or rid,
                "class": target.attrib.get("class", ""), "bounds": bounds, "x": str(center[0]), "y": str(center[1])}
        (intro if kind == "intro" else nav).append(cand)
    return intro + nav


def current_focus_package() -> str:
    out = adb("shell", "dumpsys", "window", check=False, timeout=30).stdout
    for line in out.splitlines():
        if "mCurrentFocus" in line:
            m = re.search(r"\s([\w.]+)/[\w.$]+\}", line)
            if m:
                return m.group(1)
    return ""


def dump_ui(out: Path, step: int) -> tuple[Path | None, Path | None, str, list[dict[str, str]], list[dict[str, str]]]:
    xml_remote = "/sdcard/nicemind_window.xml"
    for attempt in range(3):  # 'could not get idle state' happens with animations/ads; retry
        dumped = adb("shell", "uiautomator", "dump", xml_remote, timeout=30, check=False)
        if dumped.returncode == 0 and "ERROR" not in dumped.stdout:
            break
        time.sleep(1.0)
    xml_path = out / "ui_hierarchy" / f"screen_{step:03d}.xml"
    xml_path.parent.mkdir(parents=True, exist_ok=True)
    pulled = adb("pull", xml_remote, str(xml_path), timeout=30, check=False)
    if pulled.returncode != 0 or not xml_path.exists():
        xml_path = None
        root = None
    else:
        try:
            root = ET.parse(xml_path).getroot()
        except Exception:
            root = None
    screenshot = out / "screenshots" / f"screen_{step:03d}.png"
    screenshot.parent.mkdir(parents=True, exist_ok=True)
    # Binary-safe screenshot capture (subprocess text mode corrupts PNG bytes).
    raw = subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=30)
    if raw.returncode == 0 and raw.stdout.startswith(b"\x89PNG"):
        screenshot.write_bytes(raw.stdout)
    else:
        screenshot = None
    candidates: list[dict[str, str]] = []
    controls: list[dict[str, str]] = []
    if root is not None:
        for node in root.iter("node"):
            attrs = node.attrib
            cls = attrs.get("class", "")
            text_value = attrs.get("text", "")
            desc_value = attrs.get("content-desc", "")
            is_control = (
                attrs.get("clickable", "false").lower() == "true"
                or attrs.get("long-clickable", "false").lower() == "true"
                or any(word in cls.lower() for word in ("button", "checkbox", "switch", "tab"))
                or bool(text_value or desc_value)
            )
            if is_control and len(controls) < 5000:
                controls.append({
                    "screen": str(step), "class": cls,
                    "resource_id": attrs.get("resource-id", ""),
                    "text": text_value, "content_desc": desc_value,
                    "clickable": attrs.get("clickable", "false"),
                    "long_clickable": attrs.get("long-clickable", "false"),
                    "enabled": attrs.get("enabled", ""),
                    "selected": attrs.get("selected", ""),
                    "bounds": attrs.get("bounds", ""),
                })
    if root is not None:
        candidates = find_candidates(root)
    if xml_path and xml_path.exists():
        content = xml_path.read_text(encoding="utf-8", errors="replace")
    else:
        content = ""
    # Normalize dynamic bounds/focus/selected to avoid duplicate states caused only by animation.
    signature_text = re.sub(r' bounds="[^"]*"', '', content)
    signature_text = re.sub(r' (?:focused|selected|scrollable)="[^"]*"', '', signature_text)
    digest = hashlib.sha256(signature_text.encode("utf-8")).hexdigest() if content else f"no-ui-{step}"
    return xml_path, screenshot, digest, candidates, controls


def main() -> int:
    ap = argparse.ArgumentParser(description="Explore safe navigation paths in an Android app emulator.")
    ap.add_argument("--apk", default="build/dynamic/app.apk")
    ap.add_argument("--package", default="", help="Override package ID; normally detected with aapt")
    ap.add_argument("--out", default="build/dynamic")
    ap.add_argument("--steps", type=int, default=28)
    ap.add_argument("--settle-seconds", type=float, default=2.5)
    ap.add_argument("--allow-network", action="store_true", help="Leave emulator networking enabled; off by default for safety")
    ap.add_argument("--labels-file", default=str(Path(__file__).with_name("labels.txt")), help="extra exact navigation labels, one per line")
    args = ap.parse_args()
    load_extra_labels(Path(args.labels_file))
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    (out / "screenshots").mkdir(exist_ok=True)
    (out / "ui_hierarchy").mkdir(exist_ok=True)
    steps_limit = max(1, min(args.steps, 80))

    adb("start-server")
    adb("wait-for-device", timeout=120)
    adb("shell", "settings", "put", "global", "window_animation_scale", "0", check=False)
    adb("shell", "settings", "put", "global", "transition_animation_scale", "0", check=False)
    adb("shell", "settings", "put", "global", "animator_duration_scale", "0", check=False)
    if not args.allow_network:
        # Keep the disposable emulator offline by default to avoid app telemetry/exfiltration.
        adb("shell", "svc", "wifi", "disable", check=False)
        adb("shell", "svc", "data", "disable", check=False)
        adb("shell", "settings", "put", "global", "airplane_mode_on", "1", check=False)
        adb("shell", "am", "broadcast", "-a", "android.intent.action.AIRPLANE_MODE", "--ez", "state", "true", check=False)

    package = args.package.strip()
    metadata_text = ""
    metadata = out / "package-info.txt"
    if metadata.exists():
        metadata_text = metadata.read_text(encoding="utf-8", errors="replace")
    if not package:
        match = re.search(r"^package=(.+)$", metadata_text, re.M)
        package = match.group(1).strip() if match else ""
    native_abis_match = re.search(r"^native_abis=(.+)$", metadata_text, re.M)
    native_abis = native_abis_match.group(1).strip() if native_abis_match else "unknown"
    if not package or package == "unknown":
        # The current Nice Mind build package is also recorded by the supplied static scan.
        package = "mind.map.mindmap"

    device_abis = adb("shell", "getprop", "ro.product.cpu.abilist", check=False).stdout.strip()
    install = adb("install", "-r", "-t", args.apk, timeout=240, check=False)
    (out / "install.log").write_text(redact(install.stdout), encoding="utf-8")
    if install.returncode:
        failure_summary = {
            "package": package, "status": "install_failed", "native_abis_in_apk": native_abis,
            "emulator_supported_abis": device_abis, "network_enabled": bool(args.allow_network),
            "install_output": redact(install.stdout[-5000:]),
            "note": "Common causes include unsupported native ABI, split APK requirement, signature/package conflict or Android compatibility restrictions. See install.log.",
        }
        (out / "dynamic-summary.json").write_text(json.dumps(failure_summary, ensure_ascii=False, indent=2), encoding="utf-8")
        (out / "DYNAMIC_REPORT.md").write_text(
            "# Android Dynamic UI Exploration\n\n"
            f"- Package: `{package}`\n- Install status: **FAILED**\n"
            f"- APK native ABIs: `{native_abis}`\n- Emulator ABIs: `{device_abis}`\n\n"
            "## Install output\n\n```text\n" + redact(install.stdout[-5000:]) + "\n```\n\n"
            "See `install.log`. Static/Deep analysis remains available in the separate artifact.\n",
            encoding="utf-8",
        )
        raise RuntimeError("APK install failed; dynamic report and install.log were saved.")

    runtime_info = {
        "package": redact(adb("shell", "dumpsys", "package", package, timeout=60, check=False).stdout),
        "android_release": adb("shell", "getprop", "ro.build.version.release", check=False).stdout.strip(),
        "sdk_level": adb("shell", "getprop", "ro.build.version.sdk", check=False).stdout.strip(),
        "display": adb("shell", "wm", "size", check=False).stdout.strip(),
        "density": adb("shell", "wm", "density", check=False).stdout.strip(),
    }
    (out / "package-info-runtime.txt").write_text(json.dumps(runtime_info, ensure_ascii=False, indent=2), encoding="utf-8")
    launch = adb("shell", "monkey", "-p", package, "-c", "android.intent.category.LAUNCHER", "1", timeout=45, check=False)
    (out / "launch.log").write_text(redact(launch.stdout), encoding="utf-8")
    time.sleep(max(1.0, args.settle_seconds))

    events: list[dict[str, Any]] = []
    all_controls: list[dict[str, str]] = []
    visited_actions: set[tuple[str, str]] = set()
    state_visits: dict[str, int] = {}
    current_step = 0
    back_count = 0
    shot = 0
    relaunches = 0
    snap = None
    while current_step < steps_limit:
        focus = current_focus_package()
        if focus and focus != package and not focus.startswith(PERMISSION_PACKAGES) and relaunches < 3:
            relaunches += 1
            adb("shell", "monkey", "-p", package, "-c", "android.intent.category.LAUNCHER", "1", timeout=45, check=False)
            time.sleep(max(1.0, args.settle_seconds))
            events.append({"step": current_step, "action": "relaunch_app", "label": f"focus was '{focus}'"})
            snap = None
        if snap is None:
            snap = dump_ui(out, shot)
            shot += 1
            all_controls.extend(snap[4])
        xml_path, screenshot, digest, candidates, controls = snap
        snap = None
        state_visits[digest] = state_visits.get(digest, 0) + 1
        selected = None
        for cand in candidates:
            action_key = (digest, cand["bounds"] + "|" + (cand.get("resource_id") or cand["label"]))
            if action_key not in visited_actions:
                selected = (cand, action_key)
                break
        if selected:
            cand, action_key = selected
            visited_actions.add(action_key)
            events.append({
                "step": current_step, "action": "dismiss_dialog_tap" if cand.get("kind") == "intro" else "safe_navigation_tap",
                "label": cand["label"], "resource_id": cand["resource_id"], "bounds": cand["bounds"],
                "screen_hash": digest, "screenshot": str(screenshot.relative_to(out)) if screenshot else None,
                "ui_xml": str(xml_path.relative_to(out)) if xml_path else None,
            })
            adb("shell", "input", "tap", cand["x"], cand["y"], timeout=15, check=False)
            time.sleep(max(1.0, args.settle_seconds))
            current_step += 1
            back_count = 0
            continue

        # Nothing tappable on the very first screen (still loading / custom Canvas UI): wait and re-read.
        # Pressing Back here would just exit the app.
        if not any(e.get("action") in ("safe_navigation_tap", "dismiss_dialog_tap") for e in events):
            if state_visits[digest] <= 3:
                time.sleep(3.0)
                snap = dump_ui(out, shot)
                shot += 1
                all_controls.extend(snap[4])
                continue
            break
        # No unvisited safe control here: go back (up to 3 times in a row) to reach earlier screens.
        if back_count >= 3 or current_step >= steps_limit - 1:
            break
        before = digest
        adb("shell", "input", "keyevent", "4", timeout=15, check=False)
        time.sleep(1.5)
        snap = dump_ui(out, shot)
        shot += 1
        all_controls.extend(snap[4])
        events.append({"step": current_step, "action": "android_back", "from_hash": before, "to_hash": snap[2]})
        current_step += 1
        back_count += 1
        if snap[2] == before:
            break

    # Capture the app process log before force-stop; avoid exporting the whole device log when possible.
    pid = adb("shell", "pidof", package, check=False).stdout.strip().split()
    if pid:
        log_parts = []
        for process_id in pid:
            log_parts.append(adb("logcat", "-d", "-v", "time", "--pid", process_id, timeout=60, check=False).stdout)
        log = "\n".join(log_parts)
    else:
        log = adb("logcat", "-d", "-v", "time", "-t", "800", timeout=60, check=False).stdout
    (out / "logcat.txt").write_text(redact(log), encoding="utf-8", errors="replace")
    adb("shell", "am", "force-stop", package, check=False)

    with (out / "screen_controls.csv").open("w", encoding="utf-8", newline="") as f:
        fields = ["screen", "class", "resource_id", "text", "content_desc", "clickable", "long_clickable", "enabled", "selected", "bounds"]
        writer = csv.DictWriter(f, fieldnames=fields)
        writer.writeheader()
        writer.writerows(all_controls)

    with (out / "events.jsonl").open("w", encoding="utf-8") as f:
        for event in events:
            f.write(json.dumps(event, ensure_ascii=False) + "\n")
    with (out / "events.csv").open("w", encoding="utf-8", newline="") as f:
        fields = ["step", "action", "label", "resource_id", "bounds", "screen_hash", "screenshot", "ui_xml", "from_hash", "to_hash"]
        writer = csv.DictWriter(f, fieldnames=fields)
        writer.writeheader()
        for event in events:
            writer.writerow({key: event.get(key, "") for key in fields})

    screens = sorted((out / "screenshots").glob("screen_*.png"))
    hierarchies = sorted((out / "ui_hierarchy").glob("screen_*.xml"))
    summary = {
        "package": package,
        "native_abis_in_apk": native_abis,
        "emulator_supported_abis": device_abis,
        "network_enabled": bool(args.allow_network),
        "steps_limit": steps_limit,
        "recorded_events": len(events),
        "screenshots": len(screens),
        "ui_hierarchies": len(hierarchies),
        "unique_screen_signatures": len(state_visits),
        "safe_navigation_only": True,
        "actions_not_performed": ["delete", "remove", "purchase", "subscribe", "login", "logout", "upload", "export", "share", "backup", "restore", "permission_grant"],
        "note": "UI exploration is heuristic and bounded. It does not prove every feature works and does not bypass login, paywalls, TLS, or runtime permissions.",
    }
    (out / "dynamic-summary.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf-8")
    lines = [
        "# Android Dynamic UI Exploration", "",
        f"- Package: `{package}`",
        f"- APK native ABIs: `{native_abis}`",
        f"- Emulator ABIs: `{device_abis}`",
        f"- Emulator network enabled: `{bool(args.allow_network)}`",
        f"- Max exploration steps: {steps_limit}",
        f"- Recorded navigation events: {len(events)}",
        f"- Screenshots: {len(screens)}",
        f"- UI hierarchy XML files: {len(hierarchies)}",
        f"- Visible control/text records: {len(all_controls)} (`screen_controls.csv`)",
        f"- Unique screen signatures: {len(state_visits)}", "",
        "## Recorded navigation actions", "",
    ]
    for event in events:
        if event.get("action") in ("safe_navigation_tap", "dismiss_dialog_tap"):
            tag = " [dialog dismissed]" if event["action"] == "dismiss_dialog_tap" else ""
            lines.append(f"- Step {event['step']}: **{event['label']}**{tag} (`{event.get('resource_id') or 'no resource-id'}`)")
        elif event.get("action") == "relaunch_app":
            lines.append(f"- Step {event['step']}: app relaunched ({event['label']})")
        else:
            lines.append(f"- Step {event['step']}: Android Back navigation")
    lines += [
        "", "## Safety and limitations", "",
        "- The explorer only taps a strict allowlist of navigation labels such as Mind Map, Doc, Todo, Sheet, Mine, Settings, Search, Folder, Outline, Template, Menu and Back.",
        "- Destructive, financial, account, data-transfer and permission actions are not automatically selected.",
        "- Screens requiring sign-in, subscription, backend access, a runtime permission or user content may remain untested.",
        "- UIAutomator may not expose every custom Canvas/Compose drawing control; screenshots are retained for manual inspection.",
        "- Emulator networking is disabled by default. Manual workflow runs can explicitly enable it; network-dependent features may not work while offline.",
        "- Runtime logs are redacted for common token/secret patterns, but review artifacts before sharing publicly.",
    ]
    (out / "DYNAMIC_REPORT.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print((out / "DYNAMIC_REPORT.md").read_text(encoding="utf-8"))
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"DYNAMIC ERROR: {exc}", file=sys.stderr)
        raise SystemExit(2)
