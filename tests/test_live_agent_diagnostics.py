"""Verify live-diagnostics classification; fixture events are not live proof."""
import contextlib
import io
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from live_agent_diagnostics import summarize


class LiveDiagnosticsTest(unittest.TestCase):
    def run_case(self, errors, old_errors=(), log_text=""):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            base = root / "conversations"
            state = root / "state.json"
            state.write_text(json.dumps(["old"]))
            log = root / "agent.log"
            log.write_text(log_text)
            for name, items in (("old", old_errors), ("new", errors)):
                events = base / name / "events"
                events.mkdir(parents=True)
                for i, detail in enumerate(items):
                    (events / f"{i}.json").write_text(json.dumps({
                        "kind": "ConversationErrorEvent", "detail": detail,
                    }))
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                code = summarize(state, log, base)
            return code, out.getvalue()

    def test_retryable_rate_limit_does_not_print_provider_text(self):
        code, output = self.run_case(["RateLimitError private-marker"])
        self.assertEqual(code, 3)
        self.assertIn("rate_limit", output)
        self.assertNotIn("private-marker", output)

    def test_payment_required_is_retryable_without_secret_output(self):
        code, output = self.run_case(["Error code: 402 private-credit-marker"])
        self.assertEqual(code, 3)
        self.assertIn("payment_required", output)
        self.assertNotIn("private-credit-marker", output)

    def test_missing_tool_call_is_retryable(self):
        code, output = self.run_case(["tool calling unsupported private-marker"])
        self.assertEqual(code, 3)
        self.assertIn("tool_calling", output)
        self.assertNotIn("private-marker", output)

    def test_unknown_or_mixed_errors_fail_without_retry(self):
        for errors in (["unexpected crash"], ["RateLimitError", "unexpected crash"],
                       ["RateLimitError", "BadRequestError"]):
            with self.subTest(errors=errors):
                self.assertEqual(self.run_case(errors)[0], 1)

    def test_old_events_and_log_text_do_not_trigger_retry(self):
        code, output = self.run_case([], ["RateLimitError"], "RateLimitError private-marker")
        self.assertEqual(code, 0)
        self.assertNotIn("private-marker", output)


if __name__ == "__main__":
    unittest.main()
