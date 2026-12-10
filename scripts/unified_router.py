"""Client contract for the exclusive, authenticated Free Route Hunter alias.

Configuration is managed by the operator. This client never accepts provider
credentials or arbitrary model IDs and never prints any router response body.
"""
from __future__ import annotations

import json
import hashlib
import math
import re
import time
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass, field

BASE_ENV = "FREE_ROUTE_HUNTER_API_BASE"
KEY_ENV = "FREE_ROUTE_HUNTER_ROUTER_KEY"
PROVIDER = "free-route-hunter"
MODEL = "free"
LITELLM_MODEL = "openai/free"
MAX_RESPONSE = 128 * 1024
MAX_TIMEOUT = 120.0
_HOST_LABEL = re.compile(r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
_BEARER = re.compile(r"[A-Za-z0-9._~+/-]+=*")
_TOOL = {
    "type": "function",
    "function": {
        "name": "route_probe",
        "description": "Bestätigt die Unterstützung von Function-Tool-Calls.",
        "parameters": {
            "type": "object",
            "properties": {"city": {"type": "string"}},
            "required": ["city"],
            "additionalProperties": False,
        },
    },
}


@dataclass(frozen=True)
class CentralRoute:
    base_url: str
    api_key: str = field(repr=False)

    def exports(self) -> dict[str, str]:
        return {
            "LLM_MODEL": LITELLM_MODEL,
            "LLM_BASE_URL": self.base_url,
            "LLM_API_KEY": self.api_key,
            "LLM_ROUTE_NAME": f"{PROVIDER}:{MODEL}",
            "LLM_ROUTE_PROVIDER": PROVIDER,
        }


@dataclass(frozen=True)
class ProbeResult:
    ok: bool
    chat_ok: bool
    tools_ok: bool
    status: int | str
    latency_ms: int


def selected(env: dict[str, str]) -> bool:
    """Both empty is unconfigured; any partial/invalid declaration is exclusive."""
    return bool(env.get(BASE_ENV) or env.get(KEY_ENV))


def load_config(env: dict[str, str]) -> CentralRoute:
    base = env.get(BASE_ENV, "")
    key = env.get(KEY_ENV, "")
    if not base or not key:
        raise ValueError(f"{BASE_ENV} und {KEY_ENV} müssen gemeinsam gesetzt sein.")
    if not 1 <= len(base) <= 265 or any(not 33 <= ord(char) <= 126 for char in base):
        raise ValueError(f"{BASE_ENV} muss eine unverfälschte HTTPS-Adresse mit Pfad /v1 sein.")
    try:
        split = urllib.parse.urlsplit(base)
        host = split.hostname or ""
        labels = host.split(".")
        valid = (
            split.scheme == "https"
            and split.netloc.lower() in {host, f"{host}:443"}
            and split.path == "/v1"
            and not split.query
            and not split.fragment
            and "?" not in base
            and "#" not in base
            and len(host) <= 253
            and len(labels) >= 2
            and all(_HOST_LABEL.fullmatch(label) for label in labels)
            and not labels[-1].isdigit()
            and labels[-1] not in {"localhost", "local", "internal"}
        )
    except ValueError:
        valid = False
    if not valid:
        raise ValueError(f"{BASE_ENV} muss eine HTTPS-DNS-Adresse mit genau /v1 und ohne Zusätze sein.")
    if not 1 <= len(key) <= 4096 or _BEARER.fullmatch(key) is None:
        raise ValueError(f"{KEY_ENV} muss ein gültiger Bearer-Token ohne Leerzeichen sein.")
    return CentralRoute(f"https://{host}/v1", key)


def validate_model(requested: str) -> None:
    if requested.strip() not in {"", MODEL, LITELLM_MODEL}:
        raise ValueError("Im zentralen Modus ist ausschließlich das Modell free erlaubt.")


class _RejectRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        """Do not forward the router authorization header to any redirect."""
        return None


def _completion(route: CentralRoute, opener: urllib.request.OpenerDirector, body: dict, timeout: float) -> tuple[int | str, object]:
    request = urllib.request.Request(
        f"{route.base_url}/chat/completions",
        headers={
            "Accept": "application/json",
            "Content-Type": "application/json",
            "User-Agent": "openhands-devbox-central-router/1.0",
            "Authorization": f"Bearer {route.api_key}",
            "X-Route-Hunter-Free-Only": "1",
        },
        data=json.dumps({**body, "model": MODEL, "stream": False}).encode("utf-8"),
        method="POST",
    )
    try:
        # Validated operator-configured HTTPS origin, exact fixed path, no redirects.
        with opener.open(request, timeout=timeout) as response:
            if not 200 <= response.status < 300:
                return response.status, None
            raw = response.read(MAX_RESPONSE + 1)
            if len(raw) > MAX_RESPONSE:
                return "response_too_large", None
            return response.status, json.loads(raw.decode("utf-8"))
    except urllib.error.HTTPError as error:
        status = error.code
        error.close()
        return status, None
    except (OSError, ValueError, RecursionError):
        return "error", None


def _message(payload: object) -> dict | None:
    if not isinstance(payload, dict) or payload.get("error"):
        return None
    choices = payload.get("choices")
    if not isinstance(choices, list) or len(choices) != 1 or not isinstance(choices[0], dict):
        return None
    choice = choices[0]
    message = choice.get("message")
    reason = choice.get("finish_reason")
    if not isinstance(reason, str) or reason in ("content_filter", "error"):
        return None
    if not isinstance(message, dict) or message.get("role") != "assistant":
        return None
    return message


def _valid_chat(payload: object) -> bool:
    message = _message(payload)
    if message is None or message.get("tool_calls"):
        return False
    content = message.get("content")
    return isinstance(content, str) and bool(content.strip())


def _valid_tool(payload: object) -> bool:
    message = _message(payload)
    if message is None:
        return False
    calls = message.get("tool_calls")
    if not isinstance(calls, list) or not calls:
        return False
    ids: set[str] = set()
    for call in calls:
        if not isinstance(call, dict) or call.get("type") != "function":
            return False
        call_id = call.get("id")
        function = call.get("function")
        if not isinstance(call_id, str) or not call_id.strip() or call_id in ids or not isinstance(function, dict):
            return False
        ids.add(call_id)
        if function.get("name") != "route_probe" or not isinstance(function.get("arguments"), str):
            return False
        try:
            arguments = json.loads(function["arguments"])
        except (ValueError, RecursionError):
            return False
        if not isinstance(arguments, dict) or set(arguments) != {"city"} or not isinstance(arguments["city"], str):
            return False
        if not arguments["city"].strip():
            return False
    return True


def probe(route: CentralRoute, timeout: float, *, require_tools: bool = True) -> ProbeResult:
    """Observe the central alias, not the current health of each upstream provider."""
    if not math.isfinite(timeout) or timeout <= 0:
        return ProbeResult(False, False, False, "invalid_timeout", 0)
    started = time.monotonic()
    limit = min(timeout, MAX_TIMEOUT)

    def result(ok: bool, chat: bool, tools: bool, status: int | str) -> ProbeResult:
        return ProbeResult(ok, chat, tools, status, max(0, round((time.monotonic() - started) * 1000)))

    opener = urllib.request.build_opener(_RejectRedirect())
    status, payload = _completion(route, opener, {
        "messages": [{"role": "user", "content": "Antworte kurz mit OK."}],
        "max_tokens": 12,
    }, limit)
    if not _valid_chat(payload):
        status = "invalid_chat_response" if isinstance(status, int) and 200 <= status < 300 else status
        return result(False, False, False, status)
    if not require_tools:
        return result(True, True, False, status)

    remaining = limit - (time.monotonic() - started)
    if remaining <= 0:
        return result(False, True, False, "timeout")
    status, payload = _completion(route, opener, {
        "messages": [{"role": "user", "content": "Rufe route_probe für Berlin auf."}],
        "tools": [_TOOL],
        "tool_choice": {"type": "function", "function": {"name": "route_probe"}},
        "max_tokens": 64,
    }, remaining)
    if not _valid_tool(payload):
        status = "invalid_tool_response" if isinstance(status, int) and 200 <= status < 300 else status
        return result(False, True, False, status)
    return result(True, True, True, status)


def capability_summary(route: CentralRoute, timeout: float) -> dict:
    """Read current central metadata, never treat it as a tool execution proof."""
    unavailable = {"status": "unavailable", "revision": None, "route_count": 0, "live_verified": False}
    if not math.isfinite(timeout) or timeout <= 0:
        return unavailable
    request = urllib.request.Request(
        f"{route.base_url}/capabilities",
        headers={"Accept": "application/json", "Authorization": f"Bearer {route.api_key}",
                 "X-Route-Hunter-Free-Only": "1"}, method="GET")
    try:
        with urllib.request.build_opener(_RejectRedirect()).open(request, timeout=min(timeout, 5.0)) as response:
            if response.status != 200:
                return unavailable
            raw = response.read(1024 * 1024 + 1)
        if len(raw) > 1024 * 1024:
            return unavailable
        data = json.loads(raw)
        if (not isinstance(data, dict) or type(data.get("schema_version")) is not int
                or data["schema_version"] != 1 or data.get("policy") != "STRICT_FREE_ONLY"
                or data.get("live_verified") is not False
                or data.get("model_discovery_endpoint") != "/v1/models"
                or data.get("inference_endpoint") != "/v1/chat/completions"):
            return unavailable
        revision = data.pop("revision", None)
        if not isinstance(revision, str) or not re.fullmatch(r"[a-f0-9]{64}", revision):
            return unavailable
        canonical = json.dumps(data, sort_keys=True, separators=(",", ":"), ensure_ascii=True)
        if hashlib.sha256(canonical.encode()).hexdigest() != revision:
            return unavailable
        rows = data.get("routes")
        if not isinstance(rows, list) or len(rows) > 2000:
            return unavailable
        ids = set()
        for row in rows:
            if (not isinstance(row, dict) or not isinstance(row.get("id"), str)
                    or not re.fullmatch(r"[A-Za-z0-9._-]{1,128}", row["id"])
                    or row["id"] in ids or row.get("kind") not in ("llm", "api", "mcp", "plugin", "plugins")
                    or row.get("free_only") is not True or type(row.get("cost")) not in (int, float)
                    or row["cost"] != 0 or row.get("execution") != "cli_only"):
                return unavailable
            ids.add(row["id"])
        return {"status": "ready", "revision": revision, "route_count": len(ids), "live_verified": False}
    except (OSError, ValueError, RecursionError, TypeError):
        return unavailable
