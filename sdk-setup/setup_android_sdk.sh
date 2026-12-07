#!/usr/bin/env bash
set -euo pipefail

# Installiert JDK 17 und die für dieses Repository benötigten Android-SDK-Pakete.
# Aufruf aus dem Repository: bash sdk-setup/setup_android_sdk.sh

SDK_ROOT="${ANDROID_SDK_ROOT:-/opt/android-sdk}"
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux_latest.zip"

if [[ "${EUID}" -ne 0 ]]; then
  echo "Bitte mit sudo ausführen: sudo bash sdk-setup/setup_android_sdk.sh" >&2
  exit 1
fi
if ! command -v apt-get >/dev/null 2>&1; then
  echo "Dieses Setup unterstützt derzeit Ubuntu/Debian-Systeme mit apt-get." >&2
  exit 2
fi

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y openjdk-17-jdk curl unzip ca-certificates

JAVA_BIN="$(readlink -f "$(command -v java)")"
JAVA_HOME="$(dirname "$(dirname "$JAVA_BIN")")"
if [[ ! -x "$JAVA_HOME/bin/java" ]] || ! "$JAVA_HOME/bin/java" -version 2>&1 | grep -q 'version "17\.'; then
  echo "JDK 17 wurde nicht gefunden; Gradle benötigt für dieses Projekt Java 17." >&2
  exit 3
fi

mkdir -p "$SDK_ROOT/cmdline-tools"
SDKMANAGER="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$SDKMANAGER" ]]; then
  TMP_DIR="$(mktemp -d)"
  trap 'rm -rf -- "$TMP_DIR"' EXIT
  curl --fail --location --silent --show-error "$TOOLS_URL" -o "$TMP_DIR/cmdline-tools.zip"
  unzip -q "$TMP_DIR/cmdline-tools.zip" -d "$TMP_DIR/unpacked"
  if [[ ! -d "$TMP_DIR/unpacked/cmdline-tools" ]]; then
    echo "Google-Archiv enthält kein cmdline-tools-Verzeichnis." >&2
    exit 4
  fi
  mkdir -p "$SDK_ROOT/cmdline-tools/latest"
  cp -a "$TMP_DIR/unpacked/cmdline-tools/." "$SDK_ROOT/cmdline-tools/latest/"
fi

SDKMANAGER="$SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$SDKMANAGER" ]]; then
  echo "sdkmanager wurde nicht installiert: $SDKMANAGER" >&2
  exit 5
fi

# Lizenzannahme bleibt bewusst interaktiv und wird nicht automatisch bestätigt.
"$SDKMANAGER" --sdk_root="$SDK_ROOT" --licenses
"$SDKMANAGER" --sdk_root="$SDK_ROOT" --install \
  "platform-tools" \
  "platforms;android-34" \
  "build-tools;34.0.0"

# Systemweite Umgebungsvariablen für Login-Shells und den nachfolgenden Build.
PROFILE_FILE="/etc/profile.d/android-sdk.sh"
cat > "$PROFILE_FILE" <<EOF
export JAVA_HOME="$JAVA_HOME"
export ANDROID_HOME="$SDK_ROOT"
export ANDROID_SDK_ROOT="$SDK_ROOT"
export PATH="\$JAVA_HOME/bin:\$ANDROID_HOME/cmdline-tools/latest/bin:\$ANDROID_HOME/platform-tools:\$PATH"
EOF
chmod 0644 "$PROFILE_FILE"

# Globale Befehle für nicht-interaktive Shells. Bestehende reguläre Dateien
# werden nicht überschrieben.
for tool in sdkmanager adb; do
  source="$SDK_ROOT/cmdline-tools/latest/bin/$tool"
  [[ "$tool" != adb ]] || source="$SDK_ROOT/platform-tools/adb"
  if [[ -e "/usr/local/bin/$tool" && ! -L "/usr/local/bin/$tool" ]]; then
    echo "Abbruch: /usr/local/bin/$tool existiert bereits und ist keine Symlink-Datei." >&2
    exit 6
  fi
  ln -sfn "$source" "/usr/local/bin/$tool"
done

BUILD_TOOLS="$SDK_ROOT/build-tools/34.0.0"
for tool in aapt2 apksigner zipalign d8; do
  if [[ -x "$BUILD_TOOLS/$tool" ]]; then
    if [[ -e "/usr/local/bin/$tool" && ! -L "/usr/local/bin/$tool" ]]; then
      echo "Abbruch: /usr/local/bin/$tool existiert bereits und ist keine Symlink-Datei." >&2
      exit 6
    fi
    ln -sfn "$BUILD_TOOLS/$tool" "/usr/local/bin/$tool"
  fi
done

# Gradle erhält den SDK-Pfad ohne Umgebungsvariablen. Die Datei ist lokal und
# darf nicht in Git eingecheckt werden.
LOCAL_PROPERTIES="$REPO_ROOT/android/local.properties"
if [[ -f "$LOCAL_PROPERTIES" ]] && ! grep -q '^sdk\.dir=' "$LOCAL_PROPERTIES"; then
  echo "Abbruch: $LOCAL_PROPERTIES existiert, enthält aber keinen sdk.dir-Eintrag." >&2
  exit 7
fi
if [[ -f "$LOCAL_PROPERTIES" ]]; then
  sed -i "s|^sdk\.dir=.*|sdk.dir=$SDK_ROOT|" "$LOCAL_PROPERTIES"
else
  printf 'sdk.dir=%s\n' "$SDK_ROOT" > "$LOCAL_PROPERTIES"
fi

printf 'Android SDK bereit unter %s\n' "$SDK_ROOT"
printf 'Repository: %s\n' "$REPO_ROOT"
printf 'Nächster Schritt: cd android && ./gradlew --no-daemon --console=plain assembleDebug\n'
