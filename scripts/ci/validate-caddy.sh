#!/usr/bin/env bash
# Valida el proxy (producción + fragmento de staging) con la imagen de Caddy que declara
# docker-compose.infra.yml, sin tocar el servidor. Los valores son de relleno.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../.."

image="$(sed -n 's/^[[:space:]]*image:[[:space:]]*\(caddy:[^[:space:]]*\).*/\1/p' docker/docker-compose.infra.yml)"
[[ -n "$image" ]] || { echo "ERROR: no se encontró la imagen de Caddy en docker-compose.infra.yml" >&2; exit 1; }

conf_d="$(mktemp -d)"
cp docker/caddy/conf.d/staging.caddy.template "$conf_d/staging.caddy"
chmod 755 "$conf_d"

# Hash bcrypt de una contraseña de ejemplo: basic_auth exige uno bien formado.
hash='$2a$14$Zkx19XLiW6VYouLHR5NmfOFU0z2GTNmpkT/5qqR7hx4IjWJPDhjvG'

docker run --rm \
  -e ACME_EMAIL=ci@example.com \
  -e APP_DOMAIN=app.example.com -e API_DOMAIN=api.example.com \
  -e ADMIN_DOMAIN=admin.example.com -e LOGS_DOMAIN=logs.example.com \
  -e DOZZLE_ADMIN_USER=ci -e DOZZLE_ADMIN_PASSWORD_HASH="$hash" \
  -e STAGING_APP_DOMAIN=staging-app.example.com -e STAGING_API_DOMAIN=staging-api.example.com \
  -e STAGING_ADMIN_DOMAIN=staging-admin.example.com \
  -e STAGING_BASIC_AUTH_USER=qa -e STAGING_BASIC_AUTH_HASH="$hash" \
  -v "$PWD/docker/caddy/Caddyfile.cloud:/etc/caddy/Caddyfile:ro" \
  -v "$conf_d:/etc/caddy/conf.d:ro" \
  "$image" caddy validate --config /etc/caddy/Caddyfile
