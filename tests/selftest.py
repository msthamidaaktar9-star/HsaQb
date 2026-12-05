#!/usr/bin/env python3
"""Offline self-test with synthetic fixtures. Fails loudly if the analyzer scripts regress.

Run: python3 tests/selftest.py   (no JADX/Apktool/emulator needed)
"""
from __future__ import annotations

import csv
import importlib.util
import json
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "analyzer"))
import common  # noqa: E402


def load(name: str, path: Path):
    spec = importlib.util.spec_from_file_location(name, path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def check(cond: bool, msg: str) -> None:
    print(("PASS " if cond else "FAIL ") + msg)
    if not cond:
        raise SystemExit(1)


def write(p: Path, text: str) -> None:
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text, encoding="utf-8")


def rows(p: Path) -> list[dict]:
    with p.open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f))


def test_common() -> None:
    c = common.keyword_counts(["val main = mainView; mindMapNode(); Mind Map", "wi-fi QR code google_drive"],
                              ["ai", "node", "mind map", "wi-fi", "qr code", "google drive"])
    check("ai" not in c, "keyword 'ai' does not match 'main'")
    check(c.get("mind map") == 2 and c.get("node") == 1, "camelCase / phrase matching works")
    check(c.get("wi-fi") == 1 and c.get("qr code") == 1 and c.get("google drive") == 1, "multi-word keywords work")
    check(common.dotted("smali_classes2/mind/map/B.smali") == "mind.map.B", "smali path -> dotted class")
    check(common.obfuscation_ratio(["a", "b", "Main"]) > 0.6, "obfuscation ratio detects short names")


def test_deep_scan(tmp: Path) -> None:
    jadx, apk, out = tmp / "jadx", tmp / "apktool", tmp / "out"
    write(apk / "AndroidManifest.xml",
          '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="mind.map.mindmap">'
          '<application><activity android:name=".MainActivity"/></application></manifest>')
    write(jadx / "sources/mind/map/mindmap/MainActivity.java", """package mind.map.mindmap;
public class MainActivity {
    public void openNode(View v) {
        v.setOnClickListener(x);
        if (a) { startActivity(new Intent(this, Other.class)); }
        else if (b) {
            helper();
        }
    }
    void helper() { openNode(null); }
}
""")
    write(jadx / "sources/androidx/core/Lib.java", "package androidx.core;\npublic class Lib { void z(View v){ v.setOnClickListener(q); } }\n")
    write(jadx / "sources/zz/Foo.java", "package zz;\npublic class Foo { void run(){ new Intent(); } }\n")
    write(apk / "smali/mind/map/mindmap/MainActivity.smali",
          ".class public Lmind/map/mindmap/MainActivity;\n.method public openNode(Landroid/view/View;)V\n"
          "    invoke-virtual {v0, v1}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V\n"
          "    invoke-virtual {p0, v2}, Lmind/map/mindmap/MainActivity;->helper()V\n.end method\n")
    write(apk / "smali/androidx/core/Lib.smali",
          ".class public Landroidx/core/Lib;\n.method public z()V\n"
          "    invoke-virtual {v0, v1}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V\n.end method\n")
    r = subprocess.run([sys.executable, str(ROOT / "analyzer/deep_scan.py"), "--source", str(jadx), "--apktool", str(apk), "--out", str(out)],
                       capture_output=True, text=True)
    check(r.returncode == 0, "deep_scan.py runs without crashing\n" + r.stdout + r.stderr)
    data = json.loads((out / "deep_findings.json").read_text(encoding="utf-8"))
    check(data["app_prefixes"] == ["mind.map"], f"app prefix derived from manifest ({data['app_prefixes']})")
    check(data["method_records_heuristic"] >= 2, "method records found (regression guard)")
    check(data["library_source_files_skipped"] == 1 and data["library_smali_files_skipped"] == 1, "library files skipped")
    calls = rows(out / "callsite_evidence.csv")
    check(calls and all(x["bucket"] != "library" for x in calls) and calls[0]["bucket"] == "app", "java click rows: app first, no library")
    check(not any("androidx" in x["class"] for x in rows(out / "smali_click_events.csv")), "smali click rows exclude androidx")
    edges = rows(out / "method_call_edges.csv")
    check(any(e["caller_method"] == "openNode" and e["callee_method_name"] == "helper" for e in edges), "name-match call edge found")
    check(not any(e["caller_method"] in ("if", "else") for e in edges), "'else if' is not treated as a method")
    check(data["source_level_call_edges_skipped_due_to_obfuscation"] is False, "readable names keep source-level edges")


def test_explore() -> None:
    ex = load("explore", ROOT / "dynamic/explore.py")
    xml = """<hierarchy><node class="Root" clickable="false" bounds="[0,0][1000,2000]" package="p">
      <node class="Row" clickable="true" bounds="[0,1800][250,2000]" package="p">
        <node class="Text" text="Mind Map" clickable="false" bounds="[10,1810][240,1990]" package="p"/>
      </node>
      <node class="Row" clickable="true" bounds="[250,1800][500,2000]" package="p">
        <node class="Text" text="Doc" clickable="false" bounds="[260,1810][490,1990]" package="p"/>
        <node class="Text" text="Delete" clickable="false" bounds="[260,1810][490,1990]" package="p"/>
      </node>
      <node class="Btn" text="Skip" clickable="true" bounds="[600,100][900,200]" package="p"/>
      <node class="Btn" text="Export" clickable="true" bounds="[600,300][900,400]" package="p"/>
      <node class="Btn" text="Todo" clickable="false" bounds="[600,500][900,600]" package="p"/>
      <node class="Btn" resource-id="com.android.permissioncontroller:id/permission_deny_button" text="Don't allow" clickable="true" bounds="[100,900][500,1000]" package="com.google.android.permissioncontroller"/>
    </node></hierarchy>"""
    cands = ex.find_candidates(ET.fromstring(xml))
    labels = [c["label"] for c in cands]
    check("Mind Map" in labels, "Compose-style label borrows clickable parent")
    check("Doc" not in labels, "parent whose subtree contains 'Delete' is refused")
    check("Export" not in labels, "deny-listed label never tapped")
    check("Todo" not in labels, "non-clickable label without clickable ancestor ignored")
    check(labels[:2] == ["[permission dialog: deny]", "Skip"] or labels[0].startswith("[permission") or labels[0] == "Skip",
          "dialog dismissers come before navigation")
    check(not any("allow" in l.lower() and "[permission" not in l for l in labels), "permissions are denied, never granted")
    gate = ET.fromstring('<hierarchy><node class="R" bounds="[0,0][1000,2000]" package="p" clickable="false">'
                         '<node class="T" text="Enter" clickable="true" bounds="[10,1900][990,1990]" package="p"/>'
                         '<node class="T" text="Exit" clickable="true" bounds="[400,1990][600,2000]" package="p"/></node></hierarchy>')
    gl = [c["label"] for c in ex.find_candidates(gate)]
    check(gl == ["Enter"], f"consent gate: taps Enter, never Exit ({gl})")


def test_apktool_yml(tmp: Path) -> None:
    run = load("run_mod2", ROOT / "analyzer/run.py")
    write(tmp / "dec/apktool.yml", "sdkInfo:\n  minSdkVersion: 23\n  targetSdkVersion: 35\nversionInfo:\n  versionCode: 144\n  versionName: 11.6.0\n")
    write(tmp / "dec/AndroidManifest.xml", '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="a.b"><application/></manifest>')
    m = run.read_decoded_manifest(tmp / "dec")
    check((m["version_name"], m["version_code"], m["min_sdk"], m["target_sdk"]) == ("11.6.0", "144", "23", "35"), "version/SDK read from apktool.yml")


def test_run_features() -> None:
    run = load("run_mod", ROOT / "analyzer/run.py")
    rules = json.loads((ROOT / "analyzer/feature_rules.json").read_text(encoding="utf-8"))
    feats = run.feature_candidates(["class MainView { void maintain() {} }"], ["Settings"], rules)
    check(not any(f["feature"].startswith("AI") for f in feats), "'maintain'/'main' no longer trigger AI feature")
    feats = run.feature_candidates(["fun addChildTopic(node: MindNode) {}", "exportOpml(); exportMarkdown()"], ["Mind Map"], rules)
    names = {f["feature"]: f for f in feats}
    check("Mind Map / Node Editor" in names and "Import / Export" in names, "real feature evidence detected")


def main() -> int:
    with tempfile.TemporaryDirectory() as td:
        test_common()
        test_deep_scan(Path(td))
        test_explore()
        test_apktool_yml(Path(td))
        test_run_features()
    print("ALL SELF-TESTS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
