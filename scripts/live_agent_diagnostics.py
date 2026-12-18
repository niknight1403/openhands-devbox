"""Safe diagnostics for a real CLI smoke run. Never print raw event text."""
import json
import re
import sys
from pathlib import Path

PATTERNS = {
    "cache_parameter": r"prompt_cache_(?:key|retention).{0,120}(?:unsupported|unknown|invalid)|(?:unsupported|unknown|invalid).{0,120}prompt_cache_",
    "bad_request": r"BadRequestError|HTTP[/ 1.]*400|Error code: 400",
    "rate_limit": r"RateLimitError|rate[ ._-]*limit|Error code: 429|HTTP[/ 1.]*429",
    "payment_required": r"Error code: 402|HTTP[/ 1.]*402|Payment Required|no credits remaining|insufficient credits",
    "authentication": r"AuthenticationError|Error code: 401",
    "unavailable": r"ServiceUnavailableError|Error code: 50[234]",
    "timeout": r"TimeoutError|timed out",
    "tool_calling": r"tool.{0,80}(?:not supported|unsupported|validation|invalid|failed|missing)|function call.{0,50}(?:not supported|invalid|failed)",
    "context_limit": r"ContextWindowExceededError|context length",
}
KINDS = {
    "ConversationErrorEvent", "ActionEvent", "ObservationEvent",
    "MessageEvent", "ConversationStateUpdateEvent", "AgentErrorEvent",
}


def summarize(state_file: Path, log_file: Path, base: Path) -> int:
    previous = set(json.loads(state_file.read_text(encoding="utf-8")))
    counts = dict.fromkeys(sorted(KINDS), 0)
    categories = set()
    error_categories = set()
    unclassified_errors = 0

    def classify(value):
        matches = {name for name, pattern in PATTERNS.items() if re.search(pattern, value, re.I)}
        categories.update(matches)
        return matches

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
                matches = classify(raw)
                error_categories.update(matches)
                if not matches:
                    unclassified_errors += 1
    if log_file.is_file():
        with log_file.open(encoding="utf-8", errors="replace") as stream:
            for line in stream:
                classify(line)
    print("Agent event counts:", json.dumps(counts, sort_keys=True))
    print("Diagnostic categories:", ", ".join(sorted(categories)) or "none detected")
    if counts["ConversationErrorEvent"] or counts["AgentErrorEvent"]:
        retryable = {"rate_limit", "payment_required", "unavailable", "timeout", "tool_calling"}
        if not unclassified_errors and error_categories and error_categories <= retryable:
            return 3
        return 1
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: live_agent_diagnostics.py STATE LOG")
    code = summarize(Path(sys.argv[1]), Path(sys.argv[2]),
                   Path.home() / ".openhands" / "conversations")
    raise SystemExit(code)
