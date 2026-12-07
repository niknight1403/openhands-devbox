"""Wachen fuer die Android-Toolchain: Einrichtungsskript und Dokumentation.

Ohne dieses Skript ist eine frische Sandbox oder ein Codespace ohne Android-SDK
nicht buildfaehig; die Warnungen hier verhindern, dass es still verschwindet.
"""

import subprocess
import unittest
from pathlib import Path

WURZEL = Path(__file__).resolve().parents[1]
SKRIPT = WURZEL / "scripts" / "setup_android_sdk.sh"
DOKU = WURZEL / "docs" / "ANDROID-APP.md"


class SetupSkriptTest(unittest.TestCase):
    def test_skript_existiert_und_ist_ausfuehrbar(self):
        self.assertTrue(SKRIPT.is_file(), "scripts/setup_android_sdk.sh fehlt")
        self.assertTrue(SKRIPT.stat().st_mode & 0o111, "Setup-Skript ist nicht ausfuehrbar")

    def test_skript_ist_syntaktisch_gueltig(self):
        ergebnis = subprocess.run(["bash", "-n", str(SKRIPT)], capture_output=True, text=True)
        self.assertEqual(ergebnis.returncode, 0, ergebnis.stderr.strip())

    def test_skript_installiert_die_workflow_pakete(self):
        text = SKRIPT.read_text(encoding="utf-8")
        for paket in ("platform-tools", "platforms;android-34", "build-tools;34.0.0"):
            with self.subTest(paket=paket):
                self.assertIn(paket, text)
        self.assertIn("cmdline-tools", text)
        self.assertIn("local.properties", text)

    def test_doku_verweist_auf_das_skript(self):
        self.assertIn("scripts/setup_android_sdk.sh", DOKU.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
