#!/usr/bin/env bash
# Joseo: trae las novedades de SimpMusic sin tocar lo nuestro hasta que se haya probado.
#
#   bash scripts/actualizar-simpmusic.sh ver        qué hay de nuevo (no cambia nada)
#   bash scripts/actualizar-simpmusic.sh            su última versión publicada
#   bash scripts/actualizar-simpmusic.sh dev        lo último que tengan, aunque esté a medias
#   bash scripts/actualizar-simpmusic.sh seguir     tras resolver los conflictos a mano
#
# Trabaja en una rama aparte (actualizar-…). `main` no se mueve: cuando el APK de esa rama vaya
# bien, `git switch main && git merge --ff-only <rama>`. Para tirarlo todo: `git merge --abort`,
# `git switch main`, `git submodule update core` y borrar la rama.
set -euo pipefail
cd "$(dirname "$0")/.."
RES=composeApp/src/commonMain/composeResources
# Recuerda cómo se resolvió cada conflicto, para no repetirlo en la siguiente actualización.
git config rerere.enabled true
git -C core config rerere.enabled true

terminar() {
  if [ -n "$(git -C core diff --name-only --diff-filter=U)" ]; then
    echo; echo "Conflictos en core/ (resuélvelos, 'git -C core add' y vuelve con 'seguir'):"
    git -C core diff --name-only --diff-filter=U; exit 1
  fi
  if git -C core rev-parse -q --verify MERGE_HEAD >/dev/null; then git -C core commit --no-edit; fi
  git add core
  if [ -n "$(git diff --name-only --diff-filter=U)" ]; then
    echo; echo "Conflictos (resuélvelos, 'git add' y vuelve con 'seguir'):"
    git diff --name-only --diff-filter=U; exit 1
  fi
  # Su strings.xml puede traer textos nuevos con su nombre.
  python scripts/marca.py
  git add "$RES"
  if git rev-parse -q --verify MERGE_HEAD >/dev/null; then git commit --no-edit; fi
  echo; echo "Fusionado en la rama $(git branch --show-current)."
  echo "Ahora: pruebas (./gradlew :composeApp:jvmTest), bash scripts/build-apk.sh y probarlo en el móvil."
}

if [ "${1:-}" = seguir ]; then terminar; exit; fi

git fetch -q upstream dev 'refs/tags/v*:refs/tags/v*'
if [ "${1:-}" = dev ]; then
  DESTINO=upstream/dev NOMBRE=dev-$(date +%Y%m%d)
else
  NOMBRE=$(git tag -l 'v[0-9]*' --sort=-v:refname | grep -E '^v[0-9.]+$' | head -1) DESTINO=$NOMBRE
fi

# Partimos de su rama dev, que suele ir por delante de sus versiones: una versión anterior a
# nuestro último punto en común no trae nada, aunque git le cuente cambios propios.
BASE=$(git merge-base main upstream/dev)
AL_DIA=no
if [ "$(git log -1 --format=%ct "$DESTINO")" -le "$(git log -1 --format=%ct "$BASE")" ]; then AL_DIA=si; fi

if [ "${1:-}" = ver ]; then
  echo "Última versión publicada: $NOMBRE ($([ $AL_DIA = si ] && echo 'ya la tenemos' || echo 'NUEVA'))"
  echo "En desarrollo: $(git rev-list --count --no-merges main..upstream/dev) cambios que no tenemos"
  git log --no-merges --format='  %ad  %s' --date=short main..upstream/dev | head -40
  exit
fi

if [ $AL_DIA = si ]; then echo "Ya tenemos todo lo de $NOMBRE."; exit; fi
if [ -n "$(git status --porcelain --ignore-submodules=untracked)" ]; then
  echo "Hay cambios sin guardar: haz commit antes de actualizar."; exit 1
fi

git switch -c "actualizar-$NOMBRE" main
git merge --no-commit --no-ff "$DESTINO" || true

# Los textos: los suyos, y marca.py les pone lo nuestro.
for f in $(git ls-tree -r --name-only "$DESTINO" "$RES" | grep '/strings\.xml$'); do
  git checkout -q "$DESTINO" -- "$f"
done
# Logo e iconos: siempre los nuestros.
for f in $(git diff --name-only --diff-filter=U | grep -E '\.(png|webp|ico|icns)$|/mono(chrome)?\.xml$|/ic_launcher|app_icon_colors\.xml$' || true); do
  if git cat-file -e "main:$f" 2>/dev/null; then git checkout -q main -- "$f"; else git rm -q --cached "$f"; rm -f "$f"; fi
done

# core va aparte: su versión se fusiona con nuestra rama.
CORE=$(git ls-tree "$DESTINO" core | awk '{print $3}')
git -C core fetch -q origin "$CORE"
git -C core switch -q musiquita
git -C core merge --no-edit "$CORE" || true
terminar
