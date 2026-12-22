#!/usr/bin/env bash
# Renders the Play Store icon, feature graphic and phone screenshots into the fastlane metadata.
# Needs Google Chrome and ImageMagick, and the screen renders of ./gradlew testDebugUnitTest.
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
here="$root/docs/play-store"
out="$root/fastlane/metadata/android/en-US/images"
chrome="${CHROME:-google-chrome}"
shot_count=6

for screen in scanner-live result-wifi-dark result-link create-qr-wifi-dark create-barcode history-list; do
  [ -f "$root/build/screenshots/$screen.png" ] || {
    echo "Missing build/screenshots/$screen.png: run ./gradlew testDebugUnitTest first." >&2
    exit 1
  }
done

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

render() {
  local url="$1" width="$2" height="$3" target="$4"
  "$chrome" --headless=new --disable-gpu --hide-scrollbars --allow-file-access-from-files \
    --force-device-scale-factor=1 --virtual-time-budget=5000 --window-size="$width,$height" \
    --screenshot="$tmp/render.png" "$url" > /dev/null 2>&1
  magick "$tmp/render.png" -crop "${width}x${height}+0+0" +repage -alpha off -strip "PNG24:$target"
}

mkdir -p "$out/phoneScreenshots"
rm -f "$out"/phoneScreenshots/*.png

# Play masks the icon itself, so it gets the square without rounded corners.
sed 's/ clip-path="url(#mask)"//; s/width="256" height="256"/width="512" height="512"/' \
  "$root/docs/icon.svg" > "$tmp/icon.svg"
render "file://$tmp/icon.svg" 512 512 "$out/icon.png"

render "file://$here/artwork.html?view=feature" 1024 500 "$out/featureGraphic.png"

for ((i = 0; i < shot_count; i++)); do
  render "file://$here/artwork.html?shot=$i" 1080 1920 "$out/phoneScreenshots/$((i + 1)).png"
done

echo "Wrote the artwork to ${out#"$root"/}"
