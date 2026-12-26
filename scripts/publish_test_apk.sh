#!/usr/bin/env bash
# Build a release-signed Giggle Hollow test APK and publish it with a one-button install page.
# Usage: scripts/publish_test_apk.sh [OUT_DIR]   (default ~/srv/giggle-hollow, served on the LAN by giggle-hollow-lan.service)
# Signing values come from ~/.config/kids-stories/signing.env (KS_KEYSTORE, KS_KEYSTORE_PASSWORD, KS_KEY_ALIAS,
# KS_KEY_PASSWORD); they are never printed. The versionCode is the commit count, so every new build installs over the last.
set -euo pipefail

OUT_DIR="${1:-$HOME/srv/giggle-hollow}"
mkdir -p "$OUT_DIR/apk"
OUT_DIR="$(cd "$OUT_DIR" && pwd)"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

ENV_FILE="$HOME/.config/kids-stories/signing.env"
if [[ ! -f "$ENV_FILE" ]]; then
    echo "Error: $ENV_FILE not found (it holds the test keystore settings)" >&2
    exit 1
fi
# shellcheck disable=SC1090
source "$ENV_FILE"

export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"

COUNT="$(git rev-list --count HEAD)"
VERSION_NAME="1.0.${COUNT}" # has kit 0.2: stories that need it say min_app_version 1.0.1 (the store builds 0.2.0 and 1.0.0 lack it)
BUILD_DATE="$(date '+%Y-%m-%d %H:%M %Z')"
export ANDROID_VERSION_CODE="$COUNT"
export ANDROID_VERSION_NAME="$VERSION_NAME"

echo "Building release APK: versionCode=${COUNT}, versionName=${VERSION_NAME}"
# Clean build: files removed from the source (such as a family story) can stay in old build output and be packed again.
rm -rf app/build shared/build
./gradlew --no-daemon --max-workers=3 -Dorg.gradle.jvmargs=-Xmx3g :app:assembleRelease

APK_FILE="app/build/outputs/apk/release/app-release.apk"
[[ -f "$APK_FILE" ]] || { echo "Error: no signed $APK_FILE (is the signing env complete?)" >&2; exit 1; }

BT_DIR="$(ls -d "$ANDROID_HOME/build-tools/"* | sort -V | tail -1)"
CERTS="$("$BT_DIR/apksigner" verify --print-certs "$APK_FILE")"
if grep -q "CN=Android Debug" <<<"$CERTS"; then
    echo "Error: the APK is signed with the Android debug certificate" >&2
    exit 1
fi
echo "Signature verified."
python3 -I tools/check_private_names.py "$APK_FILE"

cp "$APK_FILE" "$OUT_DIR/giggle-hollow.apk"
cp "$APK_FILE" "$OUT_DIR/apk/giggle-hollow-${VERSION_NAME}.apk"
if [[ -f prototype/dist/player.html ]]; then
    cp prototype/dist/player.html "$OUT_DIR/player.html"
    # Copy narration clips next to player.html so the prototype can play them.
    VOICE_SRC="shared/src/commonMain/composeResources/files/voice"
    if [[ -d "$VOICE_SRC" ]]; then
        mkdir -p "$OUT_DIR/voice"
        cp -r "$VOICE_SRC/common" "$OUT_DIR/voice/" 2>/dev/null || true
        for story_dir in "$VOICE_SRC"/*/; do
            [[ -d "$story_dir" ]] && cp -r "$story_dir" "$OUT_DIR/voice/" 2>/dev/null || true
        done
        cp "$VOICE_SRC/manifest.json" "$OUT_DIR/voice/" 2>/dev/null || true
    fi
fi
sed -e "s|{{VERSION}}|v${VERSION_NAME}|g" -e "s|{{BUILD_DATE}}|${BUILD_DATE}|g" \
    scripts/lan/index.html.template > "$OUT_DIR/index.html"

echo "Install page: http://$(hostname -I | cut -d" " -f1):8790/"
