"""Exercise the actual Android app on the isolated smoke-test emulator."""

from __future__ import annotations

import re
import subprocess
import sys
import time
from pathlib import Path
from xml.etree import ElementTree

BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def smoke(adb_path: str, port: str, serial: str, log_dir: Path) -> None:
    if serial != "emulator-5556" or port != "5038":
        raise ValueError("This smoke suite requires its isolated CI emulator")
    adb = (adb_path, "-P", port, "-s", serial)

    def call(*args: str) -> str:
        return subprocess.check_output((*adb, *args), timeout=24, text=True)

    def snapshot(label: str) -> ElementTree.Element:
        call("shell", "uiautomator", "dump", "/sdcard/devbox-smoke.xml")
        xml = call("shell", "cat", "/sdcard/devbox-smoke.xml")
        (log_dir / f"{label}.xml").write_text(xml, encoding="utf-8")
        return ElementTree.fromstring(xml)

    def find(label: str, value: str, allow_substring: bool = False) -> ElementTree.Element:
        deadline = time.monotonic() + 55
        while time.monotonic() < deadline:
            try:
                root = snapshot(label)
            except (subprocess.SubprocessError, ElementTree.ParseError):
                time.sleep(1)
                continue
            for node in root.iter("node"):
                text = node.get("text", "")
                content = node.get("content-desc", "")
                bounds = BOUNDS.fullmatch(node.get("bounds", ""))
                if not bounds:
                    continue
                left, top, right, bottom = map(int, bounds.groups())
                if left >= right or top >= bottom:
                    continue
                if value in (text, content) or (allow_substring and value in text):
                    print(f"{label}: found {value}", flush=True)
                    return node
            time.sleep(1)
        print(call("logcat", "-d", "-b", "crash", "-t", "100"), flush=True)
        print(call("shell", "dumpsys", "activity", "exit-info", "dev.openhands.devbox"), flush=True)
        raise AssertionError(f"{label}: missing {value!r} in the running app")

    def tap(label: str, value: str) -> None:
        node = find(label, value)
        bounds = BOUNDS.fullmatch(node.get("bounds", ""))
        if bounds is None:
            print(call("logcat", "-d", "-b", "crash", "-t", "100"), flush=True)
            raise AssertionError(f"{label}: missing tap bounds")
        x1, y1, x2, y2 = map(int, bounds.groups())
        if x1 >= x2 or y1 >= y2:
            raise AssertionError(f"{label}: tap target is not visible")
        call("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))

    find("01_swarm_home", "Swarm-Deck")
    tap("02_dot_tab", "Dot-Chat")
    find("03_chat", "Chat")
    find("03_studio", "Dot Studio")
    with (log_dir / "dot-studio.png").open("wb") as screenshot:
        subprocess.run((*adb, "exec-out", "screencap", "-p"), stdout=screenshot, timeout=24, check=True)
    tap("03_workspace", "Workspace")
    tap("04_project_loader", "Projekt laden")
    tap("05_local", "Lokale Projekte öffnen")
    tap("05_local_name", "Projektname")
    call("shell", "input", "text", "OfflineStudio")
    call("shell", "input", "keyevent", "4")
    tap("05_create", "Projekt erstellen")
    tap("05_preview", "Vorschau öffnen")
    find("05_rendered", "Quelltext bearbeiten")
    tap("05_edit", "Quelltext bearbeiten")
    tap("05_leave", "Zurück")
    tap("05_reopen", "OfflineStudio")
    find("05_persisted", "<h1>OfflineStudio</h1>", allow_substring=True)
    tap("05_leave_again", "Zurück")
    tap("05_loader", "Zurück")
    find("05_load_repo_screen", "Laden und analysieren")
    call("shell", "input", "keyevent", "4")
    tap("06_workflow", "Live-Workflow")
    find("07_workflow_safe_state", "Noch kein verfolgter Lauf", allow_substring=True)
    tap("08_atlas_tab", "Atlas")
    find("09_atlas", "Fähigkeitsatlas")


if __name__ == "__main__":
    if len(sys.argv) != 5:
        raise SystemExit("usage: android_ui_smoke.py ADB PORT EMULATOR_SERIAL LOG_DIRECTORY")
    smoke(sys.argv[1], sys.argv[2], sys.argv[3], Path(sys.argv[4]))
