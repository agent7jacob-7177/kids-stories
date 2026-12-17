#!/usr/bin/env bash
# Launches the iOS app (built by ios.yml into build/dd) on this runner's own iPad simulator (kept between runs,
# see scripts/ios-sim.sh) and screenshots it.
# Runs on a Mac. Usage: scripts/ios-launch-screenshot.sh [out-dir] [device-type]
# Fails when there is no app, or the app is not running after launch.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$(mkdir -p "${1:-$ROOT/build/ios-screenshots}" && cd "${1:-$ROOT/build/ios-screenshots}" && pwd)"
DEVICE_TYPE="${2:-iPad Pro 13-inch (M5)}"
BUNDLE_ID="com.code7.kidsstories"
APP="$ROOT/build/dd/Build/Products/Debug-iphonesimulator/iosApp.app"

[ -d "$APP" ] || { echo "FAIL: no app at $APP" >&2; exit 1; }

# This runner's own simulator of DEVICE_TYPE, kept between runs: a new simulator downloads about 650 MB of
# Siri assets on its first boot (task 1476). One per runner, so parallel jobs on one Mac never share a device.
# shellcheck source=scripts/ios-sim.sh
. "$ROOT/scripts/ios-sim.sh"
UDID="$(ios_sim_reuse kids-stories "$DEVICE_TYPE")" || { echo "FAIL: no '$DEVICE_TYPE' simulator" >&2; exit 1; }
cleanup() {
  ios_sim_release "$UDID"
}
trap cleanup EXIT
xcrun simctl boot "$UDID"
xcrun simctl bootstatus "$UDID" -b >/dev/null
# Fresh install every run: the simulator is reused, so remove the last run's app and its data first.
xcrun simctl uninstall "$UDID" "$BUNDLE_ID" >/dev/null 2>&1 || true
xcrun simctl install "$UDID" "$APP"
# Prints "<bundle id>: <pid>"; simulator apps are processes on the Mac itself.
pid="$(xcrun simctl launch "$UDID" "$BUNDLE_ID" | awk '{print $NF}')"
sleep 8
kill -0 "$pid" 2>/dev/null || { echo "FAIL: app not running after launch" >&2; exit 1; }
xcrun simctl io "$UDID" screenshot "$OUT/ios-launch.png" >/dev/null
# The simulator boots in portrait, and simctl cannot rotate it. The landscape-only app is then drawn turned 90 degrees
# clockwise in the portrait framebuffer, so turn the shot back to what a child holding the iPad sees. sips -r rotates
# clockwise, so 270 is 90 degrees counter-clockwise.
read -r W H < <(sips -g pixelWidth -g pixelHeight "$OUT/ios-launch.png" | awk '/pixelWidth/ {w = $2} /pixelHeight/ {h = $2} END {print w, h}')
if [ "$H" -gt "$W" ]; then
  sips -r 270 "$OUT/ios-launch.png" >/dev/null
fi
echo "screenshot: ios-launch.png"
