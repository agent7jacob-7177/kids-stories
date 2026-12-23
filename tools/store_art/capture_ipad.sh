#!/bin/bash
# Store screenshots, step 1 for the App Store (task 1991): the same six scenes as capture_android.py, on the iPad
# simulator. WRITTEN ON LINUX WITHOUT A MAC: NOT RUN. agent07 runs it on a build Mac (like tools/qa/ios_walk.sh),
# then frames the raw files:  python3 tools/store_art/make_screens.py OUT/raw apple-ipad13
# usage: capture_ipad.sh SRC OUT [UDID]   (SRC: a kids-stories checkout; UDID: default a booted iPad Pro 13-inch)
# Needs a booted iPad Pro 13-inch (M4 or M5) simulator, in landscape: its screenshot is 2752 x 2064, the App Store size.
# Writes OUT/raw/01-pond-help.png ... 06-grownup.png (same names as the Android set) and prints which scenes are missing.
# Things not checked (UNVERIFIED): that Maestro's longPressOn lasts the 3 s the lock needs (if not, the grown-up scene
# is missing: take it by hand), that the iOS accessibility label of the lock and of the Back arrow match the Android ones,
# and the exact frame of the pick-a-friend page (the script waits 9 s into the page, as the Android capture does).
# Scenes: 03-bedtime = story 1 (Goodnight, Bo), 5th screen; 01-pond-help and 02-pick-friend = story 2 (Pip), the find
# help done, and the pick-a-friend page 9 s after it opens; 04-gift = Home on day 1; 05-friends and 06-grownup after.
set -u
[ -d "${1:-}/iosApp" ] || { echo "usage: capture_ipad.sh SRC OUT [UDID] (SRC: a kids-stories checkout)"; exit 2; }
SRC=$(cd "$1" && pwd) OUT=$(mkdir -p "$2" && cd "$2" && pwd) U=${3:-} B=com.code7.kidsstories
export PATH=/opt/homebrew/bin:$HOME/.maestro/bin:$PATH MAESTRO_DISABLE_UPDATE_CHECK=true
RAW="$OUT/raw"; mkdir -p "$RAW"
pick_ipad() {
  local booted
  booted=$(xcrun simctl list devices booted)
  { echo "$booted" | grep -i 'iPad Pro 13'; echo "$booted" | grep -i 'iPad'; } |
    grep -oE '[0-9A-F]{8}-([0-9A-F]{4}-){3}[0-9A-F]{12}' | head -1
}
[ -n "$U" ] || U=$(pick_ipad)
[ -n "$U" ] || { echo "FAIL: no booted iPad simulator"; exit 1; }
export JAVA_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null || /usr/libexec/java_home) GRADLE_OPTS="-Dorg.gradle.jvmargs=-Xmx3g"
cd "$SRC/iosApp" && xcodegen -q && xcodebuild build -project iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' -derivedDataPath build/sim ARCHS=arm64 ONLY_ACTIVE_ARCH=YES \
  CODE_SIGNING_ALLOWED=NO -quiet > "$OUT/build.log" 2>&1 || { echo "FAIL: build (see $OUT/build.log)"; exit 1; }
APP="$SRC/iosApp/build/sim/Build/Products/Debug-iphonesimulator/iosApp.app"
# A clean status bar for the simulator (the framing cuts to the app's stage and drops the bar anyway).
xcrun simctl boot "$U" 2>/dev/null; xcrun simctl bootstatus "$U" -b >/dev/null
xcrun simctl status_bar "$U" override --time 12:00 --batteryState charged --batteryLevel 100 --wifiBars 3 --cellularMode notSupported 2>/dev/null

# One page of a story: wait for its Next arrow (the auto help runs by itself), screenshot, tap Next.
page() { cat <<Y
- extendedWaitUntil:
    visible: "Next page|Read again"
    timeout: 150000
- takeScreenshot: "$1"
- tapOn:
    text: "Next page"
    optional: true
    waitToSettleTimeoutMs: 500
    retryTapIfNoChange: false
- extendedWaitUntil:
    notVisible: "Next page"
    timeout: 6000
    optional: true
Y
}
flowhead() { printf 'appId: %s\n---\n- setOrientation: LANDSCAPE_LEFT\n' "$B"; }
open_gift() { printf -- '- tapOn:\n    text: "Today.s story"\n    index: 0\n    waitToSettleTimeoutMs: 500\n    retryTapIfNoChange: false\n'; }

# Story 1 (shift 0): Goodnight, Bo. Home first (the gift), then screens 1 to 5.
{ flowhead; echo '- takeScreenshot: "04-gift"'; open_gift; for i in 1 2 3 4 5; do page "bo$i"; done; } > "$OUT/f_bo.yaml"
# Story 2 (shift 1): Pip. Screens 1 and 2, then the pick-a-friend page (no Next arrow: wait for its prompt, then 9 s), then screen 3.
{ flowhead; open_gift; page pip1; page pip2
  cat <<'Y'
- extendedWaitUntil:
    visible: "Fern the frog"
    timeout: 60000
- extendedWaitUntil:
    visible: "no such text, waits 9 s"
    timeout: 9000
    optional: true
- takeScreenshot: "02-pick-friend"
Y
  page pip3; } > "$OUT/f_pip.yaml"
# Friends book and the grown-up lock (shift 1 Home).
cat > "$OUT/f_home.yaml" <<Y
appId: $B
---
- setOrientation: LANDSCAPE_LEFT
- tapOn: "Animal Friends"
- extendedWaitUntil:
    visible: "Animal Friends"
    timeout: 5000
- takeScreenshot: "05-friends"
- tapOn:
    id: "Back"
    optional: true
- longPressOn: "Grown-ups: hold for 3 seconds"
- extendedWaitUntil:
    visible: ".*what is.*"
    timeout: 8000
- copyTextFrom:
    text: ".*what is.*"
- evalScript: \${output.ans = (function () { var m = maestro.copiedText.match(/(\\d+)\\s*\\S\\s*(\\d+)/); return m ? m[1] * m[2] : 0 })()}
- inputText: \${output.ans}
- tapOn: "Check"
- extendedWaitUntil:
    visible: "Grown-ups"
    timeout: 8000
- takeScreenshot: "06-grownup"
Y

run() { # SHIFT FLOW: fresh launch on that day, run the flow, copy its screenshots
  xcrun simctl terminate "$U" $B 2>/dev/null
  SIMCTL_CHILD_TZ=America/New_York SIMCTL_CHILD_KS_DAY_SHIFT=$1 xcrun simctl launch "$U" $B >/dev/null; sleep 6
  maestro --device "$U" test "$OUT/$2" > "$OUT/$2.log" 2>&1 || echo "WARN: $2 failed (see $OUT/$2.log)"
  local run; run=$(ls -td "$HOME"/.maestro/tests/*/ 2>/dev/null | head -1)
  [ -n "$run" ] && find "$run" -name '*.png' -exec cp {} "$RAW/" \;
}
xcrun simctl terminate "$U" $B 2>/dev/null; xcrun simctl uninstall "$U" $B 2>/dev/null; xcrun simctl install "$U" "$APP"
run 0 f_bo.yaml
run 1 f_pip.yaml
run 1 f_home.yaml
cp "$RAW/bo5.png" "$RAW/03-bedtime.png" 2>/dev/null     # Bo's 5th screen (Hazel's sleepy smile)
cp "$RAW/pip3.png" "$RAW/01-pond-help.png" 2>/dev/null  # Pip's 3rd screen: Fern hops out
xcrun simctl status_bar "$U" clear 2>/dev/null
miss=0
for n in 01-pond-help 02-pick-friend 03-bedtime 04-gift 05-friends 06-grownup; do
  [ -f "$RAW/$n.png" ] || { echo "MISSING scene: $n"; miss=$((miss + 1)); }
done
echo "raw files in $RAW; next: python3 tools/store_art/make_screens.py $RAW apple-ipad13"
[ "$miss" -eq 0 ]
