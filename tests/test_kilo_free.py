"""Public-only eligibility and exact zero-price model discovery without network."""

import sys
import unittest
from pathlib import Path
from unittest.mock import Mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import kilo_free  # noqa: E402


def model(name="liquid/example:free", **extra):
    return {
        "id": name, "context_length": 24000, "pricing": {"prompt": "0", "completion": 0},
        "supported_parameters": ["tools"], **extra,
    }


class KiloFreeTest(unittest.TestCase):
    def test_requires_fresh_exact_public_repo_before_discovery(self):
        env = {"TARGET_REPO": "owner/repo", "HUNTER_KILO_PUBLIC_TARGETS": "owner/repo"}
        for meta in (None, {}, {"private": True}, {"private": False, "visibility": "internal", "full_name": "owner/repo"},
                     {"private": False, "visibility": "public", "full_name": "owner/other"}):
            fetch = Mock(return_value=meta)
            self.assertEqual(kilo_free.discover(env, 3, fetch=fetch), [])
            fetch.assert_called_once_with(kilo_free.GITHUB + "owner/repo", 3)
        fetch = Mock(side_effect=[
            {"private": False, "visibility": "public", "full_name": "OWNER/REPO"}, {"data": [model()]},
        ])
        self.assertEqual(kilo_free.discover(env, 3, fetch=fetch), [("liquid/example:free", 24000)])
        self.assertEqual(fetch.call_args_list[-1].args[0], kilo_free.CATALOG_URL)

    def test_no_opt_in_never_calls_external_hosts(self):
        fetch = Mock(side_effect=AssertionError)
        for env in ({}, {"TARGET_REPO": "other/repo", "HUNTER_KILO_PUBLIC_TARGETS": "owner/repo"},
                    {"TARGET_REPO": "owner/repo?x", "HUNTER_KILO_PUBLIC_TARGETS": "owner/repo?x"}):
            self.assertEqual(kilo_free.discover(env, 3, fetch=fetch), [])
        fetch.assert_not_called()

    def test_catalog_accepts_only_explicitly_free_tool_candidates(self):
        good = model()
        rows = [good, model("bad/fake"), model("nvidia/trial:free"), model("scaledown/toolcall:free"),
                model("kilo-auto/free"), model("bad/evil:free?"), model(pricing={"prompt": "0"}),
                model(pricing={"prompt": "0", "completion": 0.00001}),
                model(pricing={"prompt": False, "completion": 0}),
                model(pricing={"prompt": "0", "completion": "0", "request": "0.001"}),
                model(context_length=True), model(context_length=4096), model(supported_parameters=[])]
        self.assertEqual(kilo_free.parse_catalog({"data": rows}), [("liquid/example:free", 24000)])

    def test_stable_cap_and_duplicate_handling(self):
        candidates = [model(f"sample/item{i}:free", context_length=25000 + i) for i in range(10)]
        item = model("sample/item9:free", context_length=18000)
        expected = [(f"sample/item{i}:free", 25000 + i) for i in (9, 8, 7, 6)]
        self.assertEqual(kilo_free.parse_catalog({"data": [*candidates, item]}), expected)
        self.assertEqual(kilo_free.parse_catalog({"data": list(reversed(candidates))}), expected)
