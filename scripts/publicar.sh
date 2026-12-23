#!/usr/bin/env bash
# Joseo: publica en GitHub el último APK compilado. La app lo ofrece a todos al abrirse.
#
#   bash scripts/build-apk.sh
#   bash scripts/publicar.sh notas.txt     notas.txt: qué cambia, en pocas líneas
#
# Sube también el código de ese APK (la GPLv3 lo pide): `main` y, en la rama `core`, el submódulo.
set -euo pipefail
cd "$(dirname "$0")/.."
REPO=SrCapuchino/joseo
NOTAS=${1:?Falta el archivo con las notas de la versión}
[ -s "$NOTAS" ] || { echo "El archivo de notas está vacío: $NOTAS"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Hay cambios sin guardar en git."; exit 1; }
[ "$(git branch --show-current)" = main ] || { echo "Solo se publica desde main."; exit 1; }
read -r BUILD APK < builds/ultimo.txt
[ "$(git log -1 --format=%ct)" -le "$(( (BUILD + 1) * 60 ))" ] || { echo "El APK es anterior al último commit: compila antes."; exit 1; }
# Con otra firma, Android rechazaría la actualización en todos los móviles.
FIRMA=8426e6c8
SIGNER=$(ls -d "$(cygpath "$LOCALAPPDATA")"/Android/Sdk/build-tools/*/lib/apksigner.jar | sort -V | tail -1)
CERT=$(java -jar "$(cygpath -m "$SIGNER")" verify --print-certs "$APK")
grep -qi "SHA-256 digest: $FIRMA" <<< "$CERT" || { echo "El APK no lleva la firma de Joseo."; exit 1; }
URL="https://github.com/$REPO.git"
git -C core push "$URL" musiquita:core
git push "$URL" main:main
VERSION=$(sed -n 's/^version-name = "\(.*\)"/\1/p' gradle/libs.versions.toml)
gh release create "b$BUILD" "$APK" --repo "$REPO" --target main --latest --title "Joseo $VERSION ($(date +%d/%m/%Y))" --notes-file "$NOTAS"
