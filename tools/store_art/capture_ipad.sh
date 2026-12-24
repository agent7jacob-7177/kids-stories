#!/bin/bash
# Store screenshots, step 1 for the App Store (task 1991): the same five scenes as capture_android.py, on the iPad
# simulator. agent07 runs it on a build Mac (like tools/qa/ios_walk.sh),
# then frames the raw files:  python3 tools/store_art/make_screens.py OUT/raw apple-ipad13
# usage: capture_ipad.sh SRC OUT [UDID]   (SRC: a kids-stories checkout; UDID: default a booted iPad Pro 13-inch)
# Needs a booted iPad Pro 13-inch (M4 or M5) simulator, in landscape: its screenshot is 2752 x 2064, the App Store size.
# Writes OUT/raw/01-pond-help.png ... 05-friends.png (same names as the Android set) and prints which scenes are missing.
# Run on a build Mac on 2026-12-23 (iPad Pro 13-inch M5, iOS 27.2). The raw files come out in portrait pixels
# (2064 x 2752, the picture turned); make_screens.py turns them upright.
# Scenes: 03-bedtime = story 1 (Goodnight, Bo), 5th screen; 01-pond-help and 02-pick-friend = story 2 (Pip), the find
# help done, and the pick-a-friend page (chosen by eye from OUT/burst); 04-gift = Home on day 1; 05-friends after.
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

# Story 1 (shift 0): Goodnight, Bo. Home first (the gift), then to the end (a finished story puts its friends in the book).
{ flowhead; echo '- takeScreenshot: "04-gift"'; open_gift; for i in 1 2 3 4 5 6; do page "bo$i"; done; } > "$OUT/f_bo.yaml"
# Story 2 (shift 1): Pip, to the end. The pick-a-friend page comes after screen 2, has no Next arrow and moves on by itself
# after about 16 s, too fast for Maestro: burst() takes pictures of it from outside.
{ flowhead; open_gift; for i in 1 2 3 4 5 6 7; do page "pip$i"; done; } > "$OUT/f_pip.yaml"
burst() { # from the moment screen 2 is saved: a picture every second for 45 s, in OUT/burst (choose 02-pick-friend by eye)
  rm -rf "$OUT/burst"; mkdir -p "$OUT/burst"; touch "$OUT/burst/start"
  for _ in $(seq 900); do
    [ -n "$(find "$HOME/.maestro/tests" -name pip2.png -newer "$OUT/burst/start" 2>/dev/null)" ] && break; sleep 1
  done
  for n in $(seq -w 45); do xcrun simctl io "$U" screenshot "$OUT/burst/c$n.png" >/dev/null 2>&1; sleep 1; done
}
# Friends book (shift 1 Home).
cat > "$OUT/f_home.yaml" <<Y
appId: $B
---
- setOrientation: LANDSCAPE_LEFT
- tapOn: "Animal Friends"
- extendedWaitUntil:
    visible: "Animal Friends"
    timeout: 5000
- takeScreenshot: "05-friends"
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
burst & run 1 f_pip.yaml; wait
run 1 f_home.yaml
cp "$RAW/bo5.png" "$RAW/03-bedtime.png" 2>/dev/null     # Bo's 5th screen (Hazel's sleepy smile)
cp "$RAW/pip3.png" "$RAW/01-pond-help.png" 2>/dev/null  # Pip's 3rd screen: Fern hops out
xcrun simctl status_bar "$U" clear 2>/dev/null
miss=0
for n in 01-pond-help 03-bedtime 04-gift 05-friends; do
  [ -f "$RAW/$n.png" ] || { echo "MISSING scene: $n"; miss=$((miss + 1)); }
done
echo "choose raw/02-pick-friend.png from $OUT/burst; raw files in $RAW; next: python3 tools/store_art/make_screens.py $RAW apple-ipad13"
[ "$miss" -eq 0 ]
