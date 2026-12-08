"""Run the installed OpenHands CLI with a narrow transport compatibility guard.

SDK 1.21.0 attaches prompt_cache_key regardless of the actual endpoint.
Groq rejected it in live run 47913933811. Keep native tool calls and all
other options intact. This is not a model response or execution substitute.
"""
import os
from functools import wraps
from importlib import import_module, metadata
from urllib.parse import urlsplit


def configure_native_gemini(env):
    """Keep the selected free model/account, but use Gemini's native transport.

    The native LiteLLM adapter handles thought signatures and tool-result
    history. Only the exact direct AI Studio route from the Hunter is adapted;
    central routers, local models and custom proxies are left unchanged.
    """
    base = env.get("LLM_BASE_URL", "").rstrip("/")
    model = env.get("LLM_MODEL", "")
    if (env.get("LLM_ROUTE_PROVIDER") == "gemini"
            and base == "https://generativelanguage.googleapis.com/v1beta/openai"
            and model.startswith("openai/gemini-")):
        env["LLM_MODEL"] = "gemini/" + model.removeprefix("openai/")
        env["LLM_BASE_URL"] = "https://generativelanguage.googleapis.com/v1beta"
        return True
    return False


def compatible_options(selector):
    """Remove OpenAI-only cache options for custom OpenAI-compatible endpoints."""
    @wraps(selector)
    def select(llm, *args, **kwargs):
        options = selector(llm, *args, **kwargs)
        model = getattr(llm, "model", "")
        host = urlsplit(getattr(llm, "base_url", None) or "").hostname
        if ((model.startswith("openai/") and host and host != "api.openai.com")
                or (model.startswith("gemini/") and host == "generativelanguage.googleapis.com")):
            options = dict(options)
            options.pop("prompt_cache_key", None)
            options.pop("prompt_cache_retention", None)
        return options
    return select


def main():
    if configure_native_gemini(os.environ):
        print("OpenHands compatibility: native Gemini transport selected.", flush=True)
    sdk = import_module("openhands.sdk.llm.llm")
    for name in ("select_chat_options", "select_responses_options"):
        original = getattr(sdk, name)
        if not callable(original):
            raise RuntimeError("Unsupported OpenHands SDK option selector: " + name)
        setattr(sdk, name, compatible_options(original))
    entries = metadata.entry_points(group="console_scripts", name="openhands")
    if len(entries) != 1:
        raise RuntimeError("Expected exactly one installed OpenHands CLI entry point")
    return next(iter(entries)).load()()


if __name__ == "__main__":
    raise SystemExit(main())
