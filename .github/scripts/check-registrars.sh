#!/usr/bin/env bash
# Fails if R8 stripped a registrar constructor that ML Kit calls by reflection: the app would crash at launch.
set -euo pipefail

apk="$1"
tools="$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"

registrars="$("$tools/aapt2" dump xmltree --file AndroidManifest.xml "$apk" |
  sed -n 's/.*"com\.google\.firebase\.components:\([^"]*\)".*/\1/p' | sort -u)"
[ -n "$registrars" ] || { echo "::error::No ML Kit registrars in the manifest of $apk"; exit 1; }

constructible="$("$tools/dexdump" "$apk" | awk -F "'" '
  /Class descriptor/ { class = substr($2, 2, length($2) - 2); gsub("/", ".", class) }
  /^ +name +:/ { method = $2 }
  /^ +type +:/ && method == "<init>" && $2 == "()V" { print class }')"

status=0
for registrar in $registrars; do
  if grep -qxF "$registrar" <<< "$constructible"; then
    echo "ok: $registrar"
  else
    echo "::error::$registrar has no constructor in $apk. See core/barcode/consumer-rules.pro."
    status=1
  fi
done
exit "$status"
