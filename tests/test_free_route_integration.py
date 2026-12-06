"""Free-only routing contracts without using real provider accounts."""

import sys
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import free_route_hunter as hunter  # noqa: E402
import kilo_free  # noqa: E402
import llm_autopilot as autopilot  # noqa: E402


class FreeRouteIntegrationTest(unittest.TestCase):
    def test_kilo_paid_or_stale_forced_model_is_not_probed(self):
        env = {
            "TARGET_REPO": "owner/public",
            "HUNTER_KILO_PUBLIC_TARGETS": "owner/public",
            "MODEL_INPUT": "kilo-free/example/stale:free",
        }
        discover = Mock(return_value=[("example/valid:free", 24000)])
        self.assertEqual(hunter.build_candidates(env, include_paid=True, discover_kilo=discover), [])
        env["MODEL_INPUT"] = "kilo-free/example/valid:free"
        result = hunter.build_candidates(env, discover_kilo=discover)
        self.assertEqual([(x.provider, x.model) for x in result], [(kilo_free.PROVIDER, "example/valid:free")])
        self.assertEqual(hunter.provider_credential(hunter.PROVIDER_BY_NAME[kilo_free.PROVIDER], env), "")

    def test_autopilot_builtin_does_not_use_paid_even_if_a_key_exists(self):
        routes = autopilot.builtin_routes({"OPENAI_API_KEY": "fixture"}, Mock(return_value=[]), 3, 5)
        self.assertNotIn("openai", {route.name for route in routes})

    def test_central_autopilot_is_exclusive_and_does_not_publish_keys(self):
        env = {
            "FREE_ROUTE_HUNTER_API_BASE": "https://router.example.com/v1",
            "FREE_ROUTE_HUNTER_ROUTER_KEY": "test-key-not-a-real-secret",
            "OPENAI_API_KEY": "fixture",
            "AUTOPILOT_PACKS": "/no-configured-packs",
        }
        result = Mock(chat_ok=True, tools_ok=False, status=200, latency_ms=21)
        with patch.object(autopilot, "builtin_routes", side_effect=AssertionError):
            failed = autopilot.run(env, central_probe=Mock(return_value=result))
            invalid = autopilot.run({**env, "FREE_ROUTE_HUNTER_ROUTER_KEY": ""}, central_probe=Mock())
        self.assertEqual(failed["mode"], "central")
        self.assertIsNone(failed["best"])
        self.assertIsNone(invalid["best"])
        self.assertNotIn("test-key-not-a-real-secret", repr(failed))
        self.assertNotIn("router.example.com", repr(failed))


if __name__ == "__main__":
    unittest.main()
