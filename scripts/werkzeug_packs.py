"""Installiert kuratierte, lokal versionierte Entwickler-Packs in ein Zielprojekt."""

from __future__ import annotations

import argparse
import json
import re
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / ".agents" / "skills"
PACKS = {
    "entwicklung": (
        "openhands-devbox-autonomous-development",
        "openhands-devbox-automated-refactoring",
        "openhands-devbox-capability-atlas",
    ),
    "qualitaet": ("openhands-devbox-quality-engineering", "openhands-devbox-security"),
    "oberflaeche": ("openhands-devbox-frontend-ux",),
    "integrationen": ("openhands-devbox-integrations",),
}


def select_packs(task: str, profile: str = "superagent") -> tuple[str, ...]:
    """Choose only built-in skill packs; task text never installs remote software."""
    if profile not in {"superagent", "swarm", "frontend", "implementer", "security", "quality"}:
        raise ValueError("Unbekanntes Profil")
    if profile == "swarm":
        return tuple(PACKS)
    words = set(re.findall(r"[^\W_]+", task.casefold()))
    selected = {"entwicklung", "qualitaet"}
    if profile == "frontend" or words & {
        "frontend", "design", "android", "compose", "oberfläche", "ui", "ux", "layout", "web",
    }:
        selected.add("oberflaeche")
    if words & {
        "api", "mcp", "connector", "integration", "integrationen", "llm", "routing", "werkzeug",
        "werkzeuge", "plugin", "plugins", "provider", "tools",
    }:
        selected.add("integrationen")
    return tuple(pack for pack in PACKS if pack in selected)


def install(pack: str, target: Path, source: Path = SOURCE, skip_existing: bool = False) -> dict:
    """Kopiert ausschließlich geprüfte lokale Skills; vorhandene bleiben unangetastet."""
    if pack not in PACKS:
        raise ValueError(f"Unbekanntes Pack: {pack}. Verfügbar: {', '.join(PACKS)}")
    target = target.resolve()
    if not target.is_dir():
        raise ValueError(f"Zielprojekt existiert nicht: {target}")
    destination = target / ".agents" / "skills"
    selected = PACKS[pack]
    if (target / ".agents").is_symlink() or destination.is_symlink():
        raise ValueError("Zielverzeichnis ist ein Link")
    skipped = []
    for name in selected:
        skill = source / name
        if skill.is_symlink() or not skill.is_dir() or not (skill / "SKILL.md").is_file():
            raise ValueError(f"Skill fehlt oder ist ein Link: {name}")
        if any(path.is_symlink() for path in skill.rglob("*")):
            raise ValueError(f"Skill enthält einen Link: {name}")
        if (destination / name).exists() or (destination / name).is_symlink():
            if not skip_existing or (destination / name).is_symlink():
                raise ValueError(f"Skill ist im Ziel bereits vorhanden: {name}")
            skipped.append(name)
    installed = []
    try:
        destination.mkdir(parents=True, exist_ok=True)
        for name in selected:
            if name in skipped:
                continue
            shutil.copytree(source / name, destination / name, symlinks=False)
            installed.append(name)
    except OSError:
        for name in installed:
            shutil.rmtree(destination / name)
        raise
    return {"pack": pack, "installed": installed, "skipped": skipped, "target": str(destination)}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--list", action="store_true", help="Verfügbare Packs zeigen")
    parser.add_argument("--pack", choices=PACKS)
    parser.add_argument("--target", type=Path)
    parser.add_argument("--skip-existing", action="store_true", help="Vorhandene Skills im Ziel erhalten")
    parser.add_argument("--auto", action="store_true", help="Nur passende lokale Packs übernehmen")
    parser.add_argument("--task-stdin", action="store_true", help="Auftrag über stdin statt Kommandozeile lesen")
    parser.add_argument("--profile", default="superagent")
    args = parser.parse_args()
    if args.list:
        print(json.dumps(PACKS, ensure_ascii=False, indent=2))
        return 0
    if not args.target or args.auto == bool(args.pack) or (args.task_stdin and not args.auto):
        parser.error("Benötigt --target sowie genau eine Option --pack/--auto; --task-stdin nur mit --auto")
    try:
        if args.auto:
            task = sys.stdin.read(131073) if args.task_stdin else ""
            if len(task) > 131072:
                raise ValueError("Auftrag übersteigt die Größenbegrenzung für die Pack-Auswahl")
            reports = [install(pack, args.target, skip_existing=True) for pack in select_packs(task, args.profile)]
            print(json.dumps(reports, ensure_ascii=False))
        else:
            print(json.dumps(install(args.pack, args.target, skip_existing=args.skip_existing), ensure_ascii=False))
    except (ValueError, OSError) as error:
        parser.exit(2, f"Fehler: {error}\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
