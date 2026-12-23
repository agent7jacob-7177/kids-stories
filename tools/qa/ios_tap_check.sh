#!/bin/bash
# Which taps reach the story card on the iPad simulator (task 1396 follow-up), told by what the app plays.
# Opens today's story (KS_DAY_SHIFT, default 0), lets page 1's line and prompt finish, then taps the speaker ("Read
# this page again") and the first word of the card by point (POINT, default 190,878: the first word on an iPad Pro 13"
# in landscape points; read it from `maestro hierarchy` on another iPad). A word tap plays a pop, then that word's span
# of the line's clip: compare its length with the word's [start, end] in voice/manifest.json.
# The app's audio queue starts in the unified log give what played and for how long; sound effects use players made
# when the story opens, clips get a new player primed just before they start.
# usage: [KS_DAY_SHIFT=n] [POINT=x,y] ios_tap_check.sh APP OUT [UDID]   (UDID: default the first booted iPad)
# Exits non-zero when the app is missing, the flow fails, or a tap plays nothing.
set -u
[ -d "${1:-}" ] || { echo "usage: ios_tap_check.sh APP OUT [UDID]"; exit 2; }
APP=$(cd "$1" && pwd) OUT=$(mkdir -p "$2" && cd "$2" && pwd) U=${3:-} B=com.code7.kidsstories
SHIFT=${KS_DAY_SHIFT:-0} POINT=${POINT:-190,878}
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
cd "$OUT" || exit 1
wait_s() { printf -- '- extendedWaitUntil:\n    visible: "zzz never shown"\n    timeout: %s\n    optional: true\n' "$1"; }
tap() { printf -- '- tapOn:\n    %s\n    waitToSettleTimeoutMs: 500\n    retryTapIfNoChange: false\n' "$1"; }
{
  printf 'appId: com.code7.kidsstories\n---\n- setOrientation: LANDSCAPE_LEFT\n'
  tap 'text: "Today.s story"'; wait_s 11000
  tap 'text: "Read this page again"'; wait_s 8000
  tap "point: \"$POINT\""; wait_s 3000
} > tap.yaml
xcrun simctl terminate "$U" $B 2>/dev/null; xcrun simctl uninstall "$U" $B 2>/dev/null; xcrun simctl install "$U" "$APP"
# One story a day (task 1959): launch on each day from 0 up to SHIFT so the app unlocks the stories in order.
for d in $(seq 0 "$SHIFT"); do
  xcrun simctl terminate "$U" $B 2>/dev/null
  SIMCTL_CHILD_KS_DAY_SHIFT=$d xcrun simctl launch "$U" $B > /dev/null; sleep 6
done
xcrun simctl spawn "$U" log stream --style compact --level debug --predicate 'process == "iosApp"' > log.txt 2>&1 &
LP=$!; sleep 1
maestro --device "$U" test tap.yaml > maestro.log 2>&1; rc=$?; echo "maestro exit $rc"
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
# The speaker tap replays page 1's line (as long as its first play); the word tap after it plays a pop, then a span.
replay = max((k for k, r in enumerate(rows) if k > 0 and r[2] == "clip" and r[3] and rows[0][3]
              and abs(r[3] - rows[0][3]) < 0.3), default=None)
after = rows[replay + 1:] if replay is not None else []
word = after[-1] if len(after) >= 2 and after[-1][2] == "clip" and after[-1][3] is not None and after[-1][3] < 1.0 else None
print("speaker:", f"replayed the line ({rows[replay][3]:.2f} s)" if replay is not None else "no replay of the line")
print("word tap:", f"a pop, then a {word[3]:.2f} s span" if word else "no span after the pop",
      [(round(r[0] - t0, 2), r[2], None if r[3] is None else round(r[3], 2)) for r in after])
sys.exit(0 if replay is not None and word else 1)
PY
py=$?
[ "$rc" -eq 0 ] && [ "$py" -eq 0 ] || { echo "FAIL: flow exit $rc, speaker replay and word span found: $([ $py -eq 0 ] && echo yes || echo no)"; exit 1; }
