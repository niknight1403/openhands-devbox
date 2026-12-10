"""Offline central-router protocol and no-fallback tests."""
from __future__ import annotations

import io
import hashlib
import json
import sys
import tempfile
import unittest
import urllib.error
from contextlib import redirect_stdout
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
import free_route_hunter as hunter  # noqa: E402
import unified_router as central  # noqa: E402

KEY = "router-test-key"
BASE = "https://router.example.test/v1"
ENV = {central.BASE_ENV: BASE, central.KEY_ENV: KEY}


def reply(message, finish="stop"):
    return {"choices": [{"message": {"role": "assistant", **message}, "finish_reason": finish}]}


def tool(name="route_probe", arguments='{"city":"Berlin"}'):
    return reply({"tool_calls": [{"id": "call_1", "type": "function",
                                  "function": {"name": name, "arguments": arguments}}]}, "tool_calls")


class FakeResponse(io.BytesIO):
    status = 200

    def __init__(self, value):
        super().__init__(json.dumps(value).encode())


class CentralContractTests(unittest.TestCase):
    def test_exact_central_origin_required_and_no_secret_in_error(self):
        for bad in (
            "http://router.example.test/v1", "http://localhost:8787/v1", "https://127.0.0.1/v1",
            "https://localhost/v1", "https://router.internal/v1", "https://[::1]/v1",
            "https://user:pass@router.example.test/v1", "https://router.example.test/v1/",
            "https://router.example.test/v1?user=pass", "https://router.example.test/v1#",
            "https://router.example.test/v1?", "https://router.example.test/proxy/v1",
            "https://router.example.test:8080/v1", "https://router.example.test\\@else.test/v1",
            "https://router.example.test/v%31", "https://router.example.test\n/v1",
            "https://router.example.test./v1", " https://router.example.test/v1",
        ):
            with self.subTest(bad=bad):
                with self.assertRaises(ValueError) as raised:
                    central.load_config({central.BASE_ENV: bad, central.KEY_ENV: KEY})
                self.assertNotIn(KEY, str(raised.exception))
                self.assertNotIn(bad, str(raised.exception))
        self.assertEqual(central.load_config({**ENV, central.BASE_ENV: "https://Router.example.test:443/v1"}).base_url, BASE)
        with self.assertRaises(ValueError):
            central.load_config({**ENV, central.KEY_ENV: "secret\r\nX-Foo: injected"})
        self.assertNotIn(KEY, repr(central.load_config(ENV)))

    def test_redirect_handler_admits_no_destination(self):
        handler = central._RejectRedirect()
        for code in (301, 302, 303, 307, 308):
            self.assertIsNone(handler.redirect_request(None, None, code, "", {}, "https://else.test/v1"))

    def test_real_chat_and_exact_tool_contract_required_with_free_alias_headers(self):
        route = central.load_config(ENV)
        opener = mock.Mock()
        opener.open.side_effect = [FakeResponse(reply({"content": "OK"})), FakeResponse(tool())]
        with mock.patch.object(central.urllib.request, "build_opener", return_value=opener) as factory:
            check = central.probe(route, 10.0)
        self.assertTrue(check.ok and check.chat_ok and check.tools_ok)
        self.assertEqual(check.status, 200)
        self.assertIsInstance(factory.call_args.args[0], central._RejectRedirect)
        self.assertEqual(opener.open.call_count, 2)
        for index, call in enumerate(opener.open.call_args_list):
            request = call.args[0]
            self.assertEqual(request.get_method(), "POST")
            self.assertEqual(request.full_url, f"{BASE}/chat/completions")
            headers = {k.lower(): v for k, v in request.header_items()}
            self.assertEqual(headers["authorization"], f"Bearer {KEY}")
            self.assertEqual(headers["x-route-hunter-free-only"], "1")
            body = json.loads(request.data)
            self.assertEqual(body["model"], "free")
            self.assertIs(body["stream"], False)
            self.assertEqual("tools" in body, index == 1)

    def test_non_success_or_invalid_chat_stops_before_tool_probe(self):
        for bad, status in (
            (urllib.error.HTTPError(BASE, 307, "do not log", {}, io.BytesIO()), 307),
            (urllib.error.HTTPError(BASE, 401, KEY, {}, io.BytesIO()), 401),
            (FakeResponse({"error": "details should not pass", "choices": []}), "invalid_chat_response"),
            (FakeResponse(None), "invalid_chat_response"),
            (FakeResponse(reply({"content": "OK"}, finish=["malformed"])), "invalid_chat_response"),
        ):
            opener = mock.Mock()
            opener.open.side_effect = [bad]
            with mock.patch.object(central.urllib.request, "build_opener", return_value=opener):
                check = central.probe(central.load_config(ENV), 10.0)
            self.assertFalse(check.ok or check.chat_ok or check.tools_ok)
            self.assertEqual(check.status, status)
            self.assertEqual(opener.open.call_count, 1)

    def test_chat_only_is_distinct_from_tool_confirmation(self):
        opener = mock.Mock()
        opener.open.side_effect = [FakeResponse(reply({"content": "OK"}))]
        with mock.patch.object(central.urllib.request, "build_opener", return_value=opener):
            check = central.probe(central.load_config(ENV), 10.0, require_tools=False)
        self.assertTrue(check.ok and check.chat_ok)
        self.assertFalse(check.tools_ok)
        self.assertEqual(opener.open.call_count, 1)
        for bad in (tool("unrequested"), tool(arguments="[]"),
                    reply({"content": "pretending"}, "tool_calls"), tool(arguments='{"city":""}')):
            opener.open.side_effect = [FakeResponse(reply({"content": "OK"})), FakeResponse(bad)]
            with mock.patch.object(central.urllib.request, "build_opener", return_value=opener):
                check = central.probe(central.load_config(ENV), 10.0)
            self.assertTrue(check.chat_ok)
            self.assertFalse(check.ok or check.tools_ok)
            self.assertEqual(check.status, "invalid_tool_response")


class HunterCentralTests(unittest.TestCase):
    def run_hunter(self, directory, env, probe_result, *args):
        path = Path(directory)
        output = io.StringIO()
        with (
            redirect_stdout(output),
            mock.patch.object(central, "probe", return_value=probe_result) as probe,
            mock.patch.object(central, "capability_summary", return_value={"status": "ready", "revision": "a" * 64, "route_count": 1, "live_verified": False}),
        ):
            code = hunter.main(
                [*args, "--env-file", str(path / "env"), "--report", str(path / "report")],
                env=dict(env),
                discover=mock.Mock(side_effect=AssertionError("No direct discovery allowed")),
                ping=mock.Mock(side_effect=AssertionError("No direct probe allowed")),
            )
        return code, output.getvalue(), probe

    def test_no_paid_legacy_fallback_even_with_conflicting_flags_and_provider_keys(self):
        with tempfile.TemporaryDirectory() as folder:
            code, output, probe = self.run_hunter(
                folder, {**ENV, "OPENAI_API_KEY": "separate-provider", "HUNTER_ALLOW_PAID": "1"},
                central.ProbeResult(True, True, True, 200, 15), "--model", "openai/free", "--include-paid", "--json",
            )
            self.assertEqual(code, 0)
            self.assertEqual(probe.call_args.kwargs, {"require_tools": True})
            path = Path(folder)
            exports = dict(row.split("=", 1) for row in (path / "env").read_text().splitlines())
            self.assertEqual(exports["LLM_MODEL"], "openai/free")
            self.assertEqual(exports["LLM_BASE_URL"], BASE)
            self.assertEqual(exports["LLM_API_KEY"], KEY)
            self.assertEqual(exports["LLM_ROUTE_PROVIDER"], central.PROVIDER)
            report = (path / "report").read_text()
            self.assertEqual(json.loads(report)["mode"], "central")
            self.assertEqual(json.loads(report)["capabilities"]["route_count"], 1)
            for text in (output, report):
                self.assertNotIn(KEY, text)
                self.assertNotIn(BASE, text)
                self.assertNotIn("separate-provider", text)

    def test_partial_config_wrong_model_and_outage_export_no_route(self):
        for overrides, code_wanted, probe_calls in (
            ({central.KEY_ENV: ""}, 7, 0),
            ({central.BASE_ENV: ""}, 7, 0),
            ({"MODEL_INPUT": "auto"}, 7, 0),
            ({"MODEL_INPUT": "groq/user-model"}, 7, 0),
            ({"HUNTER_EXCLUDE": f"{central.PROVIDER}:free"}, 7, 0),
            ({}, 4, 1),
        ):
            with self.subTest(overrides=overrides), tempfile.TemporaryDirectory() as folder:
                code, output, probe = self.run_hunter(
                    folder, {**ENV, **overrides, "GROQ_API_KEY": "no-fallback"},
                    central.ProbeResult(False, True, False, 503, 15),
                )
                self.assertEqual(code, code_wanted)
                self.assertEqual(probe.call_count, probe_calls)
                self.assertFalse((Path(folder) / "env").exists())
                self.assertNotIn(KEY, output)

    def test_list_has_no_live_probe_and_offline_overrides_even_partial_config(self):
        with tempfile.TemporaryDirectory() as folder:
            code, output, probe = self.run_hunter(folder, ENV, None, "--list")
            self.assertEqual(code, 0)
            self.assertIn("nicht geprüft", output)
            self.assertEqual(probe.call_count, 0)
        with mock.patch.object(hunter, "run_local", return_value=19) as local, mock.patch.object(central, "load_config") as config:
            self.assertEqual(hunter.main([], env={central.BASE_ENV: BASE, "LLM_OFFLINE": "1"}), 19)
            config.assert_not_called()
            local.assert_called_once()


class CapabilityTests(unittest.TestCase):
    def manifest(self, cost=0):
        m = {"schema_version": 1, "catalog_version": "2.1.1", "policy": "STRICT_FREE_ONLY",
             "live_verified": False, "model_discovery_endpoint": "/v1/models",
             "inference_endpoint": "/v1/chat/completions",
             "routes": [{"id": "test", "kind": "api", "free_only": True, "cost": cost, "execution": "cli_only"}]}
        m["revision"] = hashlib.sha256(json.dumps(m, sort_keys=True, separators=(",", ":"), ensure_ascii=True).encode()).hexdigest()
        return m

    def test_authenticated_metadata_refresh_and_reject_nonfree(self):
        for cost, expected in ((0, "ready"), (1, "unavailable")):
            opener = mock.Mock()
            opener.open.return_value = FakeResponse(self.manifest(cost))
            with mock.patch.object(central.urllib.request, "build_opener", return_value=opener):
                value = central.capability_summary(central.load_config(ENV), 10.0)
            self.assertEqual(value["status"], expected)
            self.assertIs(value["live_verified"], False)
            req = opener.open.call_args.args[0]
            self.assertEqual(req.full_url, BASE + "/capabilities")
            self.assertEqual(req.get_method(), "GET")
            self.assertEqual({k.lower(): v for k, v in req.header_items()}["x-route-hunter-free-only"], "1")
            self.assertNotIn(KEY, json.dumps(value))
