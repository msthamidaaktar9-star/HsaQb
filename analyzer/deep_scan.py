#!/usr/bin/env python3
"""Heuristic deep scan of JADX and Apktool output: events, routes, calls, SDKs and storage."""
from __future__ import annotations
import argparse
import collections
import csv
import json
import re
import sys
from pathlib import Path
from typing import Any
from urllib.parse import urlsplit

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common  # noqa: E402

JAVA_METHOD = re.compile(
    r"^\s*(?:(?:public|protected|private|static|final|synchronized|native|abstract|open|override|suspend|inline|internal|operator|tailrec)\s+)*"
    r"(?:[\w.$<>?,\[\]]+\s+)+(?P<name>[A-Za-z_$][\w$]*)\s*\([^;{}]*\)\s*(?:throws\s+[\w., ]+\s*)?\{"
)
KOTLIN_METHOD = re.compile(r"^\s*(?:(?:public|private|protected|internal|open|override|suspend|inline|tailrec)\s+)*fun\s+(?:<[^>]+>\s*)?(?P<name>[A-Za-z_$][\w$]*)\s*\(")
CLASS_RE = re.compile(r"\b(?:class|interface|enum|object|record)\s+([A-Za-z_$][\w$]*)")
CALL_PATTERNS = {
    "Android View click": re.compile(r"setOnClickListener\s*\("),
    "Kotlin onClick lambda": re.compile(r"onClick\s*=\s*\{"),
    "Compose clickable": re.compile(r"\.clickable\s*(?:\(|\{)"),
    "Compose combinedClickable": re.compile(r"\.combinedClickable\s*(?:\(|\{)"),
    "Long click": re.compile(r"setOnLongClickListener\s*\("),
    "Menu selection": re.compile(r"onOptionsItemSelected\s*\("),
}
NAV_PATTERNS = {
    "startActivity": re.compile(r"\bstartActivity(?:ForResult)?\s*\("),
    "Intent": re.compile(r"\bIntent\s*\("),
    "NavController navigate": re.compile(r"\bnavigate\s*\("),
    "Fragment transaction": re.compile(r"\b(?:beginTransaction|replace|addToBackStack)\s*\("),
    "ViewPager/Tab navigation": re.compile(r"\b(?:ViewPager2?|TabLayout|FragmentStateAdapter)\b"),
    "Compose NavHost": re.compile(r"\b(?:NavHost|composable\s*\(|rememberNavController)\b"),
}
INTEGRATIONS = {
    "HTTP/network": [r"okhttp", r"retrofit", r"\bktor\b", r"HttpURLConnection", r"Cronet", r"WebSocket"],
    "WebView": [r"\bWebView\b", r"addJavascriptInterface", r"setJavaScriptEnabled"],
    "Firebase": [r"com\.google\.firebase", r"FirebaseAnalytics", r"FirebaseMessaging"],
    "Google Drive": [r"DriveFile", r"com\.google\.api\.services\.drive", r"GoogleSignIn"],
    "OneDrive/Microsoft Graph": [r"OneDrive", r"GraphServiceClient", r"microsoft\.graph"],
    "Billing/subscription": [r"BillingClient", r"com\.android\.billingclient", r"ProductDetails", r"PurchaseHistoryRecord"],
    "AI/LLM": [r"deepseek", r"openai", r"chat/completions", r"generativeai", r"(?-i:\bGemini\b)", r"anthropic", r"(?-i:\bLLM\b)", r"\bsystem_prompt\b"],
    "OCR/vision": [r"TextRecognizer", r"MlKit", r"Tesseract", r"recognizeText", r"(?-i:\bOCR\b)"],
    "Image processing": [r"BitmapFactory", r"ImageDecoder", r"CropImage", r"Glide", r"Coil"],
}
STORAGE = {
    "SharedPreferences": [r"SharedPreferences", r"getSharedPreferences"],
    "Room database": [r"androidx\.room", r"@Database", r"Room\.databaseBuilder"],
    "SQLite": [r"SQLiteDatabase", r"SQLiteOpenHelper"],
    "DataStore": [r"DataStore", r"PreferencesDataStore"],
    "File/URI access": [r"ContentResolver", r"openInputStream", r"FileProvider", r"DocumentFile", r"ACTION_OPEN_DOCUMENT"],
    "WorkManager/jobs": [r"WorkManager", r"CoroutineWorker", r"JobScheduler", r"AlarmManager"],
}
SECURITY = {
    "WebView JavaScript enabled": [r"setJavaScriptEnabled\s*\(\s*true"],
    "WebView JS bridge": [r"addJavascriptInterface\s*\("],
    "WebView file access": [r"setAllowFileAccess\s*\(\s*true"],
    "Cleartext HTTP opt-in": [r"usesCleartextTraffic\s*=\s*\"true\"", r"cleartextTrafficPermitted=\"true\""],
    "TLS trust customization": [r"X509TrustManager", r"HostnameVerifier", r"onReceivedSslError"],
}


NOT_METHODS = {"if", "for", "while", "switch", "catch", "return", "new", "else", "synchronized", "when", "throw", "try"}


def extract_method_body(lines: list[str], start: int, max_lines: int = 250) -> tuple[str, int]:
    """Approximate Java/Kotlin method block by balancing braces."""
    collected: list[str] = []
    depth = 0
    opened = False
    for idx in range(start, min(len(lines), start + max_lines)):
        line = lines[idx]
        collected.append(line)
        # This is intentionally heuristic; strings/comments can contain braces.
        opens = line.count("{")
        closes = line.count("}")
        if opens:
            opened = True
        depth += opens - closes
        if opened and depth <= 0:
            return "\n".join(collected), idx + 1
    return "\n".join(collected), min(len(lines), start + max_lines)


def find_method_records(source_files: list[Path], root: Path, prefixes: list[str]) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    methods: list[dict[str, Any]] = []
    events: list[dict[str, Any]] = []
    for fp in source_files:
        try:
            text = fp.read_text(encoding="utf-8", errors="replace")
        except Exception:
            continue
        lines = text.splitlines()
        classes = CLASS_RE.findall(text)
        class_name = classes[0] if classes else fp.stem
        rel = str(fp.relative_to(root))
        bucket = common.classify(rel, prefixes)
        for idx, line in enumerate(lines):
            match = JAVA_METHOD.match(line) or KOTLIN_METHOD.match(line)
            if match and match.group("name") not in NOT_METHODS:
                name = match.group("name")
                body, end_line = extract_method_body(lines, idx)
                methods.append({
                    "class": class_name, "method": name, "file": rel, "bucket": bucket,
                    "start_line": idx + 1, "end_line": end_line,
                    "body": body,
                })
            for label, pattern in CALL_PATTERNS.items():
                if pattern.search(line):
                    events.append({
                        "event_pattern": label, "class": class_name, "bucket": bucket,
                        "file": rel, "line": idx + 1,
                        "context": " | ".join(x.strip() for x in lines[max(0, idx - 2):min(len(lines), idx + 5)] if x.strip())[:1800],
                    })
    return methods, events


def evidence_by_pattern(text: str, patterns: list[str]) -> list[str]:
    hits = []
    for pattern in patterns:
        if re.search(pattern, text, re.I):
            hits.append(pattern)
    return hits



def scan_smali(smali_files: list[Path], root: Path, prefixes: list[str]) -> tuple[list[dict[str, Any]], list[dict[str, Any]], list[dict[str, Any]]]:
    """Extract low-level DEX/Smali event, navigation and invoke-reference evidence."""
    event_rows: list[dict[str, Any]] = []
    navigation_rows: list[dict[str, Any]] = []
    call_edges: list[dict[str, Any]] = []
    event_patterns = {
        "View click listener": re.compile(r"->setOnClickListener\("),
        "View long-click listener": re.compile(r"->setOnLongClickListener\("),
        "Menu item listener": re.compile(r"->setOnMenuItemClickListener\("),
        "Compose clickable symbol": re.compile(r"clickable|combinedClickable", re.I),
    }
    navigation_patterns = {
        "Activity launch": re.compile(r"->startActivity(?:ForResult)?\("),
        "Intent creation": re.compile(r"Landroid/content/Intent;-><init>\("),
        "Navigation component": re.compile(r"Landroidx/navigation/NavController;->navigate\("),
        "Fragment transaction": re.compile(r"Landroidx/fragment/app/FragmentTransaction;->(?:replace|add|commit)\("),
        "ViewPager/Tab adapter": re.compile(r"ViewPager2?|TabLayout|FragmentStateAdapter"),
    }
    class_re = re.compile(r"^\.class .*? L([^;]+);")
    method_re = re.compile(r"^\.method .*? ([^ (]+)\(.*")
    invoke_re = re.compile(r"invoke-[\w/-]+\s+\{[^}]*\},\s+L([^;]+);->([^ (]+)\(([^)]*)\)(.+)$")
    for fp in smali_files:
        try:
            lines = fp.read_text(encoding="utf-8", errors="replace").splitlines()
        except Exception:
            continue
        current_class = fp.stem
        current_method = "<class-init>"
        rel = str(fp.relative_to(root))
        bucket = common.classify(rel, prefixes)
        for idx, line in enumerate(lines):
            stripped = line.strip()
            cm = class_re.match(stripped)
            if cm:
                current_class = cm.group(1).replace("/", ".")
            mm = method_re.match(stripped)
            if mm:
                current_method = mm.group(1)
            for label, pattern in event_patterns.items():
                if pattern.search(stripped):
                    event_rows.append({
                        "event_pattern": label, "class": current_class, "method": current_method, "bucket": bucket,
                        "file": rel, "line": idx + 1, "code": stripped[:1200],
                    })
            for label, pattern in navigation_patterns.items():
                if pattern.search(stripped):
                    navigation_rows.append({
                        "pattern": label, "class": current_class, "method": current_method, "bucket": bucket,
                        "file": rel, "line": idx + 1, "code": stripped[:1200],
                    })
            im = invoke_re.search(stripped)
            if im:
                target_class = im.group(1).replace("/", ".")
                target_method = im.group(2)
                call_edges.append({
                    "caller_class": current_class, "caller_method": current_method, "bucket": bucket,
                    "callee_class": target_class, "callee_method": target_method,
                    "source_file": rel, "line": idx + 1, "invoke": stripped[:1000],
                })
            if len(event_rows) >= 30000 and len(navigation_rows) >= 30000 and len(call_edges) >= 150000:
                return event_rows, navigation_rows, call_edges
    return event_rows, navigation_rows, call_edges

def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--source", default="build/analysis/jadx", help="JADX output directory")
    ap.add_argument("--apktool", default="build/analysis/apktool", help="Apktool decoded directory")
    ap.add_argument("--out", default="build/analysis")
    args = ap.parse_args()
    source_root = Path(args.source)
    apktool_root = Path(args.apktool)
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    prefixes = common.app_prefixes_from_manifest(apktool_root / "AndroidManifest.xml") if (apktool_root / "AndroidManifest.xml").exists() else []

    def ordered(files: list[Path], root: Path) -> list[Path]:
        return sorted(files, key=lambda fp: common.sort_key(str(fp.relative_to(root)), prefixes))

    all_source_files = ordered([*source_root.rglob("*.java"), *source_root.rglob("*.kt")], source_root) if source_root.exists() else []
    # Library code is still used for SDK detection (text below) but not mined for rows.
    source_files = [fp for fp in all_source_files if common.classify(str(fp.relative_to(source_root)), prefixes) != "library"]
    text_parts: list[str] = []
    class_rows: list[dict[str, Any]] = []
    for fp in all_source_files:
        txt = fp.read_text(encoding="utf-8", errors="replace")
        text_parts.append(txt)
        if common.classify(str(fp.relative_to(source_root)), prefixes) == "library":
            continue
        for cls in CLASS_RE.findall(txt):
            class_rows.append({"class": cls, "file": str(fp.relative_to(source_root)),
                               "bucket": common.classify(str(fp.relative_to(source_root)), prefixes)})
    source_text = "\n".join(text_parts)
    all_smali = ordered(list(apktool_root.rglob("*.smali")), apktool_root) if apktool_root.exists() else []
    smali_files = [fp for fp in all_smali if common.classify(str(fp.relative_to(apktool_root)), prefixes) != "library"]
    smali_text = ""
    if smali_files:
        # Scan every smali file but bound aggregate memory for exceptionally large APKs.
        chunks = []
        cap = 400 * 1024 * 1024
        size = 0
        for fp in all_smali:
            try:
                block = fp.read_text(encoding="utf-8", errors="replace")
            except Exception:
                continue
            size += len(block.encode("utf-8", errors="ignore"))
            chunks.append(block)
            if size >= cap:
                break
        smali_text = "\n".join(chunks)
    all_text = source_text + "\n" + smali_text
    methods, event_rows = find_method_records(source_files, source_root, prefixes) if source_files else ([], [])
    smali_event_rows, smali_navigation_rows, smali_call_edges = scan_smali(smali_files, apktool_root, prefixes)

    obf_ratio = common.obfuscation_ratio([c["class"] for c in class_rows])
    name_match_skipped = obf_ratio > 0.5
    method_names = {m["method"] for m in methods}
    call_edges: list[dict[str, Any]] = []
    call_re = re.compile(r"\b([A-Za-z_$][\w$]*)\s*\(")
    ignored = {"if", "for", "while", "switch", "catch", "return", "new", "super", "this", "synchronized", "when", "fun", "throw", "assert"}
    for method in ([] if name_match_skipped else methods):
        calls = []
        for call in call_re.findall(method["body"]):
            if call in method_names and call != method["method"] and call not in ignored:
                calls.append(call)
        for call in list(dict.fromkeys(calls))[:60]:
            call_edges.append({
                "caller_class": method["class"], "caller_method": method["method"], "bucket": method["bucket"],
                "callee_method_name": call, "source_file": method["file"],
                "line": method["start_line"], "confidence": "name-match heuristic; overloads/dispatch may differ",
            })

    navigation_rows: list[dict[str, Any]] = []
    for fp in source_files:
        try:
            lines = fp.read_text(encoding="utf-8", errors="replace").splitlines()
        except Exception:
            continue
        cls = next(iter(CLASS_RE.findall("\n".join(lines))), fp.stem)
        for idx, line in enumerate(lines):
            for label, pattern in NAV_PATTERNS.items():
                if pattern.search(line):
                    navigation_rows.append({
                        "pattern": label, "class": cls, "file": str(fp.relative_to(source_root)),
                        "bucket": common.classify(str(fp.relative_to(source_root)), prefixes), "line": idx + 1, "code": line.strip()[:1500],
                    })

    integrations = {}
    for label, patterns in INTEGRATIONS.items():
        hits = evidence_by_pattern(all_text, patterns)
        if hits:
            integrations[label] = {"matched_patterns": hits, "confidence": "symbol/string evidence; inspect call sites"}
    storage = {}
    for label, patterns in STORAGE.items():
        hits = evidence_by_pattern(all_text, patterns)
        if hits:
            storage[label] = {"matched_patterns": hits, "confidence": "symbol/string evidence; inspect call sites"}
    security = {}
    for label, patterns in SECURITY.items():
        hits = evidence_by_pattern(all_text, patterns)
        if hits:
            security[label] = {"matched_patterns": hits, "confidence": "review candidate; not automatically a vulnerability"}

    urls = list(dict.fromkeys(re.findall(r"https?://[^\s\"'<>]+", all_text)))
    domains = set()
    url_paths = []
    for url in urls:
        try:
            parsed = urlsplit(url.rstrip(".,);]}"))
            if parsed.hostname:
                domains.add(parsed.hostname.lower())
                url_paths.append({"domain": parsed.hostname.lower(), "path": parsed.path[:160], "query_present": bool(parsed.query)})
        except Exception:
            continue
    url_paths = list({(x["domain"], x["path"], x["query_present"]): x for x in url_paths}.values())

    component_counts = {}
    manifest = apktool_root / "AndroidManifest.xml"
    if manifest.exists():
        mtxt = manifest.read_text(encoding="utf-8", errors="replace")
        for label, pat in {
            "exported true": r"android:exported=\"true\"",
            "intent filters": r"<intent-filter",
            "deep link schemes": r"android:scheme=\"[^\"]+\"",
            "cleartext opt-in": r"usesCleartextTraffic=\"true\"",
        }.items():
            component_counts[label] = len(re.findall(pat, mtxt))

    result = {
        "app_prefixes": prefixes, "obfuscation_ratio": round(obf_ratio, 3),
        "source_level_call_edges_skipped_due_to_obfuscation": name_match_skipped,
        "library_source_files_skipped": len(all_source_files) - len(source_files),
        "library_smali_files_skipped": len(all_smali) - len(smali_files),
        "source_files": len(source_files), "smali_files": len(smali_files),
        "class_records": len(class_rows), "method_records_heuristic": len(methods),
        "click_event_evidence_count": len(event_rows), "navigation_evidence_count": len(navigation_rows),
        "smali_click_event_evidence_count": len(smali_event_rows), "smali_navigation_evidence_count": len(smali_navigation_rows),
        "method_call_edges_heuristic": len(call_edges), "smali_invoke_edges": len(smali_call_edges),
        "classes": class_rows[:10000], "click_event_evidence": event_rows[:8000],
        "navigation_evidence": navigation_rows[:12000], "method_call_edges": call_edges[:50000],
        "smali_click_event_evidence": smali_event_rows[:30000],
        "smali_navigation_evidence": smali_navigation_rows[:30000],
        "smali_invoke_edges": smali_call_edges[:150000],
        "integrations": integrations, "storage_and_background": storage,
        "security_review_candidates": security,
        "network_references": {"domains": sorted(domains), "url_path_samples": url_paths[:1500]},
        "manifest_review_counts": component_counts,
        "limits": [
            "JADX output is best-effort Java-like source, not the original source project.",
            "Call edges are name-match heuristics; overloads, reflection, virtual dispatch, lambdas and obfuscation can make them incomplete or misleading.",
            "A matched SDK/string does not prove that the feature is reachable or enabled.",
            "Security review candidates require manual validation and are not vulnerability findings.",
        ],
    }
    (out / "deep_findings.json").write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")

    for name, rows, cols in [
        ("callsite_evidence.csv", event_rows, ["event_pattern", "class", "bucket", "file", "line", "context"]),
        ("navigation_clues.csv", navigation_rows, ["pattern", "class", "bucket", "file", "line", "code"]),
        ("method_call_edges.csv", call_edges, ["caller_class", "caller_method", "bucket", "callee_method_name", "source_file", "line", "confidence"]),
        ("class_index.csv", class_rows, ["class", "file", "bucket"]),
        ("smali_click_events.csv", smali_event_rows, ["event_pattern", "class", "method", "bucket", "file", "line", "code"]),
        ("smali_navigation_clues.csv", smali_navigation_rows, ["pattern", "class", "method", "bucket", "file", "line", "code"]),
        ("smali_invoke_edges.csv", smali_call_edges, ["caller_class", "caller_method", "bucket", "callee_class", "callee_method", "source_file", "line", "invoke"]),
    ]:
        with (out / name).open("w", encoding="utf-8", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=cols)
            writer.writeheader()
            writer.writerows(rows)

    lines = [
        "# Deep Static Code Analysis", "",
        f"- App package prefixes: {prefixes or 'none detected'} (rows are ordered app → other → library; library packages are skipped)",
        f"- Obfuscation ratio: {round(obf_ratio, 3)}" + (" — source-level name-match call edges SKIPPED (names are meaningless); use smali_invoke_edges.csv" if name_match_skipped else ""),
        f"- Decompiled source files: {len(source_files)}",
        f"- Smali files: {len(smali_files)}",
        f"- Heuristic method records: {len(methods)}",
        f"- Click/listener event clues: {len(event_rows)}",
        f"- Navigation clues: {len(navigation_rows)}",
        f"- Heuristic method call edges: {len(call_edges)}",
        f"- Smali click/listener references: {len(smali_event_rows)}",
        f"- Smali navigation references: {len(smali_navigation_rows)}",
        f"- Smali invoke edges: {len(smali_call_edges)}", "",
        "## UI event/listener evidence", "",
    ]
    for row in event_rows[:250]:
        lines.append(f"- `{row['event_pattern']}` — `{row['class']}` — `{row['file']}:{row['line']}`")
    lines += ["", "## Smali listener references (DEX-level evidence)", ""]
    for row in smali_event_rows[:400]:
        lines.append(f"- `{row['event_pattern']}` — `{row['class']}->{row['method']}` — `{row['file']}:{row['line']}`")
    lines += ["", "## Navigation and screen transition evidence", ""]
    for row in navigation_rows[:400]:
        lines.append(f"- `{row['pattern']}` — `{row['class']}` — `{row['file']}:{row['line']}` — `{row['code'][:240]}`")
    lines += ["", "## Smali navigation references", ""]
    for row in smali_navigation_rows[:500]:
        lines.append(f"- `{row['pattern']}` — `{row['class']}->{row['method']}` — `{row['file']}:{row['line']}` — `{row['code'][:220]}`")
    lines += ["", "## SDK / service / integration clues", ""]
    for label, info in integrations.items():
        lines.append(f"- **{label}:** " + ", ".join(f"`{x}`" for x in info["matched_patterns"]))
    lines += ["", "## Storage, persistence and background work", ""]
    for label, info in storage.items():
        lines.append(f"- **{label}:** " + ", ".join(f"`{x}`" for x in info["matched_patterns"]))
    lines += ["", "## Network references", ""]
    lines += [f"- Domain: `{host}`" for host in sorted(domains)] or ["- No domain strings found in decompiled source/smali."]
    lines += ["", "### URL path samples (query strings omitted)", ""]
    for row in url_paths[:200]:
        lines.append(f"- `{row['domain']}{row['path']}`" + (" (query present; value omitted)" if row["query_present"] else ""))
    lines += ["", "## Security review candidates (not vulnerability verdicts)", ""]
    for label, info in security.items():
        lines.append(f"- **{label}:** " + ", ".join(f"`{x}`" for x in info["matched_patterns"]))
    lines += ["", "## Method call graph clues", "",
              "See `method_call_edges.csv` for source-level name-match heuristics and `smali_invoke_edges.csv` for DEX-level invoke instructions. Smali invokes are direct bytecode references, but virtual dispatch, reflection, callbacks and runtime-generated paths still require manual tracing.", "",
              "## Important limitations", ""]
    lines += [f"- {x}" for x in result["limits"]]
    (out / "DEEP_ANALYSIS.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Deep scan finished: {out / 'DEEP_ANALYSIS.md'}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"DEEP SCAN ERROR: {exc}", file=sys.stderr)
        raise SystemExit(2)
