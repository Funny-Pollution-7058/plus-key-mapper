#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${sdk:?Set ANDROID_HOME to your Android SDK directory}"
platform="$sdk/platforms/android-36/android.jar"
tools="${ANDROID_BUILD_TOOLS_DIR:-$sdk/build-tools/36.0.0}"
if [[ ! -f "$platform" || ! -x "$tools/aapt2" || ! -x "$tools/d8" ]]; then
  echo "Install Android SDK Platform 36 and Build-Tools 36.0.0." >&2
  exit 1
fi

source=app/src/main
output=build
mkdir -p "$output"
temp="$(mktemp -d "$output/.apk-build.XXXXXX")"
trap 'rm -rf "$temp"' EXIT
mkdir -p "$temp/generated" "$temp/classes" "$temp/dex"

"$tools/aapt2" compile --dir "$source/res" -o "$temp/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest "$source/AndroidManifest.xml" \
  --java "$temp/generated" -o "$temp/unsigned.apk" "$temp/resources.zip"
javac --release 8 -cp "$platform" -d "$temp/classes" \
  "$source"/java/local/pluskey/mapper/*.java "$temp/generated/local/pluskey/mapper/R.java"
"$tools/d8" --lib "$platform" --min-api 34 --output "$temp/dex" \
  "$temp"/classes/local/pluskey/mapper/*.class
zip -q -j "$temp/unsigned.apk" "$temp/dex/classes.dex"
"$tools/zipalign" -f 4 "$temp/unsigned.apk" "$temp/aligned.apk"
mv "$temp/aligned.apk" "$output/Plus-Key-Mapper-unsigned.apk"
printf '%s\n' "$output/Plus-Key-Mapper-unsigned.apk"
