#!/usr/bin/env bash
# Joseo: compila el APK release (arm64) y lo copia a builds/.
# Uso: bash scripts/build-apk.sh
# Un solo proceso, 4 hilos y prioridad baja, para poder usar el PC mientras compila.
# Cada compilación lleva como versionCode el minuto en que se hizo: así la app sabe cuál es más nueva.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f local.properties ] || printf 'sdk.dir=%s\n' "$(cygpath -m "$LOCALAPPDATA/Android/Sdk")" > local.properties
BUILD=$(( $(date +%s) / 60 ))
./gradlew --console=plain --priority=low --max-workers=4 \
  -Dorg.gradle.jvmargs="-Xmx4g -XX:+UseParallelGC -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  -PjoseoBuild="$BUILD" \
  :androidApp:assembleRelease "$@"
mkdir -p builds
OUT="builds/joseo-$(sed -n 's/^version-name = "\(.*\)"/\1/p' gradle/libs.versions.toml)-$(date +%Y%m%d-%H%M).apk"
cp androidApp/build/outputs/apk/release/androidApp-arm64-v8a-release.apk "$OUT"
printf '%s %s\n' "$BUILD" "$OUT" > builds/ultimo.txt
echo "APK listo: $OUT (build $BUILD)"
