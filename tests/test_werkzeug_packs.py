"""Installation der lokalen Packs ohne Netzwerk und ohne Überschreiben."""

import errno
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import werkzeug_packs  # noqa: E402


class PackTests(unittest.TestCase):
    @staticmethod
    def create_skill(source, name):
        skill = source / name
        skill.mkdir(parents=True)
        (skill / "SKILL.md").write_text("skill", encoding="utf-8")
        return skill

    def test_installs_complete_skill_and_refuses_overwrite(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "source"
            skill = source / "openhands-devbox-frontend-ux"
            (skill / "references").mkdir(parents=True)
            (skill / "SKILL.md").write_text("skill", encoding="utf-8")
            (skill / "references" / "guide.md").write_text("guide", encoding="utf-8")
            target = root / "project"
            target.mkdir()
            result = werkzeug_packs.install("oberflaeche", target, source)
            installed = Path(result["target"]) / skill.name
            self.assertEqual((installed / "references" / "guide.md").read_text(), "guide")
            with self.assertRaisesRegex(ValueError, "bereits vorhanden"):
                werkzeug_packs.install("oberflaeche", target, source)
            skipped = werkzeug_packs.install("oberflaeche", target, source, skip_existing=True)
            self.assertEqual(skipped["skipped"], [skill.name])
            self.assertEqual((installed / "SKILL.md").read_text(), "skill")

    def test_selects_bounded_local_packs(self):
        self.assertEqual(werkzeug_packs.select_packs("build an audit suite"), ("entwicklung", "qualitaet"))
        self.assertEqual(
            werkzeug_packs.select_packs("Android UI mit MCP verbinden"),
            ("entwicklung", "qualitaet", "oberflaeche", "integrationen"),
        )
        self.assertIn("oberflaeche", werkzeug_packs.select_packs("", "frontend"))
        self.assertEqual(werkzeug_packs.select_packs("", "swarm"), tuple(werkzeug_packs.PACKS))
        with self.assertRaisesRegex(ValueError, "Unbekanntes Profil"):
            werkzeug_packs.select_packs("https://fremde.example/tool", "../extern")

    def test_includes_atlas_in_the_bundled_development_pack(self):
        capability = "openhands-devbox-capability-atlas"
        with tempfile.TemporaryDirectory() as folder:
            target = Path(folder)
            installed = werkzeug_packs.install("entwicklung", target, skip_existing=True)
            self.assertIn(capability, installed["installed"])
            document = target / ".agents" / "skills" / capability / "SKILL.md"
            self.assertIn("# Fähigkeitsatlas", document.read_text(encoding="utf-8"))
            again = werkzeug_packs.install("entwicklung", target, skip_existing=True)
            self.assertIn(capability, again["skipped"])
            self.assertEqual(again["installed"], [])

    def test_rejects_symlink_source(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / "source"
            source.mkdir()
            (source / "openhands-devbox-frontend-ux").symlink_to(root, target_is_directory=True)
            target = root / "target"
            target.mkdir()
            with self.assertRaisesRegex(ValueError, "Link"):
                werkzeug_packs.install("oberflaeche", target, source)
            self.assertFalse((target / ".agents").exists())

    def test_preflight_validates_entire_automatic_batch_before_creating_target_tree(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source, target = root / "source", root / "target"
            target.mkdir()
            self.create_skill(source, "openhands-devbox-frontend-ux")
            with self.assertRaisesRegex(ValueError, "Skill fehlt"):
                werkzeug_packs.install_packs(("oberflaeche", "integrationen"), target, source)
            self.assertEqual(list(target.iterdir()), [])

    def test_failed_stage_leaves_no_partial_skill(self):
        with tempfile.TemporaryDirectory() as folder:
            target = Path(folder)

            def failing_stage(path, snapshot):
                path.mkdir()
                (path / "partial.md").write_text("partial", encoding="utf-8")
                raise OSError("simulated disk failure")

            with (
                patch.object(werkzeug_packs, "_stage_skill", side_effect=failing_stage),
                self.assertRaisesRegex(OSError, "disk failure"),
            ):
                werkzeug_packs.install("entwicklung", target)
            self.assertEqual(list(target.iterdir()), [])

    def test_failed_publish_rolls_back_across_packs_and_preserves_a_racing_directory(self):
        with tempfile.TemporaryDirectory() as folder:
            target = Path(folder)
            skills = target / ".agents" / "skills"
            original_publish = werkzeug_packs._publish

            def racing_publish(source, destination):
                if destination.name == "openhands-devbox-integrations":
                    destination.mkdir()
                original_publish(source, destination)

            with patch.object(werkzeug_packs, "_publish", side_effect=racing_publish), self.assertRaises(OSError) as exc:
                werkzeug_packs.install_packs(("oberflaeche", "integrationen"), target)
            self.assertEqual(exc.exception.errno, errno.EEXIST)
            self.assertEqual([x.name for x in skills.iterdir()], ["openhands-devbox-integrations"])
            self.assertEqual(list((skills / "openhands-devbox-integrations").iterdir()), [])

    def test_existing_skills_with_nested_symlinks_are_never_skipped(self):
        with tempfile.TemporaryDirectory() as folder:
            target = Path(folder)
            skill = self.create_skill(target / ".agents" / "skills", "openhands-devbox-frontend-ux")
            (skill / "unsafe").symlink_to(target, target_is_directory=True)
            with self.assertRaisesRegex(ValueError, "Link"):
                werkzeug_packs.install("oberflaeche", target, skip_existing=True)

    def test_rejects_bundled_shell_executable_and_link_without_writes(self):
        for unsafe in ("run.sh", "run.md", "alias.md"):
            with self.subTest(unsafe=unsafe), tempfile.TemporaryDirectory() as folder:
                root = Path(folder)
                source, target = root / "source", root / "target"
                target.mkdir()
                skill = self.create_skill(source, "openhands-devbox-frontend-ux")
                extra = skill / unsafe
                if unsafe == "run.sh":
                    extra.write_text("#!/bin/sh\n", encoding="utf-8")
                elif unsafe == "run.md":
                    extra.write_text("executable", encoding="utf-8")
                    extra.chmod(0o755)
                else:
                    os.link(skill / "SKILL.md", extra)
                with self.assertRaisesRegex(ValueError, "ausführbare|Hardlink"):
                    werkzeug_packs.install("oberflaeche", target, source)
                self.assertEqual(list(target.iterdir()), [])

    def test_plan_is_read_only_and_matches_install_fingerprint(self):
        with tempfile.TemporaryDirectory() as folder:
            target = Path(folder)
            command = [sys.executable, str(Path(werkzeug_packs.__file__)), "--pack", "oberflaeche", "--target", folder]
            preview = json.loads(subprocess.check_output([*command, "--plan"], text=True))
            self.assertEqual(list(target.iterdir()), [])
            self.assertEqual(preview["installed"], [])
            self.assertEqual(preview["planned"], ["openhands-devbox-frontend-ux"])
            self.assertRegex(preview["audit"][0]["content_sha256"], r"^[0-9a-f]{64}$")
            published = json.loads(subprocess.check_output(command, text=True))
            self.assertEqual(published["installed"], preview["planned"])
            self.assertEqual(published["audit"], preview["audit"])

    def test_bounds_python_selection_and_documents(self):
        with self.assertRaisesRegex(ValueError, "Größenbegrenzung"):
            werkzeug_packs.select_packs("x" * (werkzeug_packs.MAX_TASK + 1), "swarm")
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source, target = root / "source", root / "target"
            target.mkdir()
            skill = self.create_skill(source, "openhands-devbox-frontend-ux")
            (skill / "big.md").write_bytes(b"x" * (werkzeug_packs.MAX_FILE_BYTES + 1))
            with self.assertRaisesRegex(ValueError, "zu groß"):
                werkzeug_packs.install("oberflaeche", target, source)
            self.assertEqual(list(target.iterdir()), [])


if __name__ == "__main__":
    unittest.main()
