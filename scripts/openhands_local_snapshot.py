#!/usr/bin/env python3
"""Take an event snapshot before invoking any agent.

Recover at most once per runner, only from transient local I/O. Never interpret
an agent's text as a signal to rerun an already-started role.
"""

from __future__ import annotations

import argparse
import errno
import json
import os
import tempfile
from contextlib import suppress
from pathlib import Path

from openhands_events import gespeicherte_gespraeche

_TRANSIENT = frozenset({errno.EINTR, errno.EAGAIN})


def atomic_record(destination: Path, basis: Path) -> None:
    data = json.dumps(gespeicherte_gespraeche(basis))
    temp: Path | None = None
    try:
        # Keep the temporary file on the same filesystem for atomic replacement.
        with tempfile.NamedTemporaryFile(dir=destination.parent, mode="w", encoding="utf-8", delete=False) as handle:
            temp = Path(handle.name)
            handle.write(data)
        temp.replace(destination)
        temp = None
    finally:
        if temp is not None:
            # Best effort for our own temp only; preserve the original error.
            with suppress(OSError):
                temp.unlink(missing_ok=True)


def record_with_local_recovery(
    destination: Path,
    basis: Path,
    retry_marker: Path,
    record=atomic_record,
) -> bool:
    """Return whether recovery was used; propagate all other I/O failures."""
    try:
        record(destination, basis)
    except OSError as error:
        if error.errno not in _TRANSIENT:
            raise
        # Consume the runner-level token before retrying. Existing files or
        # uncertain marker writes fail without another attempt.
        fd = os.open(retry_marker, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        os.close(fd)
        record(destination, basis)
        return True
    return False


def main() -> int:
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("--record", type=Path, required=True)
    args.add_argument("--retry-marker", type=Path, required=True)
    args.add_argument("--basis", type=Path, default=Path.home() / ".openhands" / "conversations")
    options = args.parse_args()
    try:
        recovered = record_with_local_recovery(options.record, options.basis, options.retry_marker)
    except OSError:
        print("::error::Lokalen Ereignisstand nicht gespeichert. Kein Agent gestartet.")
        return 2
    if recovered:
        print("::notice::Ein vorübergehender lokaler Snapshot-Fehler wurde vor dem Rollenstart behoben.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
