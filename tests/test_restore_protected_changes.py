from __future__ import annotations

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "scripts" / "restore-protected-changes.py"


def run(*args: str, cwd: Path) -> str:
    completed = subprocess.run(args, cwd=cwd, check=True, text=True, capture_output=True)
    return completed.stdout


def create_repo(root: Path) -> None:
    run("git", "init", "-q", cwd=root)
    run("git", "config", "user.email", "test@example.invalid", cwd=root)
    run("git", "config", "user.name", "Test", cwd=root)


class RestoreProtectedChangesTests(unittest.TestCase):
    def test_reverts_protected_tracked_changes_and_keeps_normal_code(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / ".github/workflows").mkdir(parents=True)
            (repo / ".github/workflows/ci.yml").write_text("safe: true\n")
            (repo / ".env.example").write_text("PLACEHOLDER=example\n")
            (repo / "app.py").write_text("safe = True\n")
            run("git", "add", ".", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)

            (repo / ".github/workflows/ci.yml").write_text("unsafe: true\n")
            (repo / ".env.example").write_text("PLACEHOLDER=updated\n")
            (repo / "app.py").write_text("safe = False\n")
            (repo / ".github/workflows/new.yml").write_text("name: injected\n")

            run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertEqual((repo / ".github/workflows/ci.yml").read_text(), "safe: true\n")
            self.assertFalse((repo / ".github/workflows/new.yml").exists())
            self.assertEqual((repo / ".env.example").read_text(), "PLACEHOLDER=updated\n")
            self.assertEqual((repo / "app.py").read_text(), "safe = False\n")

    def test_removes_both_ends_of_rename_from_protected_workflow(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / ".github/workflows").mkdir(parents=True)
            source = repo / ".github/workflows/ci.yml"
            source.write_text("name: safe workflow\n")
            run("git", "add", ".", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)

            run("git", "mv", ".github/workflows/ci.yml", "app.yml", cwd=repo)
            output = run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertIn("Protected change reverted: .github/workflows/ci.yml", output)
            self.assertTrue(source.exists())
            self.assertEqual(source.read_text(), "name: safe workflow\n")
            self.assertFalse((repo / "app.yml").exists())
            self.assertEqual(run("git", "status", "--porcelain", cwd=repo), "")

    def test_removes_copy_of_protected_file_under_neutral_name(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            protected = repo / "config/.env.production"
            protected.write_text("API_TOKEN=placeholder-secret-value\n")
            run("git", "add", ".", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)

            (repo / "copied-config.txt").write_bytes(protected.read_bytes())
            output = run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertIn("Protected", output)
            self.assertFalse((repo / "copied-config.txt").exists())
            self.assertEqual(protected.read_text(), "API_TOKEN=placeholder-secret-value\n")
            self.assertEqual(run("git", "status", "--porcelain", cwd=repo), "")

    def test_removes_secret_value_copied_into_neutral_filename(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            protected = repo / "config/.env.production"
            secret = "ghp_0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
            protected.write_text(f"GITHUB_ACCESS_KEY={secret}\nOTHER=value\n")
            run("git", "add", ".", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)

            (repo / "notes.md").write_text(f"debug output: {secret}\n")
            output = run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertNotIn(secret, output)
            self.assertFalse((repo / "notes.md").exists())
            self.assertEqual(protected.read_text(), f"GITHUB_ACCESS_KEY={secret}\nOTHER=value\n")
            self.assertEqual(run("git", "status", "--porcelain", cwd=repo), "")

    def test_blocks_secret_in_tracked_file_without_discarding_changes(self) -> None:
        for staged in (False, True):
            with self.subTest(staged=staged), tempfile.TemporaryDirectory() as temp:
                repo = Path(temp)
                create_repo(repo)
                (repo / "config").mkdir()
                secret = "test_secret_0123456789abcdef"
                protected = repo / "config/.env.production"
                protected.write_text(f"API_TOKEN={secret}\n")
                notes = repo / "notes.md"
                notes.write_text("Original notes\n")
                run("git", "add", ".", cwd=repo)
                run("git", "add", "-f", "--", "config/.env.production", cwd=repo)
                run("git", "commit", "-qm", "initial", cwd=repo)
                updated = f"Important work\n{secret}\n"
                notes.write_text(updated)
                if staged:
                    run("git", "add", "notes.md", cwd=repo)

                result = subprocess.run([sys.executable, str(SCRIPT), str(repo)], cwd=repo,
                                        capture_output=True, text=True, check=False)

                self.assertNotEqual(result.returncode, 0)
                self.assertIn("publication blocked", result.stderr)
                self.assertNotIn(secret, result.stdout + result.stderr)
                self.assertEqual(notes.read_text(), updated)
                self.assertEqual(protected.read_text(), f"API_TOKEN={secret}\n")

    def test_accepts_clean_tracked_changes(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            (repo / "config/.env.production").write_text("API_TOKEN=test_secret_0123456789abcdef\n")
            notes = repo / "notes.md"
            notes.write_text("Original notes\n")
            run("git", "add", ".", cwd=repo)
            run("git", "add", "-f", "--", "config/.env.production", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)
            notes.write_text("Ordinary edit\n")

            run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertEqual(notes.read_text(), "Ordinary edit\n")

    def test_blocks_secret_in_tracked_symlink_target(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            secret = "test_secret_0123456789abcdef"
            (repo / "config/.env.production").write_text(f"API_TOKEN={secret}\n")
            link = repo / "notes-link"
            link.symlink_to("safe-target")
            run("git", "add", ".", cwd=repo)
            run("git", "add", "-f", "--", "config/.env.production", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)
            link.unlink()
            link.symlink_to(secret)

            result = subprocess.run([sys.executable, str(SCRIPT), str(repo)], cwd=repo,
                                    capture_output=True, text=True, check=False)

            self.assertNotEqual(result.returncode, 0)
            self.assertNotIn(secret, result.stdout + result.stderr)
            self.assertEqual(str(link.readlink()), secret)

    def test_blocks_unscannable_large_changed_files(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            (repo / "config/.env.production").write_text("API_TOKEN=test_secret_0123456789abcdef\n")
            notes = repo / "notes.md"
            notes.write_text("Original\n")
            run("git", "add", ".", cwd=repo)
            run("git", "add", "-f", "--", "config/.env.production", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)
            notes.write_bytes(b"x" * (10 * 1024 * 1024 + 1))

            result = subprocess.run([sys.executable, str(SCRIPT), str(repo)], cwd=repo,
                                    capture_output=True, text=True, check=False)

            self.assertNotEqual(result.returncode, 0)
            self.assertIn("scan incomplete", result.stderr)
            self.assertEqual(notes.stat().st_size, 10 * 1024 * 1024 + 1)

    def test_redacts_secret_in_new_file_name_from_logs(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            secret = "test_secret_0123456789abcdef"
            (repo / "config/.env.production").write_text(f"API_TOKEN={secret}\n")
            run("git", "add", ".", cwd=repo)
            run("git", "add", "-f", "--", "config/.env.production", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)
            copied = repo / f"{secret}.txt"
            copied.write_text(f"copy {secret}\n")

            result = subprocess.run([sys.executable, str(SCRIPT), str(repo)], cwd=repo,
                                    capture_output=True, text=True, check=False)

            self.assertEqual(result.returncode, 0)
            self.assertFalse(copied.exists())
            self.assertNotIn(secret, result.stdout + result.stderr)
            self.assertIn("<redacted>", result.stdout)

    def test_literal_path_prevents_removal_of_unrelated_files(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            secret = "test_secret_0123456789abcdef"
            (repo / "config/.env.production").write_text(f"API_TOKEN={secret}\n")
            notes = repo / "notes.md"
            notes.write_text("Important notes\n")
            run("git", "add", ".", cwd=repo)
            run("git", "add", "-f", "--", "config/.env.production", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)
            copied = repo / "*.md"
            copied.write_text(f"copy {secret}\n")

            run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertFalse(copied.exists())
            self.assertEqual(notes.read_text(), "Important notes\n")
            self.assertEqual(run("git", "status", "--porcelain", cwd=repo), "")

    def test_keeps_documentation_with_long_public_endpoint_from_env_file(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            protected = repo / "config/.env.production"
            endpoint = "https://public.example.invalid/api/v1/very/long/public/path"
            protected.write_text(f"PUBLIC_ENDPOINT={endpoint}\n")
            run("git", "add", ".", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)

            documentation = repo / "endpoint-docs.md"
            documentation.write_text(f"Public service endpoint: {endpoint}\n")
            run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertTrue(documentation.exists())
            self.assertIn(endpoint, documentation.read_text())
            self.assertEqual(protected.read_text(), f"PUBLIC_ENDPOINT={endpoint}\n")

    def test_reverts_env_and_private_key_files(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / "config").mkdir()
            (repo / ".gitignore").write_text(".env.local\n")
            (repo / "config/.env.production").write_text("TOKEN=placeholder\n")
            (repo / ".env.local").write_text("TOKEN=placeholder\n")
            (repo / "id_ed25519").write_text("placeholder\n")
            run("git", "add", ".", cwd=repo)
            run("git", "add", "-f", "--", ".env.local", "config/.env.production", "id_ed25519", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)
            tracked = run("git", "ls-files", cwd=repo).splitlines()
            self.assertTrue({".env.local", "config/.env.production", "id_ed25519"} <= set(tracked))

            (repo / ".env.local").write_text("TOKEN=changed\n")
            (repo / "config/.env.production").write_text("TOKEN=changed\n")
            (repo / "id_ed25519").write_text("changed\n")
            run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertEqual((repo / ".env.local").read_text(), "TOKEN=placeholder\n")
            self.assertEqual((repo / "config/.env.production").read_text(), "TOKEN=placeholder\n")
            self.assertEqual((repo / "id_ed25519").read_text(), "placeholder\n")

    def test_restores_deleted_tracked_protected_file(self) -> None:
        for staged in (False, True):
            with self.subTest(staged=staged), tempfile.TemporaryDirectory() as temp:
                repo = Path(temp)
                create_repo(repo)
                (repo / ".gitignore").write_text(".env.local\n")
                protected = repo / ".env.local"
                protected.write_text("TOKEN=placeholder\n")
                run("git", "add", ".gitignore", cwd=repo)
                run("git", "add", "-f", "--", ".env.local", cwd=repo)
                run("git", "commit", "-qm", "initial", cwd=repo)
                protected.unlink()
                if staged:
                    run("git", "add", "-u", cwd=repo)

                run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

                self.assertEqual(protected.read_text(), "TOKEN=placeholder\n")
                self.assertEqual(run("git", "status", "--porcelain", cwd=repo), "")

    def test_keeps_ignored_untracked_protected_file(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            repo = Path(temp)
            create_repo(repo)
            (repo / ".gitignore").write_text(".env.local\n")
            run("git", "add", ".gitignore", cwd=repo)
            run("git", "commit", "-qm", "initial", cwd=repo)
            protected = repo / ".env.local"
            protected.write_text("TOKEN=local-only\n")

            run(sys.executable, str(SCRIPT), str(repo), cwd=repo)

            self.assertEqual(protected.read_text(), "TOKEN=local-only\n")
            self.assertEqual(run("git", "status", "--porcelain", cwd=repo), "")


if __name__ == "__main__":
    unittest.main()
