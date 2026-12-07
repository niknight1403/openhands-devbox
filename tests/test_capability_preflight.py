"""Offline tests for the agent's runtime capability preflight."""

import hashlib
import importlib.util
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / ".agents/skills/openhands-devbox-autonomous-development/scripts/capability_preflight.py"
SPEC = importlib.util.spec_from_file_location("capability_preflight", SCRIPT)
preflight = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(preflight)


class CapabilityPreflightTests(unittest.TestCase):
    def test_reports_markers_and_ambiguous_lockfiles_without_reading_contents(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            for name in ("package.json", "pnpm-lock.yaml", "yarn.lock", "pyproject.toml"):
                (root / name).write_bytes(b"\xff")
            (root / "android").mkdir()
            wrapper = root / "android" / "gradlew"
            wrapper.write_text("must not run", encoding="utf-8")
            wrapper.chmod(0o644)
            with mock.patch.object(preflight.shutil, "which", side_effect=lambda name: "/bin/git" if name == "git" else None):
                report = preflight.inspect(root)
        self.assertTrue(report["tools_on_path"]["git"])
        self.assertFalse(report["tools_on_path"]["python3"])
        self.assertTrue(report["node"]["package_json_present"])
        self.assertEqual(report["node"]["lockfile_managers"], ["pnpm", "yarn"])
        self.assertTrue(report["node"]["multiple_package_managers"])
        self.assertEqual(report["python"]["project_markers"], ["pyproject.toml"])
        self.assertEqual(report["android"]["gradle_wrappers"], [{"path": "android/gradlew", "executable": False}])

    def test_missing_root_fails_without_executing_project_code(self):
        with tempfile.TemporaryDirectory() as folder:
            result = subprocess.run([sys.executable, str(SCRIPT), "--root", str(Path(folder) / "missing")],
                                    text=True, capture_output=True, check=False)
        self.assertEqual(result.returncode, 2)
        self.assertIn("Preflight failed", result.stderr)

    def test_cli_outputs_valid_json_for_empty_project(self):
        with tempfile.TemporaryDirectory() as folder:
            result = subprocess.run([sys.executable, str(SCRIPT), "--root", folder],
                                    text=True, capture_output=True, check=True)
        report = json.loads(result.stdout)
        self.assertFalse(report["node"]["package_json_present"])
        self.assertEqual(report["node"]["lockfiles"], [])
        self.assertEqual(report["python"]["project_markers"], [])
        self.assertEqual(report["android"]["gradle_wrappers"], [])
        self.assertTrue(report["limitations"])

    def test_trusted_prompt_pins_the_script_hash(self):
        digest = hashlib.sha256(SCRIPT.read_bytes()).hexdigest()
        self.assertIn(digest, (ROOT / "AGENTS.md").read_text(encoding="utf-8"))
        self.assertIn("python3 -I", (ROOT / "AGENTS.md").read_text(encoding="utf-8"))

    def test_installed_skill_contains_runnable_preflight(self):
        with tempfile.TemporaryDirectory() as folder:
            target = Path(folder)
            subprocess.run([sys.executable, str(ROOT / "scripts/werkzeug_packs.py"), "--pack", "entwicklung",
                            "--target", str(target)], capture_output=True, text=True, check=True)
            installed = target / ".agents/skills/openhands-devbox-autonomous-development/scripts/capability_preflight.py"
            (installed.parent / "json.py").write_text("raise RuntimeError('untrusted import')", encoding="utf-8")
            result = subprocess.run([sys.executable, "-I", str(installed), "--root", str(target)],
                                    capture_output=True, text=True, check=True)
        self.assertFalse(json.loads(result.stdout)["node"]["package_json_present"])

    def test_same_package_manager_lockfiles_are_not_ambiguous(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / "package-lock.json").touch()
            (root / "npm-shrinkwrap.json").touch()
            node = preflight.inspect(root)["node"]
        self.assertEqual(node["lockfile_managers"], ["npm"])
        self.assertFalse(node["multiple_package_managers"])


if __name__ == "__main__":
    unittest.main()
