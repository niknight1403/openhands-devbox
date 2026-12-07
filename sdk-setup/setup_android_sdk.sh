#!/usr/bin/env bash
# Compatibility entry point; all installation logic lives in scripts/.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
exec bash "$ROOT/scripts/setup_android_sdk.sh" "$@"
