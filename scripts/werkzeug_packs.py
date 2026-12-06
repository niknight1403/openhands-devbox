"""Installiert kuratierte, lokal versionierte Entwickler-Packs in ein Zielprojekt."""

from __future__ import annotations

import argparse
import ctypes
import hashlib
import json
import os
import re
import shutil
import stat
import sys
import tempfile
from contextlib import suppress
from dataclasses import dataclass
from pathlib import Path, PurePosixPath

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
MAX_TASK = 131_072
MAX_FILE_BYTES = 131_072
MAX_SKILL_BYTES = 524_288
MAX_SKILL_ENTRIES = 80
MAX_EXISTING_ENTRIES = 2048
MAX_SKILL_DEPTH = 5
NAME = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,95}")
DATA_SUFFIXES = {".md", ".txt", ".json", ".toml", ".yaml", ".yml"}


def select_packs(task: str, profile: str = "superagent") -> tuple[str, ...]:
    """Deterministic, bounded matching against built-ins only."""
    if profile not in {"superagent", "swarm", "frontend", "implementer", "security", "quality"}:
        raise ValueError("Unbekanntes Profil")
    if len(task) > MAX_TASK:
        raise ValueError("Auftrag übersteigt die Größenbegrenzung für die Pack-Auswahl")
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


@dataclass(frozen=True)
class Snapshot:
    folders: tuple[PurePosixPath, ...]
    files: tuple[tuple[PurePosixPath, bytes], ...]

    def audit(self, name: str) -> dict:
        entries = [
            {"path": path.as_posix(), "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
            for path, data in self.files
        ]
        manifest = {"directories": [path.as_posix() for path in self.folders], "files": entries}
        rows = json.dumps(manifest, sort_keys=True, ensure_ascii=True, separators=(",", ":")).encode()
        # Do not log filenames or data, only a reproducible fingerprint of the snapshot.
        return {
            "skill": name,
            "files": len(entries),
            "bytes": sum(x["bytes"] for x in entries),
            "content_sha256": hashlib.sha256(rows).hexdigest(),
        }


def _stat(path: Path) -> os.stat_result | None:
    try:
        return path.lstat()
    except FileNotFoundError:
        return None


def _directory(path: Path) -> bool:
    info = _stat(path)
    if info is None:
        return False
    if stat.S_ISLNK(info.st_mode):
        raise ValueError("Quell- oder Zielverzeichnis ist ein Link")
    if not stat.S_ISDIR(info.st_mode):
        raise ValueError("Quell- oder Zielpfad ist kein Verzeichnis")
    return True


def _absolute(path: Path) -> Path:
    # Normalize only '.' via pathlib; do not resolve links or collapse '..' through them.
    path = path.absolute()
    if ".." in path.parts:
        raise ValueError("Quell- oder Zielpfad enthält '..'")
    for parent in reversed(path.parents):
        _directory(parent)
    return path


def _entries(root: Path, limit: int, max_depth: int):
    pending = [(root, PurePosixPath("."), 0)]
    count = 0
    while pending:
        directory, prefix, depth = pending.pop()
        if depth > max_depth or not _directory(directory):
            raise ValueError("Skill-Verzeichnis überschreitet die Grenzen oder fehlt")
        with os.scandir(directory) as stream:
            entries = []
            for entry in stream:
                count += 1
                if count > limit:
                    raise ValueError("Skill enthält zu viele Einträge")
                entries.append(entry)
        for entry in sorted(entries, key=lambda x: x.name, reverse=True):
            path = prefix / entry.name
            mode = entry.stat(follow_symlinks=False).st_mode
            if stat.S_ISLNK(mode):
                raise ValueError("Skill enthält einen Link")
            if stat.S_ISDIR(mode):
                pending.append((Path(entry.path), path, depth + 1))
            elif not stat.S_ISREG(mode):
                raise ValueError("Skill enthält keine reguläre Datei")
            yield path, Path(entry.path), mode


def _read_document(path: Path) -> bytes:
    # O_NONBLOCK prevents waiting on a FIFO introduced after preflight.
    options = os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0) | getattr(os, "O_NONBLOCK", 0) | getattr(os, "O_BINARY", 0)
    with os.fdopen(os.open(path, options), "rb") as stream:
        info = os.fstat(stream.fileno())
        if not stat.S_ISREG(info.st_mode) or info.st_nlink != 1:
            raise ValueError("Skill enthält keine reguläre Datei oder nutzt einen Hardlink")
        if os.name != "nt" and info.st_mode & 0o111:
            raise ValueError("Nur gebündelte, nicht ausführbare Markdown-/Datendateien sind zulässig")
        data = stream.read(MAX_FILE_BYTES + 1)
    if len(data) > MAX_FILE_BYTES:
        raise ValueError("Gebündelte Skill-Datei ist zu groß")
    try:
        data.decode("utf-8")
    except UnicodeDecodeError as error:
        raise ValueError("Nur UTF-8-Dokumente und -Daten sind zulässig") from error
    if b"\0" in data:
        raise ValueError("Nur UTF-8-Dokumente und -Daten sind zulässig")
    return data


def _snapshot(skill: Path, name: str) -> Snapshot:
    if not _directory(skill):
        raise ValueError(f"Skill fehlt: {name}")
    folders = []
    files = []
    total = 0
    for relative, path, mode in _entries(skill, MAX_SKILL_ENTRIES, MAX_SKILL_DEPTH):
        if not NAME.fullmatch(relative.name):
            raise ValueError("Gebündelte Skill-Datei oder -Ordner hat einen nicht zulässigen Namen")
        if stat.S_ISDIR(mode):
            folders.append(relative)
            continue
        if relative.suffix.lower() not in DATA_SUFFIXES or (os.name != "nt" and mode & 0o111):
            raise ValueError("Nur gebündelte, nicht ausführbare Markdown-/Datendateien sind zulässig")
        data = _read_document(path)
        total += len(data)
        if total > MAX_SKILL_BYTES:
            raise ValueError("Gebündelter Skill ist zu groß")
        files.append((relative, data))
    if not any(path == PurePosixPath("SKILL.md") for path, _ in files):
        raise ValueError(f"SKILL.md fehlt: {name}")
    return Snapshot(tuple(sorted(folders)), tuple(sorted(files)))


def _existing_skill(path: Path, name: str) -> bool:
    if not _directory(path):
        return False
    marker = False
    for relative, _, mode in _entries(path, MAX_EXISTING_ENTRIES, 16):
        if relative == PurePosixPath("SKILL.md"):
            marker = stat.S_ISREG(mode)
    if not marker:
        raise ValueError(f"Vorhandener Ziel-Skill ohne reguläre SKILL.md: {name}")
    return True


def _ensure(path: Path, created: list[Path]) -> None:
    if not _directory(path):
        try:
            path.mkdir()
        except FileExistsError:
            _directory(path)
        else:
            created.append(path)


def _stage_skill(path: Path, snapshot: Snapshot) -> None:
    path.mkdir()
    for folder in snapshot.folders:
        path.joinpath(*folder.parts).mkdir(parents=True, exist_ok=True)
    for relative, data in snapshot.files:
        with path.joinpath(*relative.parts).open("xb") as document:
            document.write(data)


def _publish(source: Path, destination: Path) -> None:
    """Atomically publish a complete directory; never replace any existing target."""
    if os.name == "nt":
        # Windows rename fails when the destination exists.
        source.rename(destination)
        return
    libc = ctypes.CDLL(None, use_errno=True)
    if sys.platform.startswith("linux") and hasattr(libc, "renameat2"):
        # Linux renameat2(AT_FDCWD, old, AT_FDCWD, new, RENAME_NOREPLACE).
        rename = libc.renameat2
        rename.argtypes = [ctypes.c_int, ctypes.c_char_p, ctypes.c_int, ctypes.c_char_p, ctypes.c_uint]
        result = rename(-100, os.fsencode(source), -100, os.fsencode(destination), 1)
    elif sys.platform == "darwin" and hasattr(libc, "renamex_np"):
        rename = libc.renamex_np
        rename.argtypes = [ctypes.c_char_p, ctypes.c_char_p, ctypes.c_uint]
        result = rename(os.fsencode(source), os.fsencode(destination), 4)  # RENAME_EXCL
    else:
        raise OSError("Dateisystem unterstützt keine atomare Veröffentlichung ohne Überschreiben")
    if result != 0:
        code = ctypes.get_errno()
        raise OSError(code, os.strerror(code))


def install_packs(
    packs: tuple[str, ...],
    target: Path,
    source: Path = SOURCE,
    skip_existing: bool = False,
    *,
    plan: bool = False,
) -> list[dict]:
    """Preflight every pack and publish only complete skills, rolling back a failed batch."""
    if not packs or len(set(packs)) != len(packs) or any(pack not in PACKS for pack in packs):
        raise ValueError(f"Unbekanntes oder doppeltes Pack. Verfügbar: {', '.join(PACKS)}")
    target = _absolute(target)
    source = _absolute(source)
    if not _directory(target):
        raise ValueError("Zielprojekt existiert nicht")
    if not _directory(source):
        raise ValueError("Gebündeltes Skill-Verzeichnis fehlt")

    agents = target / ".agents"
    destination = agents / "skills"
    _directory(agents)
    _directory(destination)
    snapshots: dict[str, Snapshot] = {}
    reports = []
    for pack in packs:
        skipped = []
        planned = []
        audit = []
        for name in PACKS[pack]:
            snapshot = _snapshot(source / name, name)
            if _existing_skill(destination / name, name):
                if not skip_existing:
                    raise ValueError(f"Skill ist im Ziel bereits vorhanden: {name}")
                skipped.append(name)
            else:
                planned.append(name)
                snapshots[name] = snapshot
                audit.append(snapshot.audit(name))
        report = {"pack": pack, "installed": [] if plan else planned, "skipped": skipped,
                  "target": str(destination), "audit": audit}
        if plan:
            report["planned"] = planned
        reports.append(report)
    if plan or not snapshots:
        return reports

    created = []
    published = []
    try:
        _ensure(agents, created)
        _ensure(destination, created)
        with tempfile.TemporaryDirectory(prefix=".pack-stage-", dir=destination) as folder:
            stage = Path(folder)
            for name, snapshot in snapshots.items():
                _stage_skill(stage / name, snapshot)
            for name in snapshots:
                original = (stage / name).lstat()
                action = destination / name
                # Recheck parent paths before publishing, do not accept replacement of
                # a completed user-owned destination under any race.
                _directory(agents)
                _directory(destination)
                _publish(stage / name, action)
                published.append((action, original.st_dev, original.st_ino))
    except (OSError, ValueError) as original:
        incomplete = False
        for action, dev, ino in reversed(published):
            try:
                current = _stat(action)
                if current and (current.st_dev, current.st_ino) == (dev, ino):
                    shutil.rmtree(action)
            except OSError:
                incomplete = True
        for path in reversed(created):
            # A nonempty directory may now contain the caller's own files.
            with suppress(OSError):
                path.rmdir()
        if incomplete:
            raise OSError(
                "Pack-Installation abgebrochen; installierte Skills konnten nicht vollständig entfernt werden"
            ) from original
        raise
    return reports


def install(pack: str, target: Path, source: Path = SOURCE, skip_existing: bool = False) -> dict:
    """Install one bundled pack while preserving the original Python interface."""
    return install_packs((pack,), target, source, skip_existing)[0]


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--list", action="store_true", help="Verfügbare Packs zeigen")
    parser.add_argument("--pack", choices=PACKS)
    parser.add_argument("--target", type=Path)
    parser.add_argument("--skip-existing", action="store_true", help="Vorhandene Skills im Ziel erhalten")
    parser.add_argument("--auto", action="store_true", help="Nur passende lokale Packs übernehmen")
    parser.add_argument("--task-stdin", action="store_true", help="Auftrag über stdin statt Kommandozeile lesen")
    parser.add_argument("--profile", default="superagent")
    parser.add_argument("--plan", action="store_true", help="Prüfen und geplante Änderungen anzeigen, ohne Dateien zu schreiben")
    args = parser.parse_args()
    if args.list:
        print(json.dumps(PACKS, ensure_ascii=False, indent=2))
        return 0
    if not args.target or args.auto == bool(args.pack) or (args.task_stdin and not args.auto):
        parser.error("Benötigt --target sowie genau eine Option --pack/--auto; --task-stdin nur mit --auto")
    try:
        if args.auto:
            task = sys.stdin.read(MAX_TASK + 1) if args.task_stdin else ""
            reports = install_packs(select_packs(task, args.profile), args.target, skip_existing=True, plan=args.plan)
        else:
            reports = install_packs((args.pack,), args.target, skip_existing=args.skip_existing, plan=args.plan)[0]
        print(json.dumps(reports, ensure_ascii=False))
    except (ValueError, OSError) as error:
        parser.exit(2, f"Fehler: {error}\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
