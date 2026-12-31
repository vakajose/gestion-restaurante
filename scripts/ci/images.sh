#!/usr/bin/env bash
# Imágenes del pipeline (TASK-1123). Cada imagen se identifica por el contenido de su
# carpeta (`src-<hash del árbol git>`): si ya existe y sigue limpia, no se reconstruye.
#
#   images.sh plan                 qué componentes hay que probar y construir
#   images.sh retag <src> <dst..>  añade etiquetas sin reconstruir (mismo digest)
#   images.sh promote <vX.Y.Z>     publica como versión el rc verificado en staging
#
# Requiere REGISTRY_PREFIX (ghcr.io/<dueño>). `retag` acepta ONLY=<componente>.
set -euo pipefail

# clave|carpeta|imagen
COMPONENTS=(
  "backend|backend|gestion-restaurante-backend"
  "erp|frontend|gestion-restaurante-erp"
  "backoffice|backoffice-frontend|gestion-restaurante-backoffice"
)

# Lo que debe ser idéntico entre el rc probado y la versión que se publica.
DEPLOY_PATHS=(backend frontend backoffice-frontend docker ':(exclude,glob)docker/**/*.md')

die() { echo "ERROR: $*" >&2; exit 1; }
emit() { echo "$1" >> "${GITHUB_OUTPUT:-/dev/stdout}"; }
ref() { printf '%s/%s:%s' "${REGISTRY_PREFIX:?}" "$1" "$2"; }
exists() { docker buildx imagetools inspect "$1" > /dev/null 2>&1; }
digest() { docker buildx imagetools inspect "$1" --format '{{.Manifest.Digest}}'; }

scan() {
  trivy image --image-src remote --platform linux/arm64 --scanners vuln \
    --severity CRITICAL,HIGH --ignore-unfixed --ignorefile .trivyignore --exit-code 1 "$1"
}

retag_image() { # <imagen> <origen> <destino>...
  local image="$1" source tag
  source="$(ref "$image" "$2")"
  shift 2
  local args=()
  for tag in "$@"; do args+=(-t "$(ref "$image" "$tag")"); done
  docker buildx imagetools create "${args[@]}" "$source"
  for tag in "$@"; do
    [[ "$(digest "$(ref "$image" "$tag")")" == "$(digest "$source")" ]] \
      || die "$(ref "$image" "$tag") no conserva el digest de $source"
  done
}

cmd_plan() {
  local component key dir image src build matrix=""
  for component in "${COMPONENTS[@]}"; do
    IFS='|' read -r key dir image <<< "$component"
    src="src-$(git rev-parse "HEAD:$dir")"
    build=true
    if [[ "${FORCE_REBUILD:-false}" != true ]] && exists "$(ref "$image" "$src")" && scan "$(ref "$image" "$src")"; then
      build=false
    fi
    echo "${key}: $([[ $build == true ]] && echo "se prueba y construye" || echo "se reutiliza $src")"
    emit "${key}_build=${build}"
    matrix+="${matrix:+,}{\"component\":\"${key}\",\"context\":\"${dir}\",\"image\":\"${image}\",\"build\":${build},\"src\":\"${src}\"}"
  done
  emit "matrix={\"include\":[${matrix}]}"
}

cmd_retag() { # <origen> <destino>...
  local component key dir image
  [[ $# -ge 2 ]] || die "uso: images.sh retag <origen> <destino>..."
  for component in "${COMPONENTS[@]}"; do
    IFS='|' read -r key dir image <<< "$component"
    [[ -z "${ONLY:-}" || "$ONLY" == "$key" ]] || continue
    retag_image "$image" "$@"
  done
}

all_exist() { # <etiqueta>
  local component key dir image
  for component in "${COMPONENTS[@]}"; do
    IFS='|' read -r key dir image <<< "$component"
    exists "$(ref "$image" "$1")" || return 1
  done
}

cmd_promote() { # <vX.Y.Z>
  local version="${1:-}" rc selected="" reasons="" component key dir image vulnerable=""
  [[ "$version" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "la versión debe tener el formato vX.Y.Z: '$version'"

  for rc in $(git tag --list "${version}-rc.*" "${version}-staging.*" | sort -rV); do
    if ! git diff --quiet "$rc" HEAD -- "${DEPLOY_PATHS[@]}"; then
      reasons+=$'\n'"  - $rc: el código o docker/ difieren de $version"
    elif ! all_exist "verified-$rc"; then
      reasons+=$'\n'"  - $rc: no superó el despliegue a staging (falta verified-$rc)"
    else
      selected="$rc"
      break
    fi
  done
  [[ -n "$selected" ]] || die "no hay un rc verificado en staging con el mismo código que $version. Saca un rc nuevo y espera a que staging quede en verde.${reasons}"
  echo "Promoviendo $selected como $version"

  # Se revisan las tres antes de mover ninguna etiqueta.
  for component in "${COMPONENTS[@]}"; do
    IFS='|' read -r key dir image <<< "$component"
    scan "$(ref "$image" "verified-$selected")" || vulnerable+=" $key"
  done
  [[ -z "$vulnerable" ]] || die "vulnerabilidades nuevas en:${vulnerable}. Saca un rc nuevo para reconstruirlas."

  for component in "${COMPONENTS[@]}"; do
    IFS='|' read -r key dir image <<< "$component"
    retag_image "$image" "verified-$selected" "$version" latest
    echo "- \`$(ref "$image" "$version")\` = $selected @ \`$(digest "$(ref "$image" "$version")")\`" >> "${GITHUB_STEP_SUMMARY:-/dev/stdout}"
  done
  emit "rc=$selected"
}

case "${1:-}" in
  plan) cmd_plan ;;
  retag) shift; cmd_retag "$@" ;;
  promote) shift; cmd_promote "$@" ;;
  *) die "uso: images.sh plan | retag <origen> <destino>... | promote <vX.Y.Z>" ;;
esac
