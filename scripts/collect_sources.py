#!/usr/bin/env python3
"""Create a ZIP containing shallow source snapshots of the listed GitHub repos."""
from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import sys
import zipfile
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "repositories.json"


def run_git(args: list[str], cwd: Path | None = None) -> subprocess.CompletedProcess[str]:
    env = os.environ.copy()
    env.setdefault("GIT_TERMINAL_PROMPT", "0")
    env.setdefault("GIT_LFS_SKIP_SMUDGE", "1")
    return subprocess.run(
        ["git", *args], cwd=cwd, env=env, text=True,
        stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=False
    )


def remove_git_metadata(path: Path) -> None:
    # Keep source and submodule working trees, but do not bundle .git internals.
    for item in list(path.rglob(".git")):
        try:
            if item.is_dir() and not item.is_symlink():
                shutil.rmtree(item)
            else:
                item.unlink(missing_ok=True)
        except OSError as exc:
            print(f"WARNING: could not remove {item}: {exc}")


def clone_repository(repo: dict[str, Any], destination: Path) -> dict[str, Any]:
    owner, name, branch = repo["owner"], repo["repo"], repo.get("branch")
    url = f"https://github.com/{owner}/{name}.git"
    destination.parent.mkdir(parents=True, exist_ok=True)

    command = ["clone", "--depth", "1", "--single-branch", "--recurse-submodules", "--shallow-submodules"]
    if branch:
        command += ["--branch", branch]
    command += [url, str(destination)]

    print(f"\n=== Cloning {repo['name']} ({owner}/{name}) ===", flush=True)
    result = run_git(command)
    print(result.stdout, end="", flush=True)

    # If a branch has been renamed, retry the repository's current default branch.
    if result.returncode != 0 and destination.exists():
        shutil.rmtree(destination, ignore_errors=True)
    if result.returncode != 0 and branch:
        print(f"Branch '{branch}' failed; retrying repository default branch.", flush=True)
        fallback = ["clone", "--depth", "1", "--single-branch", "--recurse-submodules", "--shallow-submodules", url, str(destination)]
        result = run_git(fallback)
        print(result.stdout, end="", flush=True)

    if result.returncode != 0:
        shutil.rmtree(destination, ignore_errors=True)
        return {
            "id": repo["id"], "name": repo["name"], "url": url,
            "status": "failed", "error": result.stdout[-5000:]
        }

    commit = run_git(["rev-parse", "HEAD"], cwd=destination)
    actual_branch = run_git(["branch", "--show-current"], cwd=destination)
    submodule_status = run_git(["submodule", "status", "--recursive"], cwd=destination)
    remove_git_metadata(destination)

    metadata = {
        "name": repo["name"],
        "repository": f"{owner}/{name}",
        "url": f"https://github.com/{owner}/{name}",
        "requested_branch": branch,
        "checked_out_branch": actual_branch.stdout.strip() or branch or "default",
        "commit_sha": commit.stdout.strip(),
        "license_hint_only": repo.get("license_hint"),
        "platform": repo.get("platform"),
        "role": repo.get("role"),
        "collected_at_utc": datetime.now(timezone.utc).isoformat(),
        "git_submodule_status": submodule_status.stdout.strip(),
        "git_lfs_note": "LFS smudge is skipped to keep checkout predictable; check for pointer files if large LFS assets are required."
    }
    (destination / "UPSTREAM-METADATA.json").write_text(
        json.dumps(metadata, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    return {"id": repo["id"], "name": repo["name"], "url": url,
            "status": "ok", "commit_sha": metadata["commit_sha"],
            "branch": metadata["checked_out_branch"]}


def write_index(output_root: Path, manifest: dict[str, Any], results: list[dict[str, Any]]) -> None:
    lines = [
        "# Collected source snapshots", "",
        "These are upstream source snapshots, not a merged or relicensed project.",
        "Preserve each repository's own LICENSE and notices.", "",
        "| Project | Platform / purpose | Status | Source |", "|---|---|---:|---|"
    ]
    by_id = {item["id"]: item for item in results}
    for repo in manifest["repositories"]:
        result = by_id.get(repo["id"], {"status": "not-run"})
        folder = output_root / repo["id"]
        if folder.exists():
            source = f"`{repo['id']}/`"
        else:
            source = "not present"
        lines.append(
            f"| {repo['name']} | {repo.get('platform','')} — {repo.get('role','')} | "
            f"{result.get('status','not-run')} | {source} |"
        )
    lines += ["", "## Collection limitations", "",
              "- Shallow snapshots: Git history is not included.",
              "- Submodules were requested recursively; inspect each UPSTREAM-METADATA.json for the submodule result.",
              "- Git LFS smudge is skipped; retrieve LFS assets separately if needed.",
              "- This index does not replace or override upstream license files.", ""]
    (output_root / "SOURCE_INDEX.md").write_text("\n".join(lines), encoding="utf-8")


def create_zip(output_root: Path, zip_path: Path) -> None:
    zip_path.parent.mkdir(parents=True, exist_ok=True)
    if zip_path.exists():
        zip_path.unlink()
    with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=1, allowZip64=True) as archive:
        for path in sorted(output_root.rglob("*")):
            if path.is_file() and path != zip_path:
                archive.write(path, path.relative_to(output_root.parent))


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", default="output", help="Output directory (default: output)")
    args = parser.parse_args()

    if shutil.which("git") is None:
        print("ERROR: Git is required but was not found.", file=sys.stderr)
        return 2
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    out = Path(args.output).resolve()
    source_root = out / "source-code"
    if source_root.exists():
        shutil.rmtree(source_root)
    source_root.mkdir(parents=True, exist_ok=True)

    results: list[dict[str, Any]] = []
    for repo in manifest["repositories"]:
        result = clone_repository(repo, source_root / repo["id"])
        results.append(result)
        print(f"RESULT: {result['id']} => {result['status']}", flush=True)

    report = {
        "collection_name": manifest["name"],
        "created_at_utc": datetime.now(timezone.utc).isoformat(),
        "successful": sum(r["status"] == "ok" for r in results),
        "failed": sum(r["status"] == "failed" for r in results),
        "results": results
    }
    (source_root / "COLLECTION-REPORT.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    write_index(source_root, manifest, results)
    zip_path = out / "NiceMind-OpenSource-Apps-Source-Code.zip"
    create_zip(source_root, zip_path)
    print(f"\nCreated: {zip_path}")
    print(f"Success: {report['successful']} / {len(results)}; failed: {report['failed']}")
    return 0 if report["failed"] == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
