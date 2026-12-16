#!/usr/bin/env bash
# Regenerates all art from prototype/src/art.js: SVGs, ArtGeometry.kt, drawables, contact sheet.
# Needs Node 22, and `python3 -m pip install --user playwright pillow` (Chromium in ~/.cache/ms-playwright).
set -euo pipefail
cd "$(dirname "$0")/../.."
node tools/art_export/export_art.mjs
python3 tools/art_export/convert.py
python3 tools/art_export/contact_sheet.py
