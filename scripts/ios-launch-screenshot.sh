#!/usr/bin/env bash
# Launches the iOS app (built by ios.yml into build/dd) on a throwaway iPad simulator and screenshots it.
# Runs on a Mac. Usage: scripts/ios-launch-screenshot.sh [out-dir] [device-type]
# Fails when there is no app, or the app is not running after launch.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$(mkdir -p "${1:-$ROOT/build/ios-screenshots}" && cd "${1:-$ROOT/build/ios-screenshots}" && pwd)"
DEVICE_TYPE="${2:-iPad Pro 13-inch (M5)}"
BUNDLE_ID="com.code7.kidsstories"
APP="$ROOT/build/dd/Build/Products/Debug-iphonesimulator/iosApp.app"
SIM_NAME="kids-stories-shots-$$"

[ -d "$APP" ] || { echo "FAIL: no app at $APP" >&2; exit 1; }

UDID="$(xcrun simctl create "$SIM_NAME" "$DEVICE_TYPE")"
cleanup() {
  xcrun simctl shutdown "$UDID" >/dev/null 2>&1 || true
  xcrun simctl delete "$UDID" >/dev/null 2>&1 || true
}
trap cleanup EXIT
xcrun simctl boot "$UDID"
xcrun simctl bootstatus "$UDID" -b >/dev/null
xcrun simctl install "$UDID" "$APP"
# Prints "<bundle id>: <pid>"; simulator apps are processes on the Mac itself.
pid="$(xcrun simctl launch "$UDID" "$BUNDLE_ID" | awk '{print $NF}')"
sleep 8
kill -0 "$pid" 2>/dev/null || { echo "FAIL: app not running after launch" >&2; exit 1; }
xcrun simctl io "$UDID" screenshot "$OUT/ios-launch.png" >/dev/null
echo "screenshot: ios-launch.png"
