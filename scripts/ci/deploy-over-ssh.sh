#!/usr/bin/env bash
# Envía un despliegue a la VM desde el runner (TASK-1123).
#
#   deploy-over-ssh.sh <staging|prod> <raíz del checkout cuyo docker/ se copia>
#
# Requiere SSH_PRIVATE_KEY, KNOWN_HOSTS, VM1_HOST, VM1_USER, GHCR_USER, GHCR_TOKEN,
# TARGET_TAG y TARGET_COMMIT.
set -euo pipefail

die() { echo "ERROR: $*" >&2; exit 1; }

environment="${1:-}"
source_root="${2:-.}"
remote_script="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/remote-deploy.sh"

case "$environment" in
  # Staging no toca la configuración del proxy ni el compose de producción.
  staging) sync=(docker/docker-compose.staging.yml docker/caddy/conf.d/staging.caddy.template) ;;
  prod) sync=(docker) ;;
  *) die "entorno desconocido '$environment' (staging|prod)" ;;
esac

[[ -n "${KNOWN_HOSTS:-}" ]] || die "falta el secreto OCI_VM1_KNOWN_HOSTS del entorno: sin él no se puede verificar el servidor."
: "${SSH_PRIVATE_KEY:?}" "${VM1_HOST:?}" "${VM1_USER:?}" "${GHCR_USER:?}" "${GHCR_TOKEN:?}"
# Ambos valores terminan en una orden remota.
[[ "${TARGET_TAG:-}" =~ ^[A-Za-z0-9_][A-Za-z0-9._-]*$ ]] || die "etiqueta de imagen no válida: '${TARGET_TAG:-}'"
[[ "${TARGET_COMMIT:-}" =~ ^[A-Za-z0-9]+$ ]] || die "commit no válido: '${TARGET_COMMIT:-}'"
[[ "$GHCR_USER" =~ ^[]A-Za-z0-9._[-]+$ ]] || die "usuario de GHCR no válido"

keys="$(mktemp -d)"
trap 'rm -f "$keys/id" "$keys/known_hosts"; rmdir "$keys"' EXIT
(umask 077 && printf '%s\n' "$SSH_PRIVATE_KEY" > "$keys/id")
printf '%s\n' "$KNOWN_HOSTS" > "$keys/known_hosts"

remote() {
  ssh -i "$keys/id" -o StrictHostKeyChecking=yes -o "UserKnownHostsFile=$keys/known_hosts" "${VM1_USER}@${VM1_HOST}" "$@"
}

tar -C "$source_root" -czf - --exclude='docker/.env' --exclude='docker/caddy/conf.d/*.caddy' "${sync[@]}" \
  | remote "tar -xzf - -C /opt/gestion-restaurante"
printf '%s' "$GHCR_TOKEN" | remote "docker login ghcr.io -u '$GHCR_USER' --password-stdin"

status=0
remote "cd /opt/gestion-restaurante && APP_TAG='$TARGET_TAG' APP_COMMIT='$TARGET_COMMIT' bash -s -- $environment" \
  < "$remote_script" || status=$?
remote "docker logout ghcr.io" < /dev/null
exit "$status"
