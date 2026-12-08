"""Offline regression checks for manual Swarm admission, budgets and recovery."""

import errno
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import Mock

import yaml

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
from openhands_local_snapshot import record_with_local_recovery  # noqa: E402

WORKFLOW = yaml.safe_load((ROOT / ".github/workflows/openhands-task.yml").read_text(encoding="utf-8"))
STEPS = WORKFLOW["jobs"]["openhands"]["steps"]
PROJECT = next(step["run"] for step in STEPS if step["name"] == "Projekt laden")
EXECUTE = next(step["run"] for step in STEPS if step["name"] == "OpenHands-Superagent ausführen")


class SwarmAdmission(unittest.TestCase):
    def execute_admission(self, temporary, **changes):
        repo = "niknight1403/openhands-devbox"
        path = Path(temporary)
        settings = path / "control/config"
        settings.mkdir(parents=True, exist_ok=True)
        (settings / "targets.txt").write_text("openhands-devbox\n", encoding="utf-8")
        envfile = path / "github-env"
        envfile.write_text("", encoding="utf-8")
        args = {
            "PATH": os.environ["PATH"],
            "GITHUB_WORKFLOW_REF": f"{repo}/.github/workflows/openhands-task.yml@refs/heads/main",
            "GITHUB_REPOSITORY": repo,
            "GITHUB_EVENT_NAME": "workflow_dispatch",
            "GITHUB_ENV": str(envfile),
            "TARGET_INPUT": "openhands-devbox",
            "PROJECT_INPUT": "",
            "REQUESTED_PROFILE": "swarm",
            "REQUESTED_TASK": "Navigation testen",
            **changes,
        }
        result = subprocess.run(["bash", "-c", PROJECT], cwd=path, env=args, text=True, capture_output=True)
        return result, envfile.read_text(encoding="utf-8")

    def test_only_direct_manual_nonempty_task_for_allowed_repo(self):
        with tempfile.TemporaryDirectory() as folder:
            result, output = self.execute_admission(folder)
            self.assertEqual(result.returncode, 0)
            self.assertIn("SWARM_DISPATCH_ALLOWED=1", output)
            cases = (
                {"GITHUB_EVENT_NAME": "schedule"},
                {"GITHUB_EVENT_NAME": "workflow_call"},
                {"GITHUB_WORKFLOW_REF": "niknight1403/openhands-devbox/.github/workflows/caller.yml@refs/heads/main"},
                {"REQUESTED_TASK": " \t\n"},
                {"TARGET_INPUT": "kein-ziel"},
            )
            for changes in cases:
                with self.subTest(changes=changes):
                    result, output = self.execute_admission(folder, **changes)
                    self.assertNotEqual(result.returncode, 0)
                    self.assertNotIn("SWARM_DISPATCH_ALLOWED=1", output)

    def test_schedule_with_no_explicit_profile_remains_superagent(self):
        with tempfile.TemporaryDirectory() as folder:
            result, output = self.execute_admission(folder, GITHUB_EVENT_NAME="schedule", REQUESTED_PROFILE="")
            self.assertEqual(result.returncode, 0)
            self.assertIn("DEFAULT_PROFILE=superagent", output)
            self.assertIn("SWARM_DISPATCH_ALLOWED=0", output)


class LocalRecovery(unittest.TestCase):
    def test_snapshot_retains_original_compatible_event_format(self):
        with tempfile.TemporaryDirectory() as folder:
            directory = Path(folder)
            state = directory / "state"
            basis = directory / "conversations"
            (basis / "old").mkdir(parents=True)
            (basis / "new").mkdir()
            (basis / "stray-file").touch()
            self.assertFalse(record_with_local_recovery(state, basis, directory / "marker"))
            self.assertEqual(json.loads(state.read_text()), ["new", "old"])

    def test_transient_snapshot_error_retries_once_per_runner(self):
        with tempfile.TemporaryDirectory() as folder:
            directory = Path(folder)
            state = directory / "state"
            marker = directory / "marker"
            recoverable = Mock(side_effect=[OSError(errno.EAGAIN, "temporary"), None])
            self.assertTrue(record_with_local_recovery(state, directory, marker, record=recoverable))
            self.assertEqual(recoverable.call_count, 2)
            fresh_role = Mock(side_effect=OSError(errno.EINTR, "temporary"))
            with self.assertRaises(FileExistsError):
                record_with_local_recovery(state, directory, marker, record=fresh_role)
            self.assertEqual(fresh_role.call_count, 1)

    def test_timeout_unknown_and_permission_fail_without_repair(self):
        with tempfile.TemporaryDirectory() as folder:
            directory = Path(folder)
            marker = directory / "marker"
            for errno_ in (errno.ETIMEDOUT, errno.EPERM, errno.ENOSPC, None):
                with self.subTest(errno=errno_):
                    failure = Mock(side_effect=OSError(errno_, "failed"))
                    with self.assertRaises(OSError):
                        record_with_local_recovery(directory / "state", directory, marker, record=failure)
                    self.assertEqual(failure.call_count, 1)
                    self.assertFalse(marker.exists())


class SwarmExecution(unittest.TestCase):
    def execute(self, mode):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)
            (path / "control").mkdir()
            (path / "control/AGENTS.md").write_text("Test", encoding="utf-8")
            (path / "workspace").mkdir()
            (path / "route.env").write_text(
                "export LLM_MODEL=fixture\nexport LLM_API_KEY=fixture\n"
                + ("export LLM_ROUTE_PROVIDER=free-route-hunter\n" if mode == "central" else ""),
                encoding="utf-8",
            )
            harness = r"""
sleep() { :; }
uv() {
  [[ "$*" == "tool dir" ]] || return 93
  printf "%s\\n" "$RUNNER_TEMP/tool"
}
timeout() {
  [[ "$1 $2 $3" == '--signal=TERM --kill-after=10s 12m' ]] || return 90
  shift 3
  "$@"
}
python3() {
  case "$*" in
    *--record*)
      if [[ "$HARNESS_MODE" == snapshot ]]; then return 2; else return 0; fi ;;
    *--since-state*)
      if [[ "$HARNESS_MODE" == route || "$HARNESS_MODE" == central ]]; then
        local n
        n=$(wc -l < "$RUNNER_TEMP/trace")
        if (( n % 2 == 1 )); then return 3; fi
      fi
      return 0 ;;
    *free_route_hunter.py*)
      [[ "$HUNTER_ALLOW_PAID" == 0 ]] || return 91
      printf '\n' > "$RUNNER_TEMP/route.env" ;;
    *) return 99 ;;
  esac
}
"""
            # The production workflow now invokes its installed Python adapter
            # by absolute path. Install a fixture at precisely that path rather
            # than pretending that a live provider is available in unit tests.
            cli = path / "tool/openhands/bin/python"
            cli.parent.mkdir(parents=True)
            cli.write_text(
                '#!/bin/bash\n'
                '[[ "$1" == "$GITHUB_WORKSPACE/control/scripts/openhands_cli_compat.py" ]] || exit 94\n'
                'shift\n'
                '[[ "$1 $2 $3" == "--headless --override-with-envs -t" ]] || exit 95\n'
                '[[ -z "${OPENROUTER_API_KEY:-}" && -z "${FREE_ROUTE_HUNTER_ROUTER_KEY:-}" ]] || exit 92\n'
                'printf "CLI\\n" >> "$RUNNER_TEMP/trace"\n'
                'case "$HARNESS_MODE" in timeout) exit 124 ;; unknown) exit 9 ;; esac\n',
                encoding="utf-8",
            )
            cli.chmod(0o700)
            env = {
                "PATH": os.environ["PATH"], "RUNNER_TEMP": folder, "GITHUB_WORKSPACE": folder, "PROFILE": "swarm",
                "HARNESS_MODE": mode, "LLM_MODEL": "fixture", "LLM_API_KEY": "fixture", "TASK_B64": "VGVzdA==",
                "ROUTE_RETRIES": "99", "HUNTER_ALLOW_PAID": "1",
                "OPENROUTER_API_KEY": "fixture-direct-key", "FREE_ROUTE_HUNTER_ROUTER_KEY": "fixture-central-key",
            }
            result = subprocess.run(["bash", "-c", harness + EXECUTE], env=env, cwd=path, text=True, capture_output=True)
            trace = path / "trace"
            return result, trace.read_text().splitlines() if trace.exists() else []

    def test_actual_execution_step_calls_five_sequential_roles(self):
        result, calls = self.execute("success")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(len(calls), 5)
        roles = ["architect", "implementer", "ux", "testing", "reviewer"]
        indices = [result.stdout.index(f"OpenHands-Rolle: {role}") for role in roles]
        self.assertEqual(indices, sorted(indices))

    def test_central_route_failure_never_falls_back_to_direct_providers(self):
        result, calls = self.execute("central")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(len(calls), 1)
        self.assertIn("kein direkter Ersatzanbieter", result.stdout)

    def test_confirmed_route_failover_has_fixed_global_budget(self):
        result, calls = self.execute("route")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(len(calls), 8)
        self.assertIn("Swarm-Aufrufbudget erreicht", result.stdout)

    def test_unknown_timeout_or_unrepaired_local_failure_do_not_start_again(self):
        for mode, expected in (("timeout", 1), ("unknown", 1), ("snapshot", 0)):
            with self.subTest(mode=mode):
                result, calls = self.execute(mode)
                self.assertNotEqual(result.returncode, 0)
                self.assertEqual(len(calls), expected)
