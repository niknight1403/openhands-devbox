"""Wachen fuer die Android-Toolchain: Einrichtungsskript und Dokumentation.

Ohne dieses Skript ist eine frische Sandbox oder ein Codespace ohne Android-SDK
nicht buildfaehig; die Warnungen hier verhindern, dass es still verschwindet.
"""

import os
import shutil
import subprocess
import tempfile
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

    def test_alternativer_einstieg_delegiert(self):
        wrapper = WURZEL / "sdk-setup" / "setup_android_sdk.sh"
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "scripts").mkdir()
            (root / "sdk-setup").mkdir()
            shutil.copyfile(wrapper, root / "sdk-setup" / wrapper.name)
            (root / "scripts" / SKRIPT.name).write_text(
                '#!/bin/bash\n[[ "$1" == "probe" ]]\n', encoding="utf-8"
            )
            subprocess.run(
                ["bash", str(root / "sdk-setup" / wrapper.name), "probe"], check=True
            )

    def test_unvollstaendiges_sdk_wird_nicht_geloescht(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            java = root / "jdk" / "bin" / "java"
            java.parent.mkdir(parents=True)
            java.write_text('#!/bin/bash\necho \'openjdk version "17.0.1"\' >&2\n')
            java.chmod(0o755)
            latest = root / "sdk" / "cmdline-tools" / "latest"
            latest.mkdir(parents=True)
            sentinel = latest / "vorhanden"
            sentinel.write_text("unveraendert")
            env = dict(os.environ, JAVA_HOME=str(root / "jdk"),
                       ANDROID_SDK_ROOT=str(root / "sdk"))
            result = subprocess.run(
                ["bash", str(SKRIPT)], env=env, capture_output=True, text=True
            )
            self.assertEqual(result.returncode, 3, result.stderr)
            self.assertEqual(sentinel.read_text(), "unveraendert")

    def test_lokale_gradle_einstellungen_bleiben_erhalten(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "scripts").mkdir()
            (root / "android").mkdir()
            shutil.copyfile(SKRIPT, root / "scripts" / SKRIPT.name)
            props = root / "android" / "local.properties"
            props.write_text("custom.setting=keep")
            java = root / "jdk" / "bin" / "java"
            java.parent.mkdir(parents=True)
            java.write_text('#!/bin/bash\necho \'openjdk version "17.0.1"\' >&2\n')
            java.chmod(0o755)
            manager = root / "sdk" / "cmdline-tools" / "latest" / "bin" / "sdkmanager"
            manager.parent.mkdir(parents=True)
            manager.write_text(
                "#!/bin/bash\n"
                "mkdir -p \"$ANDROID_SDK_ROOT/platform-tools\" \"$ANDROID_SDK_ROOT/platforms/android-34\" \"$ANDROID_SDK_ROOT/build-tools/34.0.0\"\n"
                "touch \"$ANDROID_SDK_ROOT/platform-tools/adb\" \"$ANDROID_SDK_ROOT/platforms/android-34/android.jar\" \"$ANDROID_SDK_ROOT/build-tools/34.0.0/aapt\" \"$ANDROID_SDK_ROOT/build-tools/34.0.0/apksigner\"\n"
                "exit 0\n"
            )
            manager.chmod(0o755)
            env = dict(os.environ, JAVA_HOME=str(root / "jdk"),
                       ANDROID_SDK_ROOT=str(root / "sdk"), ANDROID_SDK_LINK_GLOBAL="0")
            for _ in range(2):
                subprocess.run(["bash", str(root / "scripts" / SKRIPT.name)],
                               env=env, capture_output=True, check=True)
            self.assertEqual(props.read_text().splitlines(),
                             ["custom.setting=keep", "sdk.dir=" + str(root / "sdk")])


if __name__ == "__main__":
    unittest.main()
