#!/usr/bin/env python3
"""Report project markers and command availability without executing project code."""

from __future__ import annotations

import argparse
import json
import os
import shutil
from pathlib import Path

NODE_LOCKS = {
    "package-lock.json": "npm",
    "npm-shrinkwrap.json": "npm",
    "pnpm-lock.yaml": "pnpm",
    "yarn.lock": "yarn",
    "bun.lock": "bun",
    "bun.lockb": "bun",
}
PYTHON_MARKERS = ("pyproject.toml", "requirements.txt", "Pipfile", "setup.py", "setup.cfg")
COMMANDS = ("python3", "git", "node", "npm", "pnpm", "yarn", "bun", "java")


def inspect(root: Path) -> dict:
    if not root.is_dir():
        raise ValueError("Projektverzeichnis existiert nicht oder ist nicht lesbar")
    tools = {name: shutil.which(name) is not None for name in COMMANDS}
    node_manifest = (root / "package.json").is_file()
    locks = [name for name in NODE_LOCKS if (root / name).is_file()]
    managers = sorted({NODE_LOCKS[name] for name in locks})
    python_markers = [name for name in PYTHON_MARKERS if (root / name).is_file()]
    wrappers = []
    for relative in ("gradlew", "android/gradlew"):
        path = root / relative
        if path.is_file():
            wrappers.append({"path": relative, "executable": os.access(path, os.X_OK)})
    return {
        "scope": "current runtime and selected project directory",
        "tools_on_path": tools,
        "node": {
            "package_json_present": node_manifest,
            "lockfiles": locks,
            "lockfile_managers": managers,
            "multiple_package_managers": len(managers) > 1,
        },
        "python": {"project_markers": python_markers},
        "android": {"gradle_wrappers": wrappers},
        "limitations": [
            "Presence does not verify that commands, dependencies, tests, SDKs or network access work.",
            "Inspect project instructions and manifests before choosing a command; no project code was executed.",
        ],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path("."), help="project directory to inspect")
    args = parser.parse_args()
    try:
        result = inspect(args.root)
    except (ValueError, OSError) as error:
        parser.exit(2, f"Preflight failed: {error}\n")
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
