#!/usr/bin/env bash
# Run only against a fresh CI emulator, never an attached real phone.
set -euo pipefail

apk=${1:?Usage: android_emulator_smoke.sh APK LOG_DIRECTORY}
logs=${2:?Usage: android_emulator_smoke.sh APK LOG_DIRECTORY}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
if [[ -z "$sdk" || ! -f "$apk" ]]; then
  echo "Android SDK or debug APK is missing." >&2
  exit 2
fi
mkdir -p "$logs"
export ANDROID_AVD_HOME
ANDROID_AVD_HOME=$(mktemp -d)
export ANDROID_ADB_SERVER_PORT=5038
avd=devbox-smoke
serial=emulator-5556
# AOSP exercises the same APK and WebView without the unrelated GMS FontsProvider.
# Google API images remain available for an explicit compatibility run.
image=${ANDROID_SMOKE_IMAGE:-system-images;android-34;default;x86_64}
manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
avd_manager="$sdk/cmdline-tools/latest/bin/avdmanager"
if [[ ! -x "$manager" ]]; then
  manager=$(command -v sdkmanager)
  avd_manager=$(command -v avdmanager)
fi
"$manager" --sdk_root="$sdk" --install emulator platform-tools "$image" > "$logs/sdk.txt" 2>&1 || {
  tail -70 "$logs/sdk.txt" >&2
  exit 2
}
adb="$sdk/platform-tools/adb"
emu="$sdk/emulator/emulator"
printf 'no\n' | "$avd_manager" create avd --name "$avd" --package "$image" --force > "$logs/avd.txt" 2>&1
"$adb" -P "$ANDROID_ADB_SERVER_PORT" start-server
emu_pid=
cleanup() {
  if [[ -n "$emu_pid" ]]; then
    kill "$emu_pid" 2>/dev/null || true
    wait "$emu_pid" 2>/dev/null || true
  fi
  "$adb" -P "$ANDROID_ADB_SERVER_PORT" kill-server >/dev/null 2>&1 || true
}
trap cleanup EXIT
args=(-memory 3072 -avd "$avd" -port 5556 -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -no-snapshot -camera-back none)
if [[ -r /dev/kvm && -w /dev/kvm ]] && "$emu" -accel-check > "$logs/accel.txt" 2>&1; then
  args+=(-accel on)
  echo 'Emulator: KVM acceleration'
else
  # Recent SDKs require explicit opt-in for software CPU emulation.
  export ANDROID_I_WANT_MY_TCG=yes
  args+=(-accel off)
  echo 'Emulator: software acceleration; slower boot'
fi
"$emu" "${args[@]}" > "$logs/emulator.txt" 2>&1 &
emu_pid=$!
booted=false
for ((i=0; i<270; i++)); do
  if ! kill -0 "$emu_pid" 2>/dev/null; then
    tail -70 "$logs/emulator.txt" >&2
    exit 1
  fi
  boot=$(timeout 4 "$adb" -P "$ANDROID_ADB_SERVER_PORT" -s "$serial" shell getprop sys.boot_completed 2>/dev/null || true)
  if [[ "${boot//$'\r'/}" == 1 ]]; then
    booted=true
    break
  fi
  sleep 2
done
if [[ "$booted" != true ]]; then
  tail -70 "$logs/emulator.txt" >&2
  echo "Emulator did not reach Android boot completion." >&2
  exit 1
fi
run_adb() { timeout 45 "$adb" -P "$ANDROID_ADB_SERVER_PORT" -s "$serial" "$@"; }
run_adb shell input keyevent 82
run_adb shell settings put global window_animation_scale 0
run_adb shell settings put global transition_animation_scale 0
run_adb shell settings put global animator_duration_scale 0
run_adb install "$apk"
run_adb shell am start -W -n dev.openhands.devbox/.ui.MainActivity
python3 "$(dirname "$0")/android_ui_smoke.py" "$adb" "$ANDROID_ADB_SERVER_PORT" "$serial" "$logs"
