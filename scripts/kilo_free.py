"""Anonymous free-only Kilo discovery for explicitly allowed public projects."""

from __future__ import annotations

import json
import re
import urllib.error
import urllib.request
from decimal import Decimal, InvalidOperation

PROVIDER = "kilo-free"
API_BASE = "https://ai-gateway.kilo.ai/api/v1"
CATALOG_URL = API_BASE + "/models"
GITHUB = "https://api.github.com/repos/"
MAX_MODELS = 4
MAX_BYTES = 2 * 1024 * 1024
_REPO = re.compile(r"[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_][A-Za-z0-9_.-]{0,99}\Z")
_MODEL = re.compile(r"[a-z0-9][a-z0-9_.-]{0,48}/[a-z0-9][a-z0-9_.-]{0,120}:free\Z")
_EXCLUDED = {"nvidia", "scaledown", "kilo-auto"}


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def open_fixed(request: urllib.request.Request, timeout: float):
    if request.full_url != API_BASE + "/chat/completions" or request.get_method() != "POST":
        raise ValueError("Unexpected Kilo request")
    return urllib.request.build_opener(_NoRedirect()).open(request, timeout=timeout)  # nosec B310


def get_json(url: str, timeout: float) -> object:
    request = urllib.request.Request(
        url, headers={"Accept": "application/json", "User-Agent": "openhands-devbox-free-discovery/1"}
    )
    opener = urllib.request.build_opener(_NoRedirect())
    try:
        # The URL is formed solely from constants and a validated GitHub repo slug.
        with opener.open(request, timeout=min(20.0, max(1.0, timeout))) as response:  # nosec B310
            raw = response.read(MAX_BYTES + 1)
            if len(raw) > MAX_BYTES:
                return None
            return json.loads(raw)
    except (OSError, ValueError, UnicodeError):
        return None


def opted_in(env: dict[str, str]) -> bool:
    target = env.get("TARGET_REPO", "").strip()
    if not _REPO.fullmatch(target):
        return False
    approved = {name.strip().lower() for name in env.get("HUNTER_KILO_PUBLIC_TARGETS", "").split(",")}
    return target.lower() in approved


def _zero(value: object) -> bool:
    if isinstance(value, bool) or not isinstance(value, (str, int, float)):
        return False
    try:
        return Decimal(str(value)).is_zero()
    except (InvalidOperation, ValueError):
        return False


def parse_catalog(payload: object, min_context: int = 16_000) -> list[tuple[str, int]]:
    if not isinstance(payload, dict) or not isinstance(payload.get("data"), list):
        return []
    found: dict[str, int] = {}
    for entry in payload["data"]:
        if not isinstance(entry, dict):
            continue
        model, pricing = entry.get("id"), entry.get("pricing")
        if not isinstance(model, str) or not _MODEL.fullmatch(model) or model.split("/")[0] in _EXCLUDED:
            continue
        if not isinstance(pricing, dict) or not all(_zero(pricing.get(k)) for k in ("prompt", "completion")):
            continue
        # Treat other advertised numeric prices as a possible charge, not a free model.
        if any(not _zero(value) for key, value in pricing.items() if key not in {"prompt", "completion"}):
            continue
        features = entry.get("supported_parameters")
        context = entry.get("context_length")
        if not isinstance(features, list) or "tools" not in features:
            continue
        if not isinstance(context, int) or isinstance(context, bool) or context < min_context:
            continue
        found[model] = max(context, found.get(model, 0))
    return sorted(found.items(), key=lambda item: (-item[1], item[0]))[:MAX_MODELS]


def discover(env: dict[str, str], timeout: float, fetch=get_json) -> list[tuple[str, int]]:
    """Never contact Kilo unless GitHub confirms the explicitly enabled target is public."""
    if not opted_in(env):
        return []
    target = env["TARGET_REPO"].strip()
    metadata = fetch(GITHUB + target, timeout)
    if (
        not isinstance(metadata, dict)
        or metadata.get("private") is not False
        or metadata.get("visibility") != "public"
        or not isinstance(metadata.get("full_name"), str)
        or metadata["full_name"].lower() != target.lower()
    ):
        return []
    return parse_catalog(fetch(CATALOG_URL, timeout))
