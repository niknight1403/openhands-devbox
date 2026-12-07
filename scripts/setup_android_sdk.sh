#!/usr/bin/env bash
# Richtet JDK 17 und das Android SDK (Platform 34, Build-Tools 34.0.0) ein.
# Gedacht fuer Umgebungen ohne vorinstalliertes SDK: Sandbox, Codespace, eigener Rechner.
# Idempotent: vorhandene Teile werden uebersprungen.
#
#   bash scripts/setup_android_sdk.sh
#   ANDROID_SDK_ROOT=/opt/android-sdk bash scripts/setup_android_sdk.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK_DIR="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
JDK_HOME="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}"
CMDLINE_TOOLS_VERSION="${CMDLINE_TOOLS_VERSION:-13114758}"
PACKAGES=("platform-tools" "platforms;android-34" "build-tools;34.0.0")
SDKMANAGER="$SDK_DIR/cmdline-tools/latest/bin/sdkmanager"

log() { printf '%s\n' "$*"; }

als_root() {
  if [ "$(id -u)" -eq 0 ]; then "$@"; else sudo "$@"; fi
}

# 1. JDK 17
if [ ! -x "$JDK_HOME/bin/java" ]; then
  log "JDK 17 fehlt, installiere openjdk-17-jdk-headless ..."
  if ! command -v apt-get >/dev/null 2>&1; then
    log "apt-get nicht gefunden. Bitte JDK 17 bereitstellen und JAVA_HOME setzen." >&2
    exit 2
  fi
  # Manche Sandboxen sperren Port 80; Debian-Quellen laufen auch ueber HTTPS.
  for datei in /etc/apt/sources.list /etc/apt/sources.list.d/*.list /etc/apt/sources.list.d/*.sources; do
    [ -f "$datei" ] || continue
    als_root sed -i \
      's|http://deb.debian.org|https://deb.debian.org|g; s|http://security.debian.org|https://security.debian.org|g' \
      "$datei"
  done
  als_root apt-get update -qq
  als_root apt-get install -y -qq openjdk-17-jdk-headless unzip curl
fi
export JAVA_HOME="$JDK_HOME"

# 2. Command-Line-Tools
if [ ! -x "$SDKMANAGER" ]; then
  log "Android Command-Line-Tools fehlen, lade sie nach $SDK_DIR ..."
  arbeit="$(mktemp -d)"
  curl -sSL -o "$arbeit/cmdtools.zip" \
    "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip"
  unzip -q -o "$arbeit/cmdtools.zip" -d "$arbeit/entpackt"
  mkdir -p "$SDK_DIR/cmdline-tools"
  python3 -c 'import shutil,sys; shutil.rmtree(sys.argv[1], ignore_errors=True)' \
    "$SDK_DIR/cmdline-tools/latest"
  mv "$arbeit/entpackt/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
  python3 -c 'import shutil,sys; shutil.rmtree(sys.argv[1], ignore_errors=True)' "$arbeit"
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
export PATH="$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$PATH"

# 3. Lizenzen und Pakete
set +o pipefail
yes | "$SDKMANAGER" --licenses >/dev/null 2>&1 || true
set -o pipefail
"$SDKMANAGER" --install "${PACKAGES[@]}" >/dev/null
log "Installiert: $(printf '%s ' "${PACKAGES[@]}")"

# 4. Gradle findet das SDK auch ohne Umgebungsvariablen
PROP="$ROOT/android/local.properties"
if [ ! -f "$PROP" ] || ! grep -q '^sdk.dir=' "$PROP"; then
  printf 'sdk.dir=%s\n' "$SDK_DIR" > "$PROP"
  log "android/local.properties geschrieben (sdk.dir=$SDK_DIR)."
else
  log "android/local.properties bleibt unveraendert ($(grep '^sdk.dir=' "$PROP"))."
fi

# 5. In Shells ohne Profil erreichbar machen, wenn erlaubt
if [ -d /usr/local/bin ] && [ -w /usr/local/bin ]; then
  for werkzeug in sdkmanager avdmanager; do
    ln -sfn "$SDK_DIR/cmdline-tools/latest/bin/$werkzeug" "/usr/local/bin/$werkzeug"
  done
  for werkzeug in adb fastboot; do
    ln -sfn "$SDK_DIR/platform-tools/$werkzeug" "/usr/local/bin/$werkzeug"
  done
  for werkzeug in aapt2 apksigner zipalign d8; do
    ln -sfn "$SDK_DIR/build-tools/34.0.0/$werkzeug" "/usr/local/bin/$werkzeug"
  done
fi

log "Fertig. Fuer neue Shells:"
log "  export JAVA_HOME=$JDK_HOME"
log "  export ANDROID_HOME=$SDK_DIR ANDROID_SDK_ROOT=$SDK_DIR"
log "  export PATH=\"\$ANDROID_HOME/cmdline-tools/latest/bin:\$ANDROID_HOME/platform-tools:\$PATH\""
