"""Wachen fuer den Sprintbericht.

Der Bericht soll den Git-Stand ehrlich und ohne Secrets zeigen;
`--hilfe` muss ohne Fehler laufen, damit Skripte ihn aufrufen koennen.
"""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))

import sprintbericht as bericht_modul  # noqa: E402

WURZEL = Path(__file__).resolve().parents[1]
SKRIPT = WURZEL / "scripts" / "sprintbericht.py"


class SprintberichtTest(unittest.TestCase):
    def test_bericht_hat_erwartete_schluessel(self):
        daten = bericht_modul.bericht(WURZEL)
        self.assertEqual(
            set(daten),
            {"status", "stat", "dateien", "anzahl_dateien", "anzahl_untracked",
             "sprint_dateien", "anzahl_sprint_dateien"},
        )
        self.assertIsInstance(daten["status"], str)
        self.assertIsInstance(daten["stat"], str)
        self.assertIsInstance(daten["anzahl_dateien"], int)
        self.assertIsInstance(daten["anzahl_untracked"], int)

    def test_bericht_dateien_ist_liste(self):
        daten = bericht_modul.bericht(WURZEL)
        self.assertIsInstance(daten["dateien"], list)
        self.assertTrue(all(isinstance(d, str) for d in daten["dateien"]))

    def test_markdown_enthaelt_titel_und_keine_secrets(self):
        daten = {"status": " M scripts/sprintbericht.py", "stat": " 1 file changed", "dateien": ["scripts/sprintbericht.py"]}
        text = bericht_modul.markdown(daten)
        self.assertIn("# Sprintbericht", text)
        self.assertIn("```", text)
        self.assertNotIn("ghp_1234567890abcdef", text)
        self.assertNotIn("api_key=", text)
        self.assertNotIn("TOKEN=xyz", text)

    def test_zaehlt_einzelne_untracked_dateien(self):
        with (
            patch.object(bericht_modul, "git_status", return_value=" M README.md\0?? neu/a\0?? neu/b\0"),
            patch.object(bericht_modul, "git_stat", return_value=""),
        ):
            daten = bericht_modul.bericht(WURZEL)
        self.assertEqual(daten["anzahl_dateien"], 3)
        self.assertEqual(daten["anzahl_untracked"], 2)
        self.assertIn("Dateien: 3 (2 untracked", bericht_modul.markdown(daten))

    def test_git_status_mit_sonderzeichen_und_ohne_head(self):
        with tempfile.TemporaryDirectory(dir=WURZEL) as temp:
            wurzel = Path(temp)
            subprocess.run(["git", "init", "-q", temp], check=True)
            name = "ein -> sprint\r\nDatei.txt"
            (wurzel / name).write_text("Beispiel\n", encoding="utf-8")
            (wurzel / "index.txt").write_text("Index\n", encoding="utf-8")
            subprocess.run(["git", "-C", temp, "add", "index.txt"], check=True)
            daten = bericht_modul.bericht(wurzel)
            self.assertCountEqual(daten["dateien"], [name, "index.txt"])
            self.assertEqual(daten["anzahl_untracked"], 1)
            self.assertIn("index.txt", daten["stat"])
            self.assertIn(repr(name), daten["status"])

    def test_erfasst_keine_uebergeordneten_dateien(self):
        with tempfile.TemporaryDirectory() as temp:
            wurzel = Path(temp)
            subprocess.run(["git", "init", "-q", temp], check=True)
            (wurzel / "ausserhalb.txt").write_text("privat\n", encoding="utf-8")
            unterordner = wurzel / "innen"
            unterordner.mkdir()
            bericht = bericht_modul.bericht(unterordner)
            self.assertEqual(bericht["dateien"], [])
            self.assertEqual(bericht["status"], bericht_modul.NICHT_VERFUEGBAR)

    def test_git_status_deaktiviert_fsmonitor_und_optionale_schreibvorgaenge(self):
        with patch.object(bericht_modul.subprocess, "run") as git:
            git.return_value = subprocess.CompletedProcess(args=[], returncode=0, stdout=b"")
            self.assertEqual(bericht_modul.git_status(WURZEL), "")
        args = git.call_args.args[0]
        self.assertIn("--no-optional-locks", args)
        self.assertIn("core.fsmonitor=false", args)

    def test_umbenennung_zaehlt_nur_ziel(self):
        self.assertEqual(
            bericht_modul._eintraege("R  neu -> datei\0alt\0?? extra\0"),
            [("R ", "neu -> datei", "alt"), ("??", "extra", None)],
        )

    def test_ungueltige_wurzel_ist_nicht_sauber(self):
        text = bericht_modul.markdown(bericht_modul.bericht(WURZEL / "nicht-vorhanden"))
        self.assertIn("Dateien: unbekannt", text)
        self.assertNotIn("keine Änderungen", text)

    def test_markdown_waehlt_zaun_nach_inhalt(self):
        self.assertIn("`````\n````\n`````", bericht_modul.markdown({"status": "````"}))

    def test_cli_schreibt_neue_datei_ohne_zu_ueberschreiben(self):
        with tempfile.TemporaryDirectory(dir=WURZEL) as temp:
            ziel = Path(temp) / "neu" / "bericht.md"
            befehl = [sys.executable, str(SKRIPT), "--ausgabe", str(ziel)]
            erster = subprocess.run(befehl, capture_output=True, text=True, check=True)
            self.assertEqual(erster.stdout, "")
            vorher = ziel.read_text(encoding="utf-8")
            self.assertTrue(vorher.startswith("# Sprintbericht\n"))
            zweiter = subprocess.run(befehl, capture_output=True, text=True)
            self.assertEqual(zweiter.returncode, 2)
            self.assertIn("konnte nicht geschrieben werden", zweiter.stderr)
            self.assertEqual(ziel.read_text(encoding="utf-8"), vorher)

    def test_cli_streng_meldet_fehlende_git_daten(self):
        with tempfile.TemporaryDirectory(dir=WURZEL) as temp:
            befehl = [sys.executable, str(SKRIPT), "--wurzel", str(Path(temp) / "fehlt")]
            normal = subprocess.run(befehl, capture_output=True, text=True, check=True)
            streng = subprocess.run([*befehl, "--streng"], capture_output=True, text=True)
            self.assertEqual(streng.returncode, 1)
            self.assertEqual(normal.stdout, streng.stdout)
            self.assertIn("Dateien: unbekannt", streng.stdout)

    def test_main_hilfe_laueft(self):
        ergebnis = subprocess.run(
            [sys.executable, str(SKRIPT), "--hilfe"],
            capture_output=True, text=True, timeout=120, check=False,
        )
        self.assertEqual(ergebnis.returncode, 0)
        self.assertIn("--wurzel", ergebnis.stdout)
        self.assertIn("--ausgabe", ergebnis.stdout)


if __name__ == "__main__":
    unittest.main()
