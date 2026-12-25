#!/usr/bin/env python3
import json
import os
import subprocess
import sys
from collections import defaultdict
from datetime import datetime, timedelta, timezone
from fnmatch import fnmatchcase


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


def parse_timestamp(value):
    parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
    if parsed.tzinfo is None:
        parsed = parsed.replace(tzinfo=timezone.utc)
    return parsed


def retention_reached(artifact, retention_days, now):
    created_at = parse_timestamp(artifact["created_at"])
    deadlines = [created_at + timedelta(days=retention_days)]
    if artifact.get("expires_at"):
        deadlines.append(parse_timestamp(artifact["expires_at"]))
    return max(deadlines) <= now


def main():
    if sys.argv[1:] not in ([], ["--dry-run"]):
        raise SystemExit("usage: prune-artifacts.py [--dry-run]")
    repo = os.environ.get("GITHUB_REPOSITORY", "")
    names = {
        name.strip()
        for name in os.environ.get("FORJA_ARTIFACT_NAMES", "").split(",")
        if name.strip()
    }
    groups = defaultdict(list)
    for entry in os.environ.get("FORJA_ARTIFACT_GROUPS", "").split(","):
        entry = entry.strip()
        if not entry:
            continue
        label, separator, patterns = entry.partition("=")
        if not separator or not label.strip() or not patterns.strip():
            raise SystemExit("FORJA_ARTIFACT_GROUPS entries must use label=pattern[|pattern...]")
        groups[label.strip()].extend(
            pattern.strip() for pattern in patterns.split("|") if pattern.strip()
        )
    try:
        retention_days = int(os.environ.get("FORJA_ARTIFACT_RETENTION_DAYS", "0"))
    except ValueError:
        retention_days = 0
    if not repo or (not names and not groups) or retention_days < 1:
        raise SystemExit(
            "GITHUB_REPOSITORY, FORJA_ARTIFACT_NAMES or FORJA_ARTIFACT_GROUPS "
            "and a positive FORJA_ARTIFACT_RETENTION_DAYS are required"
        )
    dry_run = sys.argv[1:] == ["--dry-run"]
    now = datetime.now(timezone.utc)
    grouped = defaultdict(list)
    for artifact in load_artifacts(repo):
        if artifact.get("expired"):
            continue
        name = artifact.get("name", "")
        group = name if name in names else None
        if group is None:
            for label, patterns in groups.items():
                if any(fnmatchcase(name, pattern) for pattern in patterns):
                    group = label
                    break
        if group is None:
            continue
        grouped[group].append(artifact)
    for name in sorted(grouped):
        items = sorted(
            grouped[name],
            key=lambda item: (item.get("created_at", ""), item.get("id", 0)),
            reverse=True,
        )
        for artifact in items[5:]:
            if not retention_reached(artifact, retention_days, now):
                continue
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
