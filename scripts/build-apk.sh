#!/usr/bin/env bash
# Musiquita: compila el APK release (arm64) y lo copia a builds/.
# Uso: bash scripts/build-apk.sh
# Un solo proceso, 4 hilos y prioridad baja, para poder usar el PC mientras compila.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f local.properties ] || printf 'sdk.dir=%s\n' "$(cygpath -m "$LOCALAPPDATA/Android/Sdk")" > local.properties
./gradlew --console=plain --priority=low --max-workers=4 \
  -Dorg.gradle.jvmargs="-Xmx4g -XX:+UseParallelGC -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  :androidApp:assembleRelease "$@"
mkdir -p builds
OUT="builds/musiquita-$(sed -n 's/^version-name = "\(.*\)"/\1/p' gradle/libs.versions.toml)-$(date +%Y%m%d-%H%M).apk"
cp androidApp/build/outputs/apk/release/androidApp-arm64-v8a-release.apk "$OUT"
echo "APK listo: $OUT"
