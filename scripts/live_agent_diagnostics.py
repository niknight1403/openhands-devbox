"""Safe diagnostics for a real CLI smoke run. Never print raw event text."""
import json
import re
import sys
from pathlib import Path

PATTERNS = {
    "cache_parameter": r"prompt_cache_(?:key|retention).{0,120}(?:unsupported|unknown|invalid)|(?:unsupported|unknown|invalid).{0,120}prompt_cache_",
    "bad_request": r"BadRequestError|HTTP[/ 1.]*400|Error code: 400",
    "rate_limit": r"RateLimitError|rate.limit|Error code: 429",
    "authentication": r"AuthenticationError|Error code: 401",
    "unavailable": r"ServiceUnavailableError|Error code: 503",
    "timeout": r"TimeoutError|timed out",
    "tool_validation": r"tool.{0,60}(?:validation|invalid|failed)|ValidationError",
    "context_limit": r"ContextWindowExceededError|context length",
}
KINDS = {
    "ConversationErrorEvent", "ActionEvent", "ObservationEvent",
    "MessageEvent", "ConversationStateUpdateEvent", "AgentErrorEvent",
}


def summarize(state_file: Path, log_file: Path, base: Path) -> bool:
    previous = set(json.loads(state_file.read_text(encoding="utf-8")))
    counts = dict.fromkeys(sorted(KINDS), 0)
    categories = set()

    def classify(value):
        for name, pattern in PATTERNS.items():
            if re.search(pattern, value, re.I):
                categories.add(name)

    for folder in base.iterdir() if base.is_dir() else ():
        if not folder.is_dir() or folder.name in previous:
            continue
        for path in (folder / "events").glob("*.json"):
            try:
                raw = path.read_text(encoding="utf-8")
                obj = json.loads(raw)
            except (OSError, ValueError):
                continue
            if not isinstance(obj, dict):
                continue
            kind = obj.get("kind")
            if kind in counts:
                counts[kind] += 1
            if kind in {"ConversationErrorEvent", "AgentErrorEvent"}:
                classify(raw)
    if log_file.is_file():
        with log_file.open(encoding="utf-8", errors="replace") as stream:
            for line in stream:
                classify(line)
    print("Agent event counts:", json.dumps(counts, sort_keys=True))
    print("Diagnostic categories:", ", ".join(sorted(categories)) or "none detected")
    return not (counts["ConversationErrorEvent"] or counts["AgentErrorEvent"])


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: live_agent_diagnostics.py STATE LOG")
    ok = summarize(Path(sys.argv[1]), Path(sys.argv[2]),
                   Path.home() / ".openhands" / "conversations")
    raise SystemExit(0 if ok else 1)
