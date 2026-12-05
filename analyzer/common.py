"""Shared helpers: app-vs-library classification and precise keyword matching.

R8/ProGuard may rename *everything* (including app packages), so classification
uses three buckets instead of a strict package filter:
  app     - package starts with a prefix derived from the manifest
  other   - unknown / probably obfuscated (kept, because it may be app code)
  library - package starts with a well-known library prefix (dropped from app-level analysis)
Rows are always ordered app -> other -> library before any truncation.
"""
from __future__ import annotations

import collections
import re
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

LIB_PREFIXES = (
    "android.", "androidx.", "kotlin.", "kotlinx.", "java.", "javax.", "j$.", "dalvik.",
    "com.google.", "com.android.", "org.jetbrains.", "org.intellij.", "org.slf4j.", "org.apache.",
    "org.checkerframework.", "okhttp3.", "okio.", "retrofit2.", "com.squareup.", "com.bumptech.",
    "coil.", "coil3.", "io.coil_kt.", "com.airbnb.", "io.reactivex.", "com.microsoft.", "com.facebook.",
    "com.tencent.", "com.huawei.", "com.amazonaws.", "io.sentry.", "io.grpc.", "io.netty.",
    "org.bouncycastle.", "org.conscrypt.", "com.fasterxml.", "com.github.mikephil.",
)
BUCKET_ORDER = {"app": 0, "other": 1, "library": 2}


def dotted(rel_path: str) -> str:
    """JADX 'sources/a/b/C.java' or Apktool 'smali_classes2/a/b/C.smali' -> 'a.b.C'."""
    parts = [p for p in re.split(r"[\\/]", rel_path) if p]
    if parts and (parts[0] == "sources" or parts[0].startswith("smali")):
        parts = parts[1:]
    if parts:
        parts[-1] = re.sub(r"\.(java|kt|smali)$", "", parts[-1])
    return ".".join(parts)


def classify(rel_path: str, app_prefixes: list[str]) -> str:
    d = dotted(rel_path)
    for p in app_prefixes:
        if d == p or d.startswith(p + "."):
            return "app"
    for p in LIB_PREFIXES:
        if d.startswith(p):
            return "library"
    return "other"


def sort_key(rel_path: str, app_prefixes: list[str]) -> tuple[int, str]:
    return (BUCKET_ORDER[classify(rel_path, app_prefixes)], rel_path)


def app_prefixes_from_manifest(manifest_path: Path, package: str | None = None) -> list[str]:
    """Prefixes (first two package segments) of the manifest package and every declared component."""
    names: set[str] = set()
    if package:
        names.add(package)
    try:
        root = ET.parse(manifest_path).getroot()
        package = package or root.attrib.get("package")
        if package:
            names.add(package)
        app = root.find("application")
        if app is not None:
            for tag in ("activity", "activity-alias", "service", "receiver", "provider"):
                for node in app.findall(tag):
                    n = node.attrib.get(ANDROID_NS + "name")
                    if not n:
                        continue
                    if n.startswith(".") and package:
                        n = package + n
                    names.add(n)
            n = app.attrib.get(ANDROID_NS + "name")
            if n:
                names.add(package + n if n.startswith(".") and package else n)
    except Exception:
        pass
    prefixes: set[str] = set()
    for n in names:
        segs = n.split(".")
        if len(segs) >= 3:
            prefixes.add(".".join(segs[:2]))
        elif len(segs) == 2:
            prefixes.add(segs[0])
    # Never treat a library prefix or a 1-letter package as "app".
    return sorted(p for p in prefixes if len(p) > 2 and not any((p + ".").startswith(l) for l in LIB_PREFIXES))


def obfuscation_ratio(class_names: list[str]) -> float:
    if not class_names:
        return 0.0
    short = sum(1 for c in class_names if len(c) <= 2)
    return short / len(class_names)


_CAMEL = re.compile(r"(?<=[a-z0-9])(?=[A-Z])")
_SEP = re.compile(r"[^A-Za-z0-9]+")


def tokens(text: str) -> list[str]:
    """camelCase / snake_case / punctuation aware lowercase word tokens."""
    return [t for t in _SEP.sub(" ", _CAMEL.sub(" ", text)).lower().split() if t]


def keyword_counts(texts: list[str], keywords: list[str]) -> dict[str, int]:
    """Whole-word (and whole-phrase) counts. 'ai' will NOT match 'main'; 'mind map' matches 'mindMap'."""
    uni: dict[str, str] = {}
    bi: dict[tuple[str, ...], str] = {}
    for kw in keywords:
        toks = tokens(kw)
        if len(toks) == 1:
            uni[toks[0]] = kw
        elif toks:
            bi[tuple(toks)] = kw
            uni["".join(toks)] = kw  # 'mindmap' == 'mind map'
    counts: collections.Counter[str] = collections.Counter()
    sizes = sorted({len(k) for k in bi}) or [2]
    for text in texts:
        toks = tokens(text)
        for t in toks:
            if t in uni:
                counts[uni[t]] += 1
        for n in sizes:
            if n < 2:
                continue
            for i in range(len(toks) - n + 1):
                key = tuple(toks[i:i + n])
                if key in bi:
                    counts[bi[key]] += 1
    return dict(counts)
