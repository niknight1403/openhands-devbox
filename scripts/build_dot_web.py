#!/usr/bin/env python3
"""Build a self-contained, no-dependency desktop/mobile web distribution."""

from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ("index.html", "style.css", "workspace.mjs", "atlas-policy.mjs")


def main():
    source = ROOT / "dot-web"
    out = ROOT / "dist" / "dot-workspace"
    payload = {name: (source / name).read_bytes() for name in ASSETS}
    out.mkdir(parents=True, exist_ok=True)
    for name, content in payload.items():
        (out / name).write_bytes(content)
    archive = out.parent / "dot-workspace-web.zip"
    with ZipFile(archive, "w", compression=ZIP_DEFLATED) as zipped:
        for name, content in payload.items():
            entry = ZipInfo(name, date_time=(2020, 1, 1, 0, 0, 0))
            entry.compress_type = ZIP_DEFLATED
            zipped.writestr(entry, content)
    print(archive.relative_to(ROOT))


if __name__ == "__main__":
    main()
