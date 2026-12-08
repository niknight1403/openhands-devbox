"""Unit tests of request-option filtering, not a live provider acceptance test."""
import sys
import unittest
from pathlib import Path
from unittest.mock import patch
from types import SimpleNamespace

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from openhands_cli_compat import compatible_options, configure_native_gemini


class ProviderOptionsTest(unittest.TestCase):
    def setUp(self):
        self.payload = {
            "prompt_cache_key": "conversation",
            "prompt_cache_retention": "24h",
            "tools": [{"type": "function"}],
            "tool_choice": "auto",
            "max_completion_tokens": 64,
        }
        self.select = compatible_options(lambda llm, *a, **k: self.payload)

    def test_custom_compatibility_endpoints(self):
        for url in (
            "https://api.groq.com/openai/v1",
            "https://generativelanguage.googleapis.com/v1beta/openai",
            "https://api.cerebras.ai/v1",
            "http://localhost:11434/v1",
        ):
            with self.subTest(url=url):
                result = self.select(SimpleNamespace(model="openai/model", base_url=url))
                self.assertEqual(result, {
                    "tools": [{"type": "function"}],
                    "tool_choice": "auto",
                    "max_completion_tokens": 64,
                })
                self.assertIn("prompt_cache_key", self.payload)

    def test_native_endpoints_unchanged(self):
        for model, url in (
            ("openai/gpt-4o", "https://api.openai.com/v1"),
            ("openai/gpt-4o", None),
            ("openrouter/model:free", "https://openrouter.ai/api/v1"),
        ):
            with self.subTest(model=model):
                self.assertEqual(self.select(SimpleNamespace(model=model, base_url=url)),
                                 self.payload)

    def test_positional_and_keyword_arguments_forwarded(self):
        def selector(llm, user_kwargs, *, include, store):
            self.assertEqual(user_kwargs, {"x": 1})
            self.assertEqual(include, ["test"])
            self.assertFalse(store)
            return self.payload
        result = compatible_options(selector)(
            SimpleNamespace(model="openai/model", base_url="https://api.groq.com/openai/v1"),
            {"x": 1}, include=["test"], store=False,
        )
        self.assertNotIn("prompt_cache_key", result)


class NativeGeminiTest(unittest.TestCase):
    def test_exact_ai_studio_route_preserves_model_and_key(self):
        env = {
            "LLM_ROUTE_PROVIDER": "gemini",
            "LLM_MODEL": "openai/gemini-3.1-flash-lite",
            "LLM_BASE_URL": "https://generativelanguage.googleapis.com/v1beta/openai",
            "LLM_API_KEY": "fixture",
        }
        self.assertTrue(configure_native_gemini(env))
        self.assertEqual(env["LLM_MODEL"], "gemini/gemini-3.1-flash-lite")
        self.assertEqual(env["LLM_BASE_URL"], "https://generativelanguage.googleapis.com/v1beta")
        self.assertEqual(env["LLM_API_KEY"], "fixture")
        self.assertFalse(configure_native_gemini(env))

    def test_other_provider_and_custom_endpoint_are_unchanged(self):
        for provider, url in (
            ("free-route-hunter", "https://generativelanguage.googleapis.com/v1beta/openai"),
            ("gemini", "https://proxy.example/v1"),
            ("groq", "https://api.groq.com/openai/v1"),
        ):
            env = {"LLM_ROUTE_PROVIDER": provider, "LLM_BASE_URL": url,
                   "LLM_MODEL": "openai/gemini-3.1-flash-lite"}
            before = env.copy()
            self.assertFalse(configure_native_gemini(env))
            self.assertEqual(env, before)

    def test_native_gemini_removes_openai_cache_options_not_tools(self):
        select = compatible_options(lambda llm: {
            "prompt_cache_key": "test", "prompt_cache_retention": "24h",
            "tools": [{"type": "function"}],
        })
        result = select(SimpleNamespace(model="gemini/gemini-3.1-flash-lite",
                        base_url="https://generativelanguage.googleapis.com/v1beta"))
        self.assertEqual(result, {"tools": [{"type": "function"}]})


class OutputBudgetTest(unittest.TestCase):
    def test_explicit_free_route_budget_caps_request_not_tools(self):
        for key in ("max_completion_tokens", "max_output_tokens", "max_tokens"):
            with self.subTest(key=key):
                payload = {key: 65536, "tools": [{"type": "function"}]}
                select = compatible_options(lambda llm: payload)
                with patch.dict("os.environ", {"DEVBOX_MAX_OUTPUT_TOKENS": "1024", "LLM_ROUTE_PROVIDER": "groq"}):
                    result = select(SimpleNamespace(model="openai/model", base_url="https://api.groq.com/openai/v1"))
                self.assertEqual(result[key], 1024)
                self.assertEqual(result["tools"], payload["tools"])
                self.assertEqual(payload[key], 65536)

    def test_cap_never_raises_lower_limit_or_changes_unselected_route(self):
        select = compatible_options(lambda llm: {"max_completion_tokens": 512})
        llm = SimpleNamespace(model="openai/model", base_url="https://api.groq.com/openai/v1")
        with patch.dict("os.environ", {"DEVBOX_MAX_OUTPUT_TOKENS": "1024", "LLM_ROUTE_PROVIDER": "groq"}):
            self.assertEqual(select(llm)["max_completion_tokens"], 512)
        with patch.dict("os.environ", {"DEVBOX_MAX_OUTPUT_TOKENS": "128", "LLM_ROUTE_PROVIDER": "local"}):
            self.assertEqual(select(llm)["max_completion_tokens"], 512)


if __name__ == "__main__":
    unittest.main()
