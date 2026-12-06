"""Kurzen Sprintbericht aus dem Git-Stand als Markdown erzeugen.

Der Bericht schreibt Git-Status und Diff-Statistik als Markdown.
Er gibt Dateinamen und Änderungszahlen aus, aber keine Dateiinhalte.
Nur für vertrauenswürdige lokale Git-Arbeitsverzeichnisse vorgesehen.
"""

from __future__ import annotations

import argparse
import datetime
import os
import re
import subprocess
import sys
from pathlib import Path

WURZEL = Path(__file__).resolve().parents[1]
NICHT_VERFUEGBAR = "git nicht verfügbar"


def _sicher(wurzel: Path) -> Path:
    try:
        return Path(wurzel).resolve(strict=True)
    except OSError:
        raise ValueError("Wurzel nicht verfügbar") from None


def _git(wurzel: Path, *args: str) -> str:
    try:
        ergebnis = subprocess.run(
            ["git", "--no-optional-locks", "-c", "core.fsmonitor=false", *args],
            cwd=str(wurzel),
            capture_output=True,
            stdin=subprocess.DEVNULL,
            timeout=120,
            check=False,
        )
    except (OSError, subprocess.TimeoutExpired):
        return NICHT_VERFUEGBAR
    if ergebnis.returncode != 0:
        return NICHT_VERFUEGBAR
    return os.fsdecode(ergebnis.stdout).rstrip("\n")


def git_status(wurzel) -> str:
    """Maschinenlesbarer Status mit NUL-getrennten Pfaden."""
    return _git(Path(wurzel), "status", "--porcelain=v1", "-z", "--untracked-files=all")


def git_stat(wurzel) -> str:
    """Statistik gegenüber HEAD, bei einem neuen Repository gegenüber dem leeren Baum."""
    wurzel = _sicher(wurzel)
    basis = "HEAD"
    if _git(wurzel, "rev-parse", "--verify", "HEAD") == NICHT_VERFUEGBAR:
        basis = _git(wurzel, "hash-object", "-t", "tree", "--stdin")
        if not re.fullmatch(r"[a-f0-9]{40}|[a-f0-9]{64}", basis):
            return NICHT_VERFUEGBAR
    return _git(wurzel, "diff", "--no-ext-diff", "--no-textconv", "--stat", basis, "--")


def _eintraege(status: str) -> list[tuple[str, str, str | None]]:
    if status == NICHT_VERFUEGBAR:
        return []
    teile = iter(status.split("\0"))
    eintraege = []
    for teil in teile:
        if not teil:
            continue
        code, name = teil[:2], teil[3:]
        quelle = next(teile, None) if any(c in code for c in "RC") else None
        eintraege.append((code, name, quelle))
    return eintraege


def _status_text(eintraege: list[tuple[str, str, str | None]]) -> str:
    return "\n".join(
        f"{code} {quelle!r} -> {name!r}" if quelle is not None else f"{code} {name!r}"
        for code, name, quelle in eintraege
    )


def bericht(wurzel=WURZEL) -> dict:
    """Status, Diff-Stat und Dateiliste der Wurzel als Dict sammeln."""
    try:
        wurzel = _sicher(wurzel)
        # Subdirectories would make git status include other paths of the parent repository.
        if _git(wurzel, "rev-parse", "--show-prefix"):
            raise ValueError("Keine Git-Arbeitswurzel")
    except ValueError:
        return {
            "status": NICHT_VERFUEGBAR,
            "stat": NICHT_VERFUEGBAR,
            "dateien": [],
            "anzahl_dateien": 0,
            "anzahl_untracked": 0,
            "sprint_dateien": [],
            "anzahl_sprint_dateien": 0,
        }
    status = git_status(wurzel)
    stat = git_stat(wurzel)
    eintraege = _eintraege(status)
    dateien = [name for _, name, _ in eintraege]
    sprints = [d for d in dateien if "sprint" in d.lower()]
    return {
        "status": status if status == NICHT_VERFUEGBAR else _status_text(eintraege),
        "stat": stat,
        "dateien": dateien,
        "anzahl_dateien": len(dateien),
        "anzahl_untracked": sum(code == "??" for code, _, _ in eintraege),
        "sprint_dateien": sprints,
        "anzahl_sprint_dateien": len(sprints),
    }


def _codeblock(text: str) -> str:
    laenge = max((len(treffer) for treffer in re.findall(r"`+", text)), default=0)
    zaun = "`" * max(3, laenge + 1)
    return f"{zaun}\n{text}\n{zaun}"


def markdown(daten: dict) -> str:
    """Bericht als Markdown: Datum, Status-Block, Diff-Stat, Hinweis."""
    datum = datetime.date.today().isoformat()
    zaehler = (
        "Dateien: unbekannt (Git-Status nicht verfügbar)"
        if daten.get("status") == NICHT_VERFUEGBAR else
        f"Dateien: {daten.get('anzahl_dateien', len(daten.get('dateien', [])))} "
        f"({daten.get('anzahl_untracked', 0)} untracked, "
        f"{daten.get('anzahl_sprint_dateien', 0)} Sprint-Dateien)"
    )
    zeilen = [
        "# Sprintbericht",
        "",
        f"Datum: {datum}",
        "",
        zaehler,
        "",
        "## Status",
        "",
        _codeblock(daten.get("status", "") or "(keine Änderungen)"),
        "",
        "## Diff-Stat",
        "",
        _codeblock(daten.get("stat", "") or "(keine Änderungen)"),
        "",
        "Nur Git-Metadaten; Datei-Inhalte werden nicht ausgegeben.",
        "",
    ]
    return "\n".join(zeilen)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Sprintbericht aus Git-Status erzeugen")
    parser.add_argument("--hilfe", action="help", help="Hilfe anzeigen")
    parser.add_argument("--wurzel", default=str(WURZEL))
    parser.add_argument("--ausgabe", help="Neue Datei schreiben (überschreibt nicht), sonst stdout")
    parser.add_argument("--streng", action="store_true", help="Bei fehlenden Git-Daten Exitcode 1 liefern")
    args = parser.parse_args(argv)
    try:
        daten = bericht(Path(args.wurzel))
    except ValueError as fehler:
        print(f"Sprintbericht konnte nicht erzeugt werden: {fehler}", file=sys.stderr)
        return 2
    text = markdown(daten)
    if args.ausgabe:
        pfad = Path(args.ausgabe)
        try:
            pfad.parent.mkdir(parents=True, exist_ok=True)
            with pfad.open("x", encoding="utf-8") as datei:
                datei.write(text)
        except OSError as fehler:
            print(f"Sprintbericht konnte nicht geschrieben werden: {fehler}", file=sys.stderr)
            return 2
    else:
        sys.stdout.write(text)
    return int(args.streng and NICHT_VERFUEGBAR in (daten["status"], daten["stat"]))


if __name__ == "__main__":
    raise SystemExit(main())
