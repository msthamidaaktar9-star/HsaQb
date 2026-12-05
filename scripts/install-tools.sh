#!/usr/bin/env bash
set -euo pipefail

# Install official JADX and Apktool (latest by default; set JADX_VERSION / APKTOOL_VERSION to pin).
# GitHub release metadata is queried at runtime to avoid stale hard-coded versions.
mkdir -p "$HOME/.local/bin" "$HOME/.local/opt"
export PATH="$HOME/.local/bin:$PATH"

python3 - <<'PY'
import json, urllib.request, re, pathlib, shutil, zipfile, io, os
headers={"User-Agent":"apk-static-audit"}
if os.environ.get("GH_TOKEN"):  # avoids anonymous API rate limits on shared runner IPs
    headers["Authorization"]="Bearer "+os.environ["GH_TOKEN"]
def release_url(repo, pin_env):
    pin=os.environ.get(pin_env,"").strip()  # e.g. JADX_VERSION=v1.5.3 to pin; empty = latest
    return f"https://api.github.com/repos/{repo}/releases/"+(f"tags/{pin}" if pin else "latest")
def get_json(url):
    req=urllib.request.Request(url,headers=headers)
    with urllib.request.urlopen(req,timeout=60) as r: return json.load(r)
def download(url):
    req=urllib.request.Request(url,headers=headers)
    with urllib.request.urlopen(req,timeout=180) as r: return r.read()
home=pathlib.Path.home(); bindir=home/".local/bin"; opt=home/".local/opt"

# JADX
rel=get_json(release_url("skylot/jadx","JADX_VERSION"))
assets=rel.get("assets",[])
choices=[a for a in assets if re.fullmatch(r"jadx-[0-9][^/]*\.zip",a.get("name",""))]
if not choices:
    choices=[a for a in assets if a.get("name","").startswith("jadx-") and a.get("name","").endswith(".zip") and "win" not in a.get("name","").lower() and "mac" not in a.get("name","").lower() and "with-jre" not in a.get("name","").lower()]
if not choices: raise SystemExit("Could not locate a Linux-compatible JADX release ZIP.")
asset=choices[0]
blob=download(asset["browser_download_url"])
jadx_dir=opt/"jadx"; shutil.rmtree(jadx_dir,ignore_errors=True); jadx_dir.mkdir(parents=True)
with zipfile.ZipFile(io.BytesIO(blob)) as z: z.extractall(jadx_dir)
# zipfile.extractall() drops Unix permission bits; without this the jadx wrapper fails with "Permission denied".
for _p in jadx_dir.rglob("*"):
    if _p.is_file() and _p.parent.name == "bin":
        _p.chmod(0o755)
found=[p for p in jadx_dir.rglob("jadx") if p.is_file()]
if not found: raise SystemExit("JADX executable not found in downloaded archive.")
shutil.copy2(found[0],bindir/"jadx"); (bindir/"jadx").chmod(0o755)
# Copy sibling lib directory relative to original binary when required; keep full distribution path available.
source_bin=found[0].parent
link=bindir/"jadx-home"
if link.exists() or link.is_symlink():
    if link.is_dir() and not link.is_symlink(): shutil.rmtree(link)
    else: link.unlink()
link.symlink_to(source_bin, target_is_directory=True)
# Create a wrapper that executes the distribution's own binary so its libs are found.
wrapper=bindir/"jadx"
wrapper.write_text(f'#!/usr/bin/env bash\nexec bash "{source_bin / "jadx"}" "$@"\n',encoding="utf-8")
wrapper.chmod(0o755)
import subprocess
_t=subprocess.run([str(bindir/"jadx"),"--version"],capture_output=True,text=True)
if _t.returncode!=0: raise SystemExit("JADX installed but cannot run: "+(_t.stdout+_t.stderr)[:300])
print("Installed JADX",rel.get("tag_name"),"from",asset.get("name"),"->",_t.stdout.strip())

# Apktool JAR plus official Linux wrapper
rel=get_json(release_url("iBotPeaches/Apktool","APKTOOL_VERSION"))
choices=[a for a in rel.get("assets",[]) if re.fullmatch(r"apktool_[0-9][^/]*\.jar",a.get("name",""))]
if not choices:
    choices=[a for a in rel.get("assets",[]) if a.get("name","").endswith(".jar") and "apktool" in a.get("name","").lower()]
if not choices: raise SystemExit("Could not locate Apktool JAR in latest release.")
asset=choices[0]
jar=opt/"apktool.jar"; jar.write_bytes(download(asset["browser_download_url"]))
wrapper=bindir/"apktool"
wrapper.write_text(f'#!/usr/bin/env bash\nexec java -jar "{jar}" "$@"\n',encoding="utf-8"); wrapper.chmod(0o755)
print("Installed Apktool",rel.get("tag_name"),"from",asset.get("name"))
PY
