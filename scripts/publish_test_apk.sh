#!/usr/bin/env bash
set -euo pipefail

OUT_DIR="${1:-$HOME/srv/giggle-hollow}"

# Source signing env
if [[ ! -f "$HOME/.config/kids-stories/signing.env" ]]; then
    echo "Error: ~/.config/kids-stories/signing.env not found" >&2
    exit 1
fi
source "$HOME/.config/kids-stories/signing.env"

export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64

COUNT=$(git -C "$(dirname "$0")/.." rev-list --count HEAD)
VERSION_NAME="0.1.${COUNT}"
BUILD_DATE=$(date -u '+%Y-%m-%d %H:%M UTC')

echo "Building release APK: versionCode=${COUNT}, versionName=${VERSION_NAME}"

export ANDROID_VERSION_CODE="$COUNT"
export ANDROID_VERSION_NAME="$VERSION_NAME"

./gradlew --no-daemon --max-workers=3 \
    -Dorg.gradle.jvmargs=-Xmx3g \
    :app:assembleRelease

# Find the newest build-tools directory
BT_DIR=$(ls -d "$ANDROID_HOME/build-tools/"* | sort -V | tail -1)
APK_PATH="$BT_DIR/apksigner"

# Verify the APK
APK_FILE=$(find app/build/outputs/apk/release -name '*.apk' | head -1)
"$APK_PATH" verify --print-certs "$APK_FILE"

# Check it is NOT signed with the debug certificate
if "$APK_PATH" verify --print-certs "$APK_FILE" 2>&1 | grep -q "CN=Android Debug"; then
    echo "Error: APK was signed with the Android Debug certificate" >&2
    exit 1
fi

echo "Verification passed."

# Copy APKs
mkdir -p "$OUT_DIR/apk"
cp "$APK_FILE" "$OUT_DIR/giggle-hollow.apk"
cp "$APK_FILE" "$OUT_DIR/apk/giggle-hollow-${VERSION_NAME}.apk"

# Write index.html
cat > "$OUT_DIR/index.html" <<EOF
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Giggle Hollow (test build)</title>
<style>
body{background:#FFF5DF;color:#3B2A1A;font-family:sans-serif;
     margin:2rem;padding:1rem;text-align:center}
h1{margin-bottom:.3rem}
.btn{display:inline-block;margin:1.5rem 0;padding:.8rem 2rem;
     background:#3B2A1A;color:#FFF5DF;border-radius:.5rem;
     text-decoration:none;font-size:1.2rem}
ol{text-align:left;max-width:28rem;margin:1.5rem auto;line-height:1.8}
small{color:#665544;margin-top:1.5rem;display:block}
a{color:#3B2A1A}
</style>
</head>
<body>
<h1>Giggle Hollow</h1>
<p>test build · v${VERSION_NAME} · ${BUILD_DATE}</p>
<a class="btn" href="giggle-hollow.apk">Install on this tablet</a>
<ol>
  <li>Tap the button and open the download.</li>
  <li>If Android asks, allow this browser to install unknown apps
      (only once), then go back.</li>
  <li>Tap Install, then Open.</li>
</ol>
<small>For grown-ups at a computer:<br>
<code>adb install -r giggle-hollow.apk</code></small>
<br>
<a href="player.html">Try the browser version</a>
</body>
</html>
EOF

echo "Install page: http://10.131.1.40:8790/"
