#!/usr/bin/env bash
# Build the «إيمان / أمّتي» APK locally.
# Usage: bash build.sh [debug|release]   (default: debug)
set -euo pipefail
VARIANT="${1:-debug}"
HERE="$(cd "$(dirname "$0")" && pwd)"
export JAVA_HOME="$(ls -d "$HOME"/opt/jdk-17* | head -1)"
export ANDROID_HOME="$HOME/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
GRADLE="$HOME/opt/gradle-8.7/bin/gradle"
[ -x "$GRADLE" ] || GRADLE="gradle"
cd "$HERE"
"$GRADLE" --no-daemon "assemble${VARIANT^}"
APK="$HERE/app/build/outputs/apk/$VARIANT/app-$VARIANT.apk"
mkdir -p "$HERE/dist"
cp "$APK" "$HERE/dist/iman-$VARIANT.apk"
echo "APK: $HERE/dist/iman-$VARIANT.apk"
sha256sum "$HERE/dist/iman-$VARIANT.apk"
