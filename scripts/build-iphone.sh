#!/usr/bin/env bash
# Joseo: compila la app de iPhone en un Mac de GitHub (gratis en repos públicos) y deja el IPA en builds/.
# Uso: bash scripts/build-iphone.sh      (compila lo que haya en main ya publicado; tarda como una hora)
# El IPA va sin firmar: cada uno lo firma al instalarlo con AltStore, Sideloadly o similar.
# Necesita GitHub Actions encendido en el repo, y solo este flujo: los demás son de SimpMusic y se
# lanzarían con cada subida.
set -euo pipefail
cd "$(dirname "$0")/.."
REPO=SrCapuchino/joseo
FLUJO=joseo-iphone.yml
BUILD="${1:-$(( $(date +%s) / 60 ))}"
OTROS=$(gh api "repos/$REPO/actions/workflows" --jq '.workflows[] | select(.state=="active" and (.path | endswith("'"$FLUJO"'") | not)) | .path')
[ -z "$OTROS" ] || { echo "Apaga antes estos flujos: $OTROS"; exit 1; }
gh workflow run "$FLUJO" --repo "$REPO" --ref main -f build="$BUILD"
sleep 8
ID=$(gh run list --repo "$REPO" --workflow "$FLUJO" --limit 1 --json databaseId --jq '.[0].databaseId')
echo "Compilando: https://github.com/$REPO/actions/runs/$ID"
gh run watch "$ID" --repo "$REPO" --exit-status --interval 60 > /dev/null
mkdir -p builds
gh run download "$ID" --repo "$REPO" --name ios-ipa --dir builds
ls -la builds/*iphone.ipa
