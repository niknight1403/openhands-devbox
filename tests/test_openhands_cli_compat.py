"""Unit tests of request-option filtering, not a live provider acceptance test."""
import sys
import unittest
from pathlib import Path
from types import SimpleNamespace

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))
from openhands_cli_compat import compatible_options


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


if __name__ == "__main__":
    unittest.main()
