#!/usr/bin/env bash
# بوابة اللقطات: تشغيل الفحص أو اعتماد اللقطات الحالية كمرجع.
#   bash scripts/visual.sh run      — يشغّل البوابة ويقارن بالمراجع المعتمدة
#   bash scripts/visual.sh approve  — يعتمد اللقطات الحالية (بعد ما تشوفها بعينك)
set -euo pipefail
HERE="$(cd "$(dirname "$0")/.." && pwd)"
export JAVA_HOME="$(ls -d "$HOME"/opt/jdk-17* | head -1)"
export ANDROID_HOME="$HOME/android-sdk"
export PATH="$JAVA_HOME/bin:$PATH"
GRADLE="$HOME/opt/gradle-8.7/bin/gradle"
[ -x "$GRADLE" ] || GRADLE=gradle
CUR=/tmp/visual/current
RES="$HERE/app/src/test/resources/visual"
mkdir -p "$CUR" "$RES"

case "${1:-run}" in
  approve)
    cp -v "$CUR"/*.png "$RES"/
    echo "اتعمدت $(ls "$CUR"/*.png | wc -l) لقطة في $RES"
    ;;
  run)
    cd "$HERE"
    # كل كلاس في JVM لوحده (اختبارات المصحف بتاكل ذاكرة)
    "$GRADLE" --no-daemon testDebugUnitTest \
      --tests com.store.iman.GateMushafTest --tests com.store.iman.GateScreensTest
    ;;
  *)
    echo "usage: bash scripts/visual.sh [run|approve]" >&2
    exit 2
    ;;
esac
