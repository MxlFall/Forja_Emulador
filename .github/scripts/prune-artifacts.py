#!/usr/bin/env python3
import json
import os
import subprocess
import sys
from collections import defaultdict


def gh_api(*args):
    result = subprocess.run(
        ["gh", "api", *args],
        check=True,
        capture_output=True,
        text=True,
    )
    return result.stdout


def load_artifacts(repo):
    output = gh_api(
        "--paginate",
        "--slurp",
        f"repos/{repo}/actions/artifacts?per_page=100",
    )
    pages = json.loads(output)
    if isinstance(pages, dict):
        pages = [pages]
    artifacts = []
    for page in pages:
        if isinstance(page, dict):
            artifacts.extend(page.get("artifacts") or [])
        elif isinstance(page, list):
            artifacts.extend(page)
    return artifacts


def main():
    if sys.argv[1:] not in ([], ["--dry-run"]):
        raise SystemExit("usage: prune-artifacts.py [--dry-run]")
    repo = os.environ.get("GITHUB_REPOSITORY", "")
    names = {
        name.strip()
        for name in os.environ.get("FORJA_ARTIFACT_NAMES", "").split(",")
        if name.strip()
    }
    if not repo or not names:
        raise SystemExit("GITHUB_REPOSITORY and FORJA_ARTIFACT_NAMES are required")
    dry_run = sys.argv[1:] == ["--dry-run"]
    grouped = defaultdict(list)
    for artifact in load_artifacts(repo):
        if artifact.get("expired"):
            continue
        if artifact.get("name") not in names:
            continue
        grouped[artifact["name"]].append(artifact)
    for name in sorted(grouped):
        items = sorted(
            grouped[name],
            key=lambda item: (item.get("created_at", ""), item.get("id", 0)),
            reverse=True,
        )
        for artifact in items[5:]:
            artifact_id = artifact["id"]
            if dry_run:
                print(f"would delete {name} {artifact_id}")
                continue
            gh_api(
                "--method",
                "DELETE",
                f"repos/{repo}/actions/artifacts/{artifact_id}",
            )
            print(f"deleted {name} {artifact_id}")
    if dry_run:
        print("Dry run: no artifacts were deleted.")


if __name__ == "__main__":
    main()
