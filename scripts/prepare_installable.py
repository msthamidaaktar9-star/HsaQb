#!/usr/bin/env python3
"""Prepare a single APK for isolated emulator inspection and sign repacked APKs."""
from __future__ import annotations
import argparse
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

MAX_ENTRIES = 100_000
MAX_UNPACKED = 2 * 1024 * 1024 * 1024
MAX_SINGLE = 512 * 1024 * 1024


def run(cmd: list[str], check: bool = True) -> subprocess.CompletedProcess[str]:
    print("$", " ".join(str(x) for x in cmd), flush=True)
    proc = subprocess.run(cmd, text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    if proc.stdout:
        print(proc.stdout[-12000:], flush=True)
    if check and proc.returncode:
        raise RuntimeError(f"Command failed ({proc.returncode}): {cmd[0]}")
    return proc


def select_source(path: Path) -> Path:
    if path.is_dir():
        items = sorted([*path.glob("*.apk"), *path.glob("*.zip")])
        if not items:
            raise FileNotFoundError(f"No .apk/.zip found in {path}")
        items.sort(key=lambda p: (p.name.lower() != "app.apk", p.name.lower()))
        return items[0]
    if not path.is_file():
        raise FileNotFoundError(path)
    return path


def materialize(source: Path, dest: Path) -> tuple[Path, bool, str]:
    """Returns (apk path, repacked?, note)."""
    if source.suffix.lower() == ".apk":
        if not zipfile.is_zipfile(source):
            raise ValueError("The .apk file is not a valid ZIP-based APK archive.")
        with zipfile.ZipFile(source) as zf:
            infos = zf.infolist()
            if len(infos) > MAX_ENTRIES or sum(x.file_size for x in infos) > MAX_UNPACKED:
                raise ValueError("APK exceeds the archive safety limits.")
            if any(x.file_size > MAX_SINGLE for x in infos):
                raise ValueError("APK has an entry larger than the safety limit.")
        shutil.copy2(source, dest)
        return dest, False, "Input was a regular APK."
    if not zipfile.is_zipfile(source):
        raise ValueError("Input is neither APK nor a ZIP archive.")
    with zipfile.ZipFile(source) as zf:
        infos = zf.infolist()
        if len(infos) > MAX_ENTRIES:
            raise ValueError("Archive entry count exceeds the safety limit.")
        total = sum(x.file_size for x in infos)
        if total > MAX_UNPACKED or any(x.file_size > MAX_SINGLE for x in infos):
            raise ValueError("Archive exceeds the extraction safety limits.")
        names = [x.filename for x in infos if not x.is_dir()]
        nested = [n for n in names if n.lower().endswith(".apk")]
        if nested:
            chosen = sorted(nested, key=lambda n: ("base" not in n.lower(), n.lower()))[0]
            dest.write_bytes(zf.read(chosen))
            return dest, False, f"Extracted nested APK: {chosen}"
        if "AndroidManifest.xml" in names and "resources.arsc" in names and any(re.fullmatch(r"classes\d*\.dex", Path(n).name) for n in names):
            # The supplied Nice Mind archive contains APK root entries, not a signed .apk.
            with zipfile.ZipFile(dest, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as out:
                for info in infos:
                    if info.is_dir():
                        continue
                    # Remove only old APK signature metadata before applying a disposable test signature.
                    upper = info.filename.upper()
                    if upper.startswith("META-INF/") and upper.endswith((".SF", ".RSA", ".DSA", ".EC")):
                        continue
                    if upper == "META-INF/MANIFEST.MF":
                        continue
                    out.writestr(info, zf.read(info))
            return dest, True, "Repacked raw APK root entries. Original APK signature is not present."
    raise ValueError("ZIP does not contain a nested APK or recognizable APK root entries.")


def sdk_tool(name: str) -> str:
    found = shutil.which(name)
    if found:
        return found
    sdk = Path(os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME") or "")
    build_tools = sdk / "build-tools"
    candidates = []
    if build_tools.is_dir():
        for folder in build_tools.iterdir():
            executable = folder / name
            if executable.exists():
                candidates.append((folder.name, executable))
    if not candidates:
        raise FileNotFoundError(f"Android SDK tool '{name}' was not found; SDK_ROOT={sdk}")
    # Sort version folders numerically, not lexicographically.
    candidates.sort(key=lambda item: tuple(int(x) if x.isdigit() else 0 for x in re.findall(r"\d+", item[0])))
    return str(candidates[-1][1])


def make_debug_keystore(path: Path) -> None:
    if path.exists():
        return
    run([
        "keytool", "-genkeypair", "-v", "-keystore", str(path),
        "-storepass", "android", "-alias", "androiddebugkey", "-keypass", "android",
        "-dname", "CN=Android Debug,O=Android,C=US", "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
    ])


def main() -> int:
    parser = argparse.ArgumentParser(description="Prepare an APK for safe emulator-only inspection.")
    parser.add_argument("--input", default="input", help="APK/ZIP path or folder")
    parser.add_argument("--out", default="build/dynamic/app.apk")
    parser.add_argument("--metadata", default="build/dynamic/package-info.txt")
    args = parser.parse_args()
    source = select_source(Path(args.input))
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    metadata = Path(args.metadata)
    metadata.parent.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory(prefix="apk-emulator-") as td:
        raw = Path(td) / "candidate.apk"
        candidate, repacked, note = materialize(source, raw)
        apksigner = sdk_tool("apksigner")
        zipalign = sdk_tool("zipalign")
        verify = run([apksigner, "verify", "--verbose", str(candidate)], check=False)
        signed_source = candidate
        signed_by_pipeline = False
        if verify.returncode != 0 or repacked:
            aligned = Path(td) / "aligned.apk"
            run([zipalign, "-f", "-p", "4", str(candidate), str(aligned)])
            keystore = Path(td) / "debug.keystore"
            make_debug_keystore(keystore)
            signed = Path(td) / "signed.apk"
            run([
                apksigner, "sign", "--ks", str(keystore), "--ks-pass", "pass:android",
                "--key-pass", "pass:android", "--out", str(signed), str(aligned),
            ])
            run([apksigner, "verify", "--verbose", str(signed)])
            signed_source = signed
            signed_by_pipeline = True
        shutil.copy2(signed_source, out)

    aapt = None
    try:
        aapt = sdk_tool("aapt")
    except FileNotFoundError:
        pass
    package = ""
    code = ""
    version = ""
    if aapt:
        badging = run([aapt, "dump", "badging", str(out)], check=False).stdout
        match = re.search(r"^package: name='([^']+)' versionCode='([^']*)' versionName='([^']*)'", badging, re.M)
        if match:
            package, code, version = match.groups()
    if not package:
        package_line = "package=unknown\n"
    else:
        package_line = f"package={package}\n"
    with zipfile.ZipFile(out) as prepared:
        native_abis = sorted({
            Path(name).parts[1]
            for name in prepared.namelist()
            if name.startswith("lib/") and len(Path(name).parts) >= 3 and name.lower().endswith(".so")
        })
    metadata.write_text(
        package_line +
        f"version_code={code}\nversion_name={version}\n"
        f"native_abis={','.join(native_abis) if native_abis else 'none'}\n"
        f"source={source.name}\nhandling={note}\n"
        f"signed_by_pipeline={signed_by_pipeline}\n",
        encoding="utf-8",
    )
    print(f"Prepared installable APK: {out}")
    print(f"Source note: {note}")
    print(f"Signed with temporary debug key: {signed_by_pipeline}")
    print(f"Package: {package or 'not detected'}")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        raise SystemExit(2)
