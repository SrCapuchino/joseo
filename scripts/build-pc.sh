#!/usr/bin/env bash
# Joseo: crea el instalador de Windows (.msi) y lo deja en builds/.
#
#   bash scripts/build-apk.sh
#   bash scripts/build-pc.sh
#
# Usa el mismo número de versión que el último APK, para que móvil y PC sean siempre la misma versión.
# No pasa por ProGuard: ocupa más, pero el programa instalado es exactamente el que se ha probado.
set -euo pipefail
cd "$(dirname "$0")/.."
read -r BUILD _ < builds/ultimo.txt
# libmpv es lo que reproduce. Se comprueba contra la huella que SimpMusic deja fijada en su código.
DLL=mpv-natives/windows-x64/libmpv-2.dll
if [ ! -f "$DLL" ]; then
  HUELLA=$(sed -n 's/.*"windows-x64" to "\([0-9a-f]\{64\}\)".*/\1/p' composeApp/build.gradle.kts)
  TMP=$(mktemp -d)
  trap 'rm -rf "$TMP"' EXIT
  curl -fL --retry 3 -o "$TMP/mpv.tar.gz" https://github.com/maxrave-dev/simpmusic-files/releases/download/abc/mpv-natives-windows-x64.tar.gz
  echo "$HUELLA  $TMP/mpv.tar.gz" | sha256sum -c - >/dev/null || { echo "libmpv no coincide con su huella."; exit 1; }
  mkdir -p mpv-natives
  tar -xzf "$TMP/mpv.tar.gz" -C mpv-natives windows-x64/libmpv-2.dll
fi
./gradlew --console=plain --priority=low --max-workers=4 \
  -Dorg.gradle.jvmargs="-Xmx4g -XX:+UseParallelGC -Dfile.encoding=UTF-8" \
  -Pkotlin.compiler.execution.strategy=in-process \
  -PjoseoBuild="$BUILD" \
  :desktopApp:packageMsi "$@"
OUT="builds/joseo-$(sed -n 's/^version-name = "\(.*\)"/\1/p' gradle/libs.versions.toml)-$BUILD.msi"
cp "$(ls -t desktopApp/build/compose/binaries/main/msi/*.msi | head -1)" "$OUT"
printf '%s %s\n' "$BUILD" "$OUT" > builds/ultimo-pc.txt
echo "Instalador listo: $OUT (build $BUILD)"
