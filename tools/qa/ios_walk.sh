#!/bin/bash
# Giggle Hollow walk on the iPad simulator (Build 2, row 1342), run on a build Mac (agentaa7) as the login user.
# Builds the app for the simulator from the kids-stories tree in SRC, then for each of the three bundled stories
# (KS_DAY_SHIFT 0, 1, 2 = three consecutive days of one fresh install: one story a day, task 1959) installs once
# and opens each day's gift and lets every page's help run by itself, screenshotting each page once its Next arrow
# shows and the end screen. usage: ios_walk.sh SRC OUT [UDID]   (UDID: default the first booted iPad)
# KS_SHIFTS="0 1 2 3" walks more days: from the third day on the stories come from the published pack (task 1962).
# Exits non-zero when the build fails or a story does not reach its end screen with screenshots.
set -u
[ -d "${1:-}/iosApp" ] || { echo "usage: ios_walk.sh SRC OUT [UDID] (SRC: a kids-stories checkout)"; exit 2; }
SRC=$(cd "$1" && pwd) OUT=$(mkdir -p "$2" && cd "$2" && pwd) U=${3:-} B=com.code7.kidsstories
export PATH=/opt/homebrew/bin:$HOME/.maestro/bin:$PATH MAESTRO_DISABLE_UPDATE_CHECK=true
# Default: a booted iPad Pro 13-inch (the size the POINT and the goldens assume), else the first booted iPad.
# (macOS ships bash 3.2: keep command substitutions out of ${...:-...}.)
pick_ipad() {
  local booted
  booted=$(xcrun simctl list devices booted)
  { echo "$booted" | grep -i 'iPad Pro 13'; echo "$booted" | grep -i 'iPad'; } |
    grep -oE '[0-9A-F]{8}-([0-9A-F]{4}-){3}[0-9A-F]{12}' | head -1
}
[ -n "$U" ] || U=$(pick_ipad)
[ -n "$U" ] || { echo "FAIL: no booted iPad simulator (boot one, or pass its UDID)"; exit 1; }
echo "simulator $U"
export JAVA_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null || /usr/libexec/java_home) GRADLE_OPTS="-Dorg.gradle.jvmargs=-Xmx3g"
cd "$SRC/iosApp" && xcodegen -q && xcodebuild build -project iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' -derivedDataPath build/sim ARCHS=arm64 ONLY_ACTIVE_ARCH=YES \
  CODE_SIGNING_ALLOWED=NO -quiet > "$OUT/build.log" 2>&1 || { echo "FAIL: simulator build (see $OUT/build.log)"; exit 1; }
APP="$SRC/iosApp/build/sim/Build/Products/Debug-iphonesimulator/iosApp.app"
cat > "$OUT/walk.yaml" <<'Y'
appId: com.code7.kidsstories
---
- setOrientation: LANDSCAPE_LEFT
- tapOn:
    text: "Today.s story"
    index: 0
    waitToSettleTimeoutMs: 500
    retryTapIfNoChange: false
- evalScript: ${output.page = 0}
- repeat:
    times: 24
    while:
      notVisible: "Read again"
    commands:
      - evalScript: ${output.page = output.page + 1}
      - extendedWaitUntil:
          visible: "Next page|Read again"
          timeout: 150000
      - takeScreenshot: "${'p' + (output.page < 10 ? '0' : '') + output.page}"  # quoted: ': ' breaks plain YAML
      - tapOn:
          text: "Next page"
          optional: true
          waitToSettleTimeoutMs: 500
          retryTapIfNoChange: false
      # A fresh page hides its arrow until the page is done; wait for that, so the old page's arrow is never tapped.
      - extendedWaitUntil:
          notVisible: "Next page"
          timeout: 6000
          optional: true
- takeScreenshot: end
Y
xcrun simctl boot "$U" 2>/dev/null; xcrun simctl bootstatus "$U" -b >/dev/null
fails=0
# One fresh install, then the days in order: the app unlocks one story a day (task 1959), so shift 0, 1, 2 give stories
# 1, 2, 3 (the bundled ids in order). Installing again for each shift would show story 1 every time.
xcrun simctl terminate "$U" $B 2>/dev/null; xcrun simctl uninstall "$U" $B 2>/dev/null; xcrun simctl install "$U" "$APP"
for shift in ${KS_SHIFTS:-0 1 2}; do
  D="$OUT/shift$shift"; mkdir -p "$D"
  xcrun simctl terminate "$U" $B 2>/dev/null
  SIMCTL_CHILD_TZ=America/New_York SIMCTL_CHILD_KS_DAY_SHIFT=$shift xcrun simctl launch "$U" $B >/dev/null; sleep 6
  start=$(date +%s)
  (cd "$D" && maestro --device "$U" test "$OUT/walk.yaml" > maestro.log 2>&1); rc=$?
  # Maestro writes takeScreenshot files under ~/.maestro/tests/<run>/, never into the working directory.
  run=$(ls -td "$HOME"/.maestro/tests/*/ 2>/dev/null | head -1)
  [ -n "$run" ] && find "$run" -name '*.png' -exec cp {} "$D/" \;
  pid=$(xcrun simctl spawn "$U" launchctl list 2>/dev/null | awk '/UIKitApplication:com.code7.kidsstories/ {print $1}')
  shots=$(find "$D" -maxdepth 1 -name 'p*.png' | wc -l | tr -d ' ')
  echo "shift $shift: maestro exit $rc, $(( $(date +%s) - start )) s, $shots page shots, end shot $([ -f "$D/end.png" ] && echo yes || echo no), app pid ${pid:-none}"
  [ "$rc" -eq 0 ] && [ "$shots" -gt 0 ] && [ -f "$D/end.png" ] || fails=$((fails + 1))
done
xcrun simctl terminate "$U" $B 2>/dev/null
ls "$HOME/Library/Logs/DiagnosticReports" 2>/dev/null | grep -i -E 'iosApp|kidsstories' | tail -3
[ "$fails" -eq 0 ] || { echo "FAIL: $fails stories did not reach the end screen with screenshots"; exit 1; }
