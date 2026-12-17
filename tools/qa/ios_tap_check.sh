#!/bin/bash
# Which taps reach the story card on the iPad simulator (task 1396 follow-up), told by what the app plays.
# Opens today's story, lets page 1's line and prompt finish, then taps the speaker ("Read this page again"), the
# card text by its accessibility label (Maestro taps the middle of the text: some word there), and the first word by
# point (190,878 in landscape points). Every tap on a word plays a pop and that word's span of the line's clip.
# The app's audio queue starts in the unified log give what played and for how long; sound effects use players made
# when the story opens, clips get a new player primed just before they start.
# usage: ios_tap_check.sh APP OUT [UDID]
set -u
APP=$1 OUT=$2 U=${3:-37533047-CE9E-4BE4-9598-3DB879B5D5AA} B=com.code7.kidsstories
export PATH=/opt/homebrew/bin:$HOME/.maestro/bin:$PATH MAESTRO_DISABLE_UPDATE_CHECK=true
mkdir -p "$OUT" && cd "$OUT" || exit 1
wait_s() { printf -- '- extendedWaitUntil:\n    visible: "zzz never shown"\n    timeout: %s\n    optional: true\n' "$1"; }
tap() { printf -- '- tapOn:\n    %s\n    waitToSettleTimeoutMs: 500\n    retryTapIfNoChange: false\n' "$1"; }
{
  printf 'appId: com.code7.kidsstories\n---\n- setOrientation: LANDSCAPE_LEFT\n'
  tap 'text: "Today.s story"'; wait_s 11000
  tap 'text: "Read this page again"'; wait_s 8000
  tap 'text: "Pip the duckling.*"'; wait_s 2500
  tap 'point: "190,878"'; wait_s 3000
} > tap.yaml
xcrun simctl terminate "$U" $B 2>/dev/null; xcrun simctl uninstall "$U" $B 2>/dev/null; xcrun simctl install "$U" "$APP"
SIMCTL_CHILD_TZ=America/New_York SIMCTL_CHILD_KS_DAY_SHIFT=0 xcrun simctl launch "$U" $B > /dev/null; sleep 6
xcrun simctl spawn "$U" log stream --style compact --level debug --predicate 'process == "iosApp"' > log.txt 2>&1 &
LP=$!; sleep 1
maestro --device "$U" test tap.yaml > maestro.log 2>&1; echo "maestro exit $?"
sleep 1; kill $LP 2>/dev/null
sed -E 's/[│╭╮╰╯─]+//g' maestro.log | grep -E 'COMPLETED|FAILED|WARNED' | grep -v zzz | cut -c1-90
/usr/bin/python3 - log.txt <<'PY'
import re, sys
prime, start, rows = {}, {}, []
sec = lambda t: (lambda h, m, s: int(h) * 3600 + int(m) * 60 + float(s))(*t.split(":"))
for line in open(sys.argv[1], errors="replace"):
    m = re.search(r"^\S+ ([0-9:.]+) .*AQ_API_V2Impl\.cpp:(450|401|477) +(\w+): *->(0x[0-9a-f]+) *(\w*)", line)
    if not m:
        continue
    t, call, q, how = sec(m.group(1)), m.group(3), m.group(4), m.group(5)
    if call == "AudioQueuePrime":
        prime[q] = t
    elif call == "AudioQueueStartWithFlags":
        start[q] = t
        rows.append([t, q, "clip" if t - prime.get(q, -9) < 0.3 else "sound effect", None])
    elif call == "AudioQueueStop" and how == "immediate" and q in start:
        for r in reversed(rows):
            if r[1] == q and r[3] is None:
                r[3] = t - r[0]
                break
t0 = rows[0][0] if rows else 0
print("audio queue starts (s after the first, kind, seconds played):")
for t, q, kind, d in rows:
    print(f"  {t - t0:7.2f}  {kind:12s} {'?' if d is None else f'{d:.2f}'}")
PY
