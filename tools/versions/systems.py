#!/usr/bin/env python3
# Copyright (c) 2026 Roland T. Lichti
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Names the systems whose release pull requests a push to main can change (ADR-048).

``release-please.yml`` runs release-please only for these systems: each run reads the history and the pull requests of
the repository through the GitHub API, whose quota all systems share. A system is affected by a change of

* a file of one of its components (``packages`` of ``.github/release-please/<system>-config.json``),
* its configuration or its manifest.

A change of the release-please workflows or of this tool affects every system. ``--since`` names the commit of the last
successful run, so a run that failed or was replaced loses nothing: the next one covers its changes too. Without a known
commit, every system is affected. The tool prints ``<system>=true`` or ``<system>=false`` for each system, the format of
``GITHUB_OUTPUT``. Only the Python standard library is used.
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path

RELEASE_PLEASE = ".github/release-please"
SUFFIX = "-config.json"
EVERY_SYSTEM = (".github/workflows/release-please.yml", ".github/workflows/release-please-system.yml",
                "tools/versions/systems.py")


def changed_files(root: Path, since: str) -> list[str] | None:
    """The files that differ between ``since`` and the current commit, or None if Git does not know ``since``."""
    result = subprocess.run(["git", "diff", "--name-only", "--no-renames", "-z", since, "HEAD", "--"], cwd=root,
                            capture_output=True, text=True, check=False)
    return [name for name in result.stdout.split("\0") if name] if result.returncode == 0 else None


def affected(root: Path, since: str) -> dict[str, bool]:
    """Every system with the answer whether a change since ``since`` can change its release pull requests."""
    files = changed_files(root, since) if since else None
    everything = files is None or any(name in EVERY_SYSTEM for name in files)
    systems = {}
    for config in sorted((root / RELEASE_PLEASE).glob(f"*{SUFFIX}")):
        system = config.name.removesuffix(SUFFIX)
        own = {f"{RELEASE_PLEASE}/{config.name}", f"{RELEASE_PLEASE}/{system}-manifest.json"}
        directories = tuple(f"{package}/" for package in json.loads(config.read_text())["packages"])
        systems[system] = everything or any(name in own or name.startswith(directories) for name in files)
    return systems


def main(arguments: list[str], root: Path) -> int:
    parser = argparse.ArgumentParser(description="Names the systems that release-please has to look at.")
    parser.add_argument("--since", default="", help="commit of the last successful run; empty: every system")
    for system, answer in affected(root, parser.parse_args(arguments).since).items():
        print(f"{system}={str(answer).lower()}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:], Path(__file__).resolve().parents[2]))
