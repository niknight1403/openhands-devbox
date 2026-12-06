"""CI contract for the isolated UI emulator job; no real phone access."""

import unittest
from pathlib import Path

from scripts import android_ui_smoke


class TestAndroidUiSmoke(unittest.TestCase):
    def test_refuses_real_device_and_default_adb_port(self):
        for serial, port in (("phone", "5038"), ("emulator-5556", "5037")):
            with self.subTest(serial=serial, port=port), self.assertRaises(ValueError):
                android_ui_smoke.smoke("/nonexistent/adb", port, serial, Path("."))

    def test_workflow_downloads_apk_from_needs_job(self):
        workflow = (Path(__file__).resolve().parents[1] / ".github/workflows/android-build.yml").read_text(
            encoding="utf-8"
        )
        job = workflow.split("  emulator-smoke:", 1)[1]
        self.assertIn("needs: apk", job)
        self.assertIn("actions/download-artifact@v4", job)
        self.assertIn('bash scripts/android_emulator_smoke.sh', job)
        self.assertNotIn("continue-on-error", job)


if __name__ == "__main__":
    unittest.main()
