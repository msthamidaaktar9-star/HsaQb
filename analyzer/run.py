#!/usr/bin/env python3
"""Static APK audit pipeline. Handles APKs and ZIPs containing APKs or raw APK entries."""
from __future__ import annotations

import argparse
import collections
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import textwrap
import zipfile
from pathlib import Path
from typing import Any
import xml.etree.ElementTree as ET

sys.path.insert(0, str(Path(__file__).resolve().parent))
import common  # noqa: E402

ROOT = Path(__file__).resolve().parents[1]
RULES_FILE = ROOT / "analyzer" / "feature_rules.json"
MAX_ENTRIES = 100_000
MAX_UNPACKED = 2 * 1024 * 1024 * 1024
MAX_SINGLE = 512 * 1024 * 1024
TEXT_EXTS = {
    ".xml", ".json", ".txt", ".md", ".html", ".htm", ".properties",
    ".yml", ".yaml", ".csv", ".smali", ".java", ".kt", ".gradle",
    ".arsc", ".dex", ".bin", ".cfg", ".ini", ".js", ".css",
}
SKIP_EXTS = {
    ".png", ".jpg", ".jpeg", ".webp", ".gif", ".mp3", ".m4a", ".wav",
    ".ogg", ".mp4", ".webm", ".ttf", ".otf", ".woff", ".woff2", ".so",
}
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def safe_zip_check(zf: zipfile.ZipFile) -> None:
    infos = zf.infolist()
    if len(infos) > MAX_ENTRIES:
        raise ValueError(f"Archive has too many entries ({len(infos)} > {MAX_ENTRIES}).")
    total = sum(i.file_size for i in infos)
    if total > MAX_UNPACKED:
        raise ValueError(f"Archive expands to {total:,} bytes; safety limit is {MAX_UNPACKED:,}.")
    too_large = [i.filename for i in infos if i.file_size > MAX_SINGLE]
    if too_large:
        raise ValueError("Archive contains a file over the per-file safety limit: " + too_large[0])


def select_input(path_arg: str) -> Path:
    p = Path(path_arg)
    if p.is_dir():
        candidates = sorted([*p.glob("*.apk"), *p.glob("*.zip")])
        if not candidates:
            raise FileNotFoundError(f"No .apk or .zip file found in {p}")
        # Prefer a plainly named app.apk, then the first supported archive.
        candidates.sort(key=lambda x: (x.name.lower() != "app.apk", x.name.lower()))
        return candidates[0]
    if not p.is_file():
        raise FileNotFoundError(f"Input file does not exist: {p}")
    return p


def materialize_apk(source: Path, temp_dir: Path) -> tuple[Path, str]:
    """Return a usable APK path; supports a normal APK, nested APK ZIP, or ZIP of APK entries."""
    if not zipfile.is_zipfile(source):
        raise ValueError("Input is not a ZIP/APK container. APK files are ZIP-based archives.")
    with zipfile.ZipFile(source) as zf:
        safe_zip_check(zf)
        names = [n for n in zf.namelist() if not n.endswith("/")]
        nested = [n for n in names if n.lower().endswith(".apk")]
        if nested:
            chosen = sorted(nested, key=lambda x: ("base" not in x.lower(), x.lower()))[0]
            out = temp_dir / Path(chosen).name
            out.write_bytes(zf.read(chosen))
            return out, f"Nested APK extracted from ZIP entry: {chosen}"
        if "AndroidManifest.xml" in names and "resources.arsc" in names and any(re.fullmatch(r"classes\d*\.dex", n) for n in names):
            out = temp_dir / "repacked-input.apk"
            # The supplied file can be a ZIP of the APK's root entries rather than an .apk file.
            # Repacking preserves entry data but invalidates the original APK signature; analysis does not need it.
            with zipfile.ZipFile(out, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as dst:
                for info in zf.infolist():
                    if info.is_dir():
                        continue
                    dst.writestr(info, zf.read(info))
            return out, "ZIP contained raw APK root entries; repacked for analysis (signature is not preserved)."
        raise ValueError("ZIP does not contain an APK or recognizable APK root entries (Manifest/resources.arsc/classes.dex).")


def run_tool(command: list[str], log_path: Path, timeout: int = 1800) -> dict[str, Any]:
    try:
        proc = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                              text=True, errors="replace", timeout=timeout)
        log_path.parent.mkdir(parents=True, exist_ok=True)
        log_path.write_text(proc.stdout, encoding="utf-8", errors="replace")
        return {"status": "ok" if proc.returncode == 0 else "nonzero_exit",
                "returncode": proc.returncode, "command": command,
                "log": str(log_path)}
    except FileNotFoundError:
        return {"status": "not_installed", "command": command}
    except subprocess.TimeoutExpired as exc:
        log_path.parent.mkdir(parents=True, exist_ok=True)
        output = exc.stdout or b""
        if isinstance(output, bytes):
            output = output.decode("utf-8", "replace")
        log_path.write_text(str(output) + "\n[Timed out]\n", encoding="utf-8")
        return {"status": "timeout", "command": command, "log": str(log_path)}


def extract_strings_from_bytes(data: bytes, minimum: int = 4) -> list[str]:
    found: list[str] = []
    # ASCII / UTF-8 compatible printable sequences.
    for match in re.finditer(rb"[\x20-\x7e]{%d,}" % minimum, data):
        s = match.group(0).decode("utf-8", "ignore").strip()
        if s:
            found.append(s)
    # UTF-16 little endian printable ASCII-range strings.
    for match in re.finditer(rb"(?:[\x20-\x7e]\x00){%d,}" % minimum, data):
        try:
            s = match.group(0).decode("utf-16le", "ignore").strip()
            if s:
                found.append(s)
        except UnicodeDecodeError:
            pass
    # Deduplicate while preserving order.
    return list(dict.fromkeys(found))


def inventory_archive(apk_path: Path) -> tuple[list[dict[str, Any]], dict[str, int], list[str], list[dict[str, Any]]]:
    rows: list[dict[str, Any]] = []
    ext_counts: collections.Counter[str] = collections.Counter()
    strings: list[str] = []
    dex_files: list[dict[str, Any]] = []
    with zipfile.ZipFile(apk_path) as zf:
        safe_zip_check(zf)
        for info in zf.infolist():
            if info.is_dir():
                continue
            name = info.filename
            ext = Path(name).suffix.lower() or "[no extension]"
            ext_counts[ext] += 1
            rows.append({"path": name, "size": info.file_size, "compressed_size": info.compress_size, "extension": ext})
            if re.fullmatch(r"classes\d*\.dex", Path(name).name):
                dex_files.append({"path": name, "size": info.file_size})
            if ext in SKIP_EXTS:
                continue
            if ext not in TEXT_EXTS and not name.startswith("assets/") and not name.startswith("res/"):
                continue
            try:
                data = zf.read(info)
                strings.extend(extract_strings_from_bytes(data))
            except Exception:
                continue
    strings = list(dict.fromkeys(strings))
    return rows, dict(ext_counts), strings, dex_files


def read_decoded_manifest(decoded_dir: Path) -> dict[str, Any]:
    manifest = decoded_dir / "AndroidManifest.xml"
    result: dict[str, Any] = {"package": None, "version_name": None, "version_code": None,
                              "min_sdk": None, "target_sdk": None, "permissions": [], "uses_features": [],
                              "activities": [], "services": [], "receivers": [], "providers": []}
    yml = decoded_dir / "apktool.yml"
    if yml.exists():  # Apktool 3 keeps version/SDK here, not in the decoded manifest
        txt = yml.read_text(encoding="utf-8", errors="replace")
        for key, field in (("versionName", "version_name"), ("versionCode", "version_code"),
                           ("minSdkVersion", "min_sdk"), ("targetSdkVersion", "target_sdk")):
            m = re.search(r"^\s*" + key + r":\s*['\"]?([^'\"\r\n]+)", txt, re.M)
            if m:
                result[field] = m.group(1).strip()
    if not manifest.exists():
        return result
    try:
        root = ET.parse(manifest).getroot()
        result["package"] = root.attrib.get("package")
        result["version_name"] = root.attrib.get(ANDROID_NS + "versionName") or result["version_name"]
        result["version_code"] = root.attrib.get(ANDROID_NS + "versionCode") or result["version_code"]
        for item in root.findall("uses-sdk"):
            result["min_sdk"] = item.attrib.get(ANDROID_NS + "minSdkVersion") or result["min_sdk"]
            result["target_sdk"] = item.attrib.get(ANDROID_NS + "targetSdkVersion") or result["target_sdk"]
        for item in root.findall("uses-permission") + root.findall("uses-permission-sdk-23"):
            name = item.attrib.get(ANDROID_NS + "name")
            if name:
                result["permissions"].append(name)
        for item in root.findall("uses-feature"):
            result["uses_features"].append({
                "name": item.attrib.get(ANDROID_NS + "name"),
                "required": item.attrib.get(ANDROID_NS + "required"),
                "glEsVersion": item.attrib.get(ANDROID_NS + "glEsVersion"),
            })
        app = root.find("application")
        if app is not None:
            for tag, key in [("activity", "activities"), ("activity-alias", "activities"),
                             ("service", "services"), ("receiver", "receivers"), ("provider", "providers")]:
                for node in app.findall(tag):
                    name = node.attrib.get(ANDROID_NS + "name")
                    if name:
                        filters = []
                        for intent_filter in node.findall("intent-filter"):
                            filters.append({
                                "actions": [x.attrib.get(ANDROID_NS + "name") for x in intent_filter.findall("action")],
                                "categories": [x.attrib.get(ANDROID_NS + "name") for x in intent_filter.findall("category")],
                                "data": [{k.split("}")[-1]: v for k, v in x.attrib.items()} for x in intent_filter.findall("data")],
                            })
                        result[key].append({"name": name, "exported": node.attrib.get(ANDROID_NS + "exported"),
                                            "permission": node.attrib.get(ANDROID_NS + "permission"),
                                            "intent_filters": filters})
    except Exception as exc:
        result["parse_error"] = str(exc)
    result["permissions"] = sorted(set(result["permissions"]))
    return result


def parse_decoded_resources(decoded_dir: Path) -> dict[str, Any]:
    layouts = list(decoded_dir.glob("res/layout*/*.xml")) if (decoded_dir / "res").exists() else []
    id_counts: collections.Counter[str] = collections.Counter()
    tags: collections.Counter[str] = collections.Counter()
    onclick: collections.Counter[str] = collections.Counter()
    clickish: collections.Counter[str] = collections.Counter()
    text_values: list[str] = []
    id_locations: dict[str, list[dict[str, str]]] = collections.defaultdict(list)
    interactive_elements: list[dict[str, str]] = []
    for fp in layouts:
        try:
            root = ET.parse(fp).getroot()
        except Exception:
            continue
        for el in root.iter():
            tag = el.tag.split("}")[-1]
            tags[tag] += 1
            attrs = {k.split("}")[-1]: v for k, v in el.attrib.items()}
            rid = None
            if "id" in attrs:
                m = re.search(r"(?:@\+?id/)([A-Za-z0-9_.$-]+)", attrs["id"])
                if m:
                    rid = m.group(1)
                    id_counts[rid] += 1
                    id_locations[rid].append({"layout": str(fp.relative_to(decoded_dir)), "tag": tag})
            if "onClick" in attrs:
                onclick[attrs["onClick"]] += 1
            for keyname in ("text", "hint", "contentDescription", "title"):
                if attrs.get(keyname):
                    text_values.append(attrs[keyname])
            if any(attrs.get(k) == "true" for k in ("clickable", "longClickable")):
                clickish[tag] += 1
            is_button = bool(re.search(r"(?i)(button|imagebutton|floatingactionbutton|materialbutton|checkbox|switch|radiobutton|togglebutton)", tag))
            is_clickable = attrs.get("clickable") == "true" or attrs.get("longClickable") == "true" or "onClick" in attrs
            if rid and (is_button or is_clickable):
                interactive_elements.append({
                    "layout": str(fp.relative_to(decoded_dir)), "tag": tag, "id": rid,
                    "text": attrs.get("text", ""), "contentDescription": attrs.get("contentDescription", ""),
                    "onClick": attrs.get("onClick", ""), "clickable": attrs.get("clickable", ""),
                })
    string_files = list(decoded_dir.glob("res/values*/strings.xml")) if (decoded_dir / "res").exists() else []
    string_resource_count = 0
    for fp in string_files:
        try:
            root = ET.parse(fp).getroot()
            for el in root:
                if el.tag in {"string", "item"} and (el.text or "").strip():
                    text_values.append((el.text or "").strip())
                    string_resource_count += 1
        except Exception:
            continue
    return {
        "layout_xml_files": len(layouts),
        "string_resource_files": len(string_files),
        "string_resource_items": string_resource_count,
        "view_tag_counts": dict(tags.most_common(60)),
        "resource_ids": dict(id_counts.most_common(500)),
        "resource_id_locations": dict(list(id_locations.items())[:1000]),
        "interactive_elements": interactive_elements[:2000],
        "xml_onclick_handlers": dict(onclick.most_common(250)),
        "clickable_widget_counts": dict(clickish.most_common(60)),
        "sample_ui_text_values": list(dict.fromkeys(text_values))[:300],
    }


def scan_jadx_sources(jadx_dir: Path, app_prefixes: list[str]) -> dict[str, Any]:
    """Scan decompiled sources. Library packages are counted but not mined; app code is ordered first."""
    all_sources = list(jadx_dir.rglob("*.java")) + list(jadx_dir.rglob("*.kt"))
    keyed = sorted(((common.sort_key(str(fp.relative_to(jadx_dir)), app_prefixes), fp) for fp in all_sources),
                   key=lambda x: x[0])
    class_names: list[tuple[int, str]] = []
    id_uses: collections.Counter[str] = collections.Counter()
    click_patterns: collections.Counter[str] = collections.Counter()
    method_names: collections.Counter[str] = collections.Counter()
    compose_markers: collections.Counter[str] = collections.Counter()
    bucket_counts: collections.Counter[str] = collections.Counter()
    source_examples: list[str] = []
    patterns = {
        "setOnClickListener": re.compile(r"setOnClickListener\s*\("),
        "onClick lambda": re.compile(r"onClick\s*=\s*\{"),
        "Compose clickable": re.compile(r"\.clickable\s*\("),
        "Compose combinedClickable": re.compile(r"\.combinedClickable\s*\("),
        "android view click": re.compile(r"\.performClick\s*\("),
    }
    class_re = re.compile(r"\b(?:class|interface|enum)\s+([A-Za-z_$][\w$]*)")
    method_re = re.compile(r"(?:public|protected|private|static|final|suspend|override|internal|open|fun|void|[A-Za-z_$][\w.$<>?,\[\]]+)\s+([A-Za-z_$][\w$]*)\s*\(")
    rid_re = re.compile(r"R\.id\.([A-Za-z0-9_]+)")
    keywords_to_skip = {"if", "for", "while", "switch", "catch", "return", "new", "else", "synchronized", "when", "throw"}
    for (bucket_rank, _), fp in keyed:
        rel = str(fp.relative_to(jadx_dir))
        bucket = [k for k, v in common.BUCKET_ORDER.items() if v == bucket_rank][0]
        bucket_counts[bucket] += 1
        if bucket == "library":
            continue
        try:
            txt = fp.read_text(encoding="utf-8", errors="replace")
        except Exception:
            continue
        if len(source_examples) < 80:
            source_examples.append(rel)
        for c in class_re.findall(txt):
            class_names.append((bucket_rank, c))
        id_uses.update(rid_re.findall(txt))
        for name, pat in patterns.items():
            n = len(pat.findall(txt))
            if n:
                click_patterns[name] += n
        if "@Composable" in txt:
            compose_markers["@Composable source files"] += 1
        if "setContent(" in txt:
            compose_markers["setContent() files"] += 1
        if "ComposeView" in txt:
            compose_markers["ComposeView references"] += 1
        if len(method_names) < 20000:
            method_names.update(m for m in method_re.findall(txt) if m not in keywords_to_skip)
    ordered = [c for _, c in sorted(class_names, key=lambda x: x[0])]
    return {
        "source_files": len(all_sources),
        "bucket_counts": dict(bucket_counts),
        "obfuscation_ratio": round(common.obfuscation_ratio(ordered), 3),
        "class_names": list(dict.fromkeys(ordered))[:2000],
        "resource_id_usage": dict(id_uses.most_common(500)),
        "click_handler_patterns": dict(click_patterns),
        "compose_indicators": dict(compose_markers),
        "method_name_samples": [n for n, _ in method_names.most_common(500)],
        "source_file_samples": source_examples,
    }


def feature_candidates(source_texts: list[str], ui_text: list[str], rules: dict[str, list[str]]) -> list[dict[str, Any]]:
    """Whole-word keyword evidence from app/other code and UI text only (no .dex strings, no library code)."""
    results = []
    for feature, keywords in rules.items():
        counts = common.keyword_counts([*source_texts, *ui_text], keywords)
        if not counts:
            continue
        total = sum(counts.values())
        strength = "strong" if (len(counts) >= 3 or total >= 20) else "weak"
        results.append({
            "feature": feature, "strength": strength, "total_hits": total,
            "matched_keywords": [f"{k} x{v}" for k, v in sorted(counts.items(), key=lambda kv: -kv[1])[:25]],
        })
    results.sort(key=lambda r: (r["strength"] != "strong", -r["total_hits"]))
    return results


def main() -> int:
    ap = argparse.ArgumentParser(description="Generate a static feature/code/resource report from an Android APK.")
    ap.add_argument("--input", default="input", help="APK, ZIP, or directory containing one APK/ZIP (default: input/)")
    ap.add_argument("--out", default="build/analysis", help="Output directory")
    args = ap.parse_args()
    source = select_input(args.input)
    out = Path(args.out)
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True, exist_ok=True)
    (out / "logs").mkdir(exist_ok=True)

    result: dict[str, Any] = {"input_file": source.name, "input_size": source.stat().st_size,
                              "input_sha256": sha256_file(source), "tools": {}, "notes": []}
    with tempfile.TemporaryDirectory(prefix="apk-audit-") as td:
        temp_dir = Path(td)
        apk_path, input_note = materialize_apk(source, temp_dir)
        result["analysis_apk_sha256"] = sha256_file(apk_path)
        result["input_handling"] = input_note
        rows, ext_counts, strings, dex_files = inventory_archive(apk_path)
        result["archive"] = {"entry_count": len(rows), "extension_counts": ext_counts,
                             "dex_files": dex_files,
                             "native_libraries": [x["path"] for x in rows if x["path"].startswith("lib/") and x["path"].lower().endswith(".so")],
                             "embedded_documents": [x["path"] for x in rows if Path(x["path"]).suffix.lower() in {".vmind", ".vsheet", ".docx", ".xlsx", ".pptx", ".pdf"}],
                             "total_uncompressed_bytes": sum(x["size"] for x in rows)}
        with (out / "inventory.csv").open("w", encoding="utf-8", newline="") as f:
            import csv
            writer = csv.DictWriter(f, fieldnames=["path", "size", "compressed_size", "extension"])
            writer.writeheader(); writer.writerows(rows)
        (out / "extracted_strings.txt").write_text("\n".join(strings), encoding="utf-8")

        decoded = out / "apktool"
        jadx_out = out / "jadx"
        result["tools"]["apktool"] = run_tool(["apktool", "d", "-f", str(apk_path), "-o", str(decoded)], out / "logs/apktool.log")
        result["tools"]["jadx"] = run_tool(["jadx", "--deobf", "-d", str(jadx_out), str(apk_path)], out / "logs/jadx.log", timeout=2400)

        manifest = read_decoded_manifest(decoded)
        resources = parse_decoded_resources(decoded)
        app_prefixes = common.app_prefixes_from_manifest(decoded / "AndroidManifest.xml", manifest.get("package"))
        result["app_prefixes"] = app_prefixes
        code = scan_jadx_sources(jadx_out, app_prefixes)
        result["manifest"] = manifest
        result["resources"] = resources
        result["code"] = code
        xml_ids = resources.get("resource_ids", {})
        java_ids = code.get("resource_id_usage", {})
        locations = resources.get("resource_id_locations", {})
        result["ui_code_crosswalk"] = [
            {"id": rid, "xml_count": xml_ids.get(rid, 0), "code_reference_count": count,
             "layout_locations": locations.get(rid, [])}
            for rid, count in sorted(java_ids.items(), key=lambda item: -item[1])
            if rid in xml_ids
        ][:1000]

        # App-first source text (library code excluded), bounded by size instead of "first 10000 files".
        source_text_parts: list[str] = []
        budget = 150 * 1024 * 1024
        if jadx_out.exists():
            files = sorted(jadx_out.rglob("*.java"), key=lambda fp: common.sort_key(str(fp.relative_to(jadx_out)), app_prefixes))
            for fp in files:
                if common.classify(str(fp.relative_to(jadx_out)), app_prefixes) == "library":
                    continue
                try:
                    t = fp.read_text(encoding="utf-8", errors="replace")
                except Exception:
                    continue
                budget -= len(t)
                source_text_parts.append(t)
                if budget <= 0:
                    break
        source_text = "\n".join(source_text_parts)
        rules = json.loads(RULES_FILE.read_text(encoding="utf-8"))
        result["feature_candidates"] = feature_candidates(source_text_parts, resources.get("sample_ui_text_values", []), rules)
        raw_urls = re.findall(r"https?://[^\s\"'<>]+", "\n".join(strings) + "\n" + source_text)
        clean_urls = list(dict.fromkeys(u.rstrip(".,);]}") for u in raw_urls))
        from urllib.parse import urlsplit
        domains = {urlsplit(u).hostname for u in clean_urls if urlsplit(u).hostname}
        domains = {h for h in domains if h == "localhost" or "." in h or re.fullmatch(r"\d{1,3}(?:\.\d{1,3}){3}", h)}
        result["network_references"] = {"urls": clean_urls[:1000], "domains": sorted(domains)}

    (out / "report.json").write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    write_markdown_report(result, out / "REPORT.md")
    print(f"Analysis finished. Report: {out / 'REPORT.md'}")
    print(f"Input SHA-256: {result['input_sha256']}")
    for tool, info in result["tools"].items():
        print(f"{tool}: {info['status']}")
    return 0


def write_markdown_report(data: dict[str, Any], path: Path) -> None:
    arc = data.get("archive", {})
    man = data.get("manifest", {})
    res = data.get("resources", {})
    code = data.get("code", {})
    tools = data.get("tools", {})
    lines = [
        "# Android APK Static Analysis Report", "",
        f"- Input: `{data.get('input_file')}`",
        f"- Size: {data.get('input_size', 0):,} bytes",
        f"- SHA-256: `{data.get('input_sha256')}`",
        f"- Handling: {data.get('input_handling')}", "",
        "> This is a static-analysis report. Keyword matches are feature candidates, not proof that a feature is fully functional or remotely enabled.", "",
        "## 1. Package / Manifest", "",
        f"- Package: `{man.get('package') or 'Not decoded'}`",
        f"- Version: `{man.get('version_name') or 'unknown'}` (code: `{man.get('version_code') or 'unknown'}`)",
        f"- SDK: min `{man.get('min_sdk') or '?'}`, target `{man.get('target_sdk') or '?'}`",
        f"- Activities: {len(man.get('activities', []))}; Services: {len(man.get('services', []))}; Receivers: {len(man.get('receivers', []))}; Providers: {len(man.get('providers', []))}", "",
        "### Permissions", "",
    ]
    lines += [f"- `{p}`" for p in man.get("permissions", [])] or ["- Manifest decode did not provide permissions."]
    lines += ["", "## 2. APK Structure", "", f"- Entries: {arc.get('entry_count', 0):,}",
              f"- Uncompressed bytes: {arc.get('total_uncompressed_bytes', 0):,}", "", "### File types", ""]
    lines += [f"- `{k}`: {v}" for k, v in sorted(arc.get("extension_counts", {}).items(), key=lambda x: -x[1])[:40]]
    lines += ["", "### DEX files", ""]
    lines += [f"- `{x['path']}` — {x['size']:,} bytes" for x in arc.get("dex_files", [])] or ["- No DEX file detected."]
    lines += ["", "### Native libraries", ""]
    lines += [f"- `{x}`" for x in arc.get("native_libraries", [])] or ["- None found."]
    lines += ["", "### Embedded sample/document files", ""]
    lines += [f"- `{x}`" for x in arc.get("embedded_documents", [])] or ["- None found."]
    lines += ["", "## 3. UI / Resource Findings", "",
              f"- Layout XML files decoded: {res.get('layout_xml_files', 0)}",
              f"- String resource items: {res.get('string_resource_items', 0)}",
              f"- Unique view/resource IDs found: {len(res.get('resource_ids', {}))}",
              f"- XML onClick handlers: {len(res.get('xml_onclick_handlers', {}))}", "",
              "### Common UI widget types", ""]
    lines += [f"- `{k}`: {v}" for k, v in list(res.get("view_tag_counts", {}).items())[:35]] or ["- Apktool output unavailable or no layout XML."]
    lines += ["", "### Button / click-related IDs and callbacks", "", "#### Interactive XML controls", ""]
    for item in res.get("interactive_elements", [])[:200]:
        details = ", ".join(f"{k}=`{v}`" for k, v in item.items() if v and k not in {"layout", "tag", "id"})
        lines.append(f"- `{item.get('id')}` — {item.get('tag')} in `{item.get('layout')}`" + (f" ({details})" if details else ""))
    lines += ["", "#### Decompiled code ↔ XML ID matches", ""]
    for item in data.get("ui_code_crosswalk", [])[:200]:
        locs = ", ".join(x.get("layout", "?") for x in item.get("layout_locations", []))
        lines.append(f"- `{item['id']}` — XML occurrences: {item['xml_count']}; decompiled `R.id` references: {item['code_reference_count']}; layouts: {locs}")
    lines += ["", "#### Resource ID inventory (sample)", ""]
    lines += [f"- `{k}`: {v}" for k, v in list(res.get("resource_ids", {}).items())[:100]]
    lines += [f"- XML onClick `{k}`: {v}" for k, v in res.get("xml_onclick_handlers", {}).items()]
    lines += ["", "## 4. Decompiled Code Findings", "",
              f"- Source files emitted by JADX: {code.get('source_files', 0)} (buckets: {code.get('bucket_counts', {})})",
              f"- App package prefixes used for classification: {data.get('app_prefixes') or 'none detected'}",
              f"- Obfuscation ratio (class names of 1-2 chars): {code.get('obfuscation_ratio', 0)} — above 0.5 means names are mostly meaningless; trust resources/strings/smali evidence over names.",
              f"- Distinct class/interface/enum names sampled: {len(code.get('class_names', []))}", "",
              "### Click handler patterns", ""]
    lines += [f"- {k}: {v}" for k, v in code.get("click_handler_patterns", {}).items()] or ["- No click pattern detected, or JADX was unavailable."]
    lines += ["", "### Compose indicators", ""]
    lines += [f"- {k}: {v}" for k, v in code.get("compose_indicators", {}).items()] or ["- No Compose marker detected in decompiled sources."]
    lines += ["", "### Class name samples", ""]
    lines += [f"- `{x}`" for x in code.get("class_names", [])[:160]]
    lines += ["", "### Method name samples (heuristic)", ""]
    lines += [f"- `{x}()`" for x in code.get("method_name_samples", [])[:160]]
    lines += ["", "## 5. Feature Candidates", "",
              "These are whole-word keyword leads from app/unknown-package code and UI text (library code excluded). 'weak' means few hits; open the evidence in `apktool/` and `jadx/` before treating them as confirmed features.", ""]
    for feat in data.get("feature_candidates", []):
        lines.append(f"### {feat['feature']} — {feat['strength']} ({feat['total_hits']} hits)")
        lines.append("- Matched terms: " + ", ".join(f"`{x}`" for x in feat["matched_keywords"]))
    network = data.get("network_references", {})
    lines += ["", "## 6. Network / URL References", ""]
    lines += [f"- Domain: `{d}`" for d in network.get("domains", [])] or ["- No HTTP(S) URL domains extracted."]
    lines += ["", "### URL samples", ""]
    lines += [f"- `{u}`" for u in network.get("urls", [])[:150]]
    lines += ["", "## 7. Tool Status", ""]
    lines += [f"- {name}: **{info.get('status')}**" for name, info in tools.items()]
    lines += ["", "## 8. Important Limitations", "",
              "1. This cannot reconstruct the original Gradle project, original source names, comments, or developer history.",
              "2. JADX decompilation can be incomplete; obfuscation may hide original class/method names.",
              "3. XML analysis does not reveal every Jetpack Compose control. Search the decompiled sources for `clickable`, `combinedClickable`, `onClick`, and navigation calls.",
              "4. Static analysis cannot prove server-side features, login-gated features, subscriptions, or runtime behavior.",
              "5. To confirm actual screen behavior, install only a trusted copy on an isolated test device/emulator and manually exercise each screen. Do not run unknown APKs on a personal device.", ""]
    path.write_text("\n".join(lines), encoding="utf-8")


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        raise SystemExit(2)
