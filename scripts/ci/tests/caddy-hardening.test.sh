#!/usr/bin/env bash
# Comportamiento del proxy Caddy (TASK-1145): levanta las configuraciones reales
# (nube + fragmento de staging, y testing-local) con upstreams simulados y comprueba
# qué responde cada dominio y ruta. No toca ningún servidor.
# Requiere Docker y curl. Uso: ./scripts/ci/tests/caddy-hardening.test.sh
# CADDY_IMAGE permite probar otra versión; por defecto, la de docker-compose.infra.yml.
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)"
IMAGE="${CADDY_IMAGE:-$(sed -n 's/^[[:space:]]*image:[[:space:]]*\(caddy:[^[:space:]]*\).*/\1/p' "$ROOT/docker/docker-compose.infra.yml")}"
[[ -n "$IMAGE" ]] || { echo "ERROR: no se encontró la imagen de Caddy en docker-compose.infra.yml" >&2; exit 1; }

PREFIX="caddy-hardening-test-$$"
NETWORK="$PREFIX"
PROXY="$PREFIX-proxy"
UPSTREAMS=(backend erp-frontend backoffice-frontend dozzle
  backend-staging erp-frontend-staging backoffice-frontend-staging)
# Usuario y contraseña de ejemplo para los sitios con basic_auth.
LOGIN="ci:ci-example"
PASSED=0
FAILED=0

cleanup() {
  docker rm -f "$PROXY" "${UPSTREAMS[@]/#/$PREFIX-}" >/dev/null 2>&1
  docker network rm "$NETWORK" >/dev/null 2>&1
}
trap cleanup EXIT

die() { echo "ERROR: $*" >&2; exit 1; }

docker network create "$NETWORK" >/dev/null || die "no se pudo crear la red de prueba"
# Cada upstream responde 200 con su nombre: así se ve a dónde llegó la petición.
for name in "${UPSTREAMS[@]}"; do
  docker run -d --name "$PREFIX-$name" --network "$NETWORK" --network-alias "$name" \
    "$IMAGE" caddy respond --listen :8080 --body "$name" >/dev/null || die "no arrancó el upstream $name"
done

hash="$(docker run --rm "$IMAGE" caddy hash-password --plaintext "${LOGIN#*:}")" || die "no se pudo generar el hash"

# start_proxy <puerto-contenedor> <argumentos de docker run...>
start_proxy() {
  local container_port="$1"; shift
  docker rm -f "$PROXY" >/dev/null 2>&1
  docker run -d --name "$PROXY" --network "$NETWORK" -p "127.0.0.1::$container_port" "$@" \
    "$IMAGE" caddy run --config /etc/caddy/Caddyfile >/dev/null || die "no arrancó Caddy"
  PORT="$(docker port "$PROXY" "$container_port/tcp" | head -n1)"
  PORT="${PORT##*:}"
}

# request <host> <ruta> [usuario:contraseña] -> "<código> <cuerpo>"
request() {
  local host="$1" path="$2" login="${3:-}" out
  local args=(-sk --path-as-is --max-time 10 --resolve "$host:$PORT:127.0.0.1" -w '\n%{http_code}')
  [[ -n "$login" ]] && args+=(-u "$login")
  out="$(curl "${args[@]}" "$SCHEME://$host:$PORT$path")"
  printf '%s %s' "${out##*$'\n'}" "${out%$'\n'*}"
}

wait_for() {
  local host="$1"
  curl -skf --retry 30 --retry-delay 1 --retry-all-errors --max-time 5 -o /dev/null \
    --resolve "$host:$PORT:127.0.0.1" "$SCHEME://$host:$PORT/api/ready" \
    || { docker logs "$PROXY" 2>&1 | tail -n 20 >&2; die "Caddy no respondió en $host"; }
}

# expect <host> <ruta> <esperado> [usuario:contraseña]
# <esperado>: código HTTP de una respuesta del propio proxy (301, 401, 404)
# o nombre del upstream que debe contestar 200.
expect() {
  local host="$1" path="$2" want="$3" login="${4:-}" got
  [[ "$want" =~ ^[0-9]+$ ]] && want="$want " || want="200 $want"
  got="$(request "$host" "$path" "$login")"
  if [[ "$got" == "$want" ]]; then
    PASSED=$((PASSED + 1))
  else
    FAILED=$((FAILED + 1))
    echo "FALLA: $host$path ${login:+(con credenciales) }-> esperado '$want', obtenido '$got'"
  fi
}

# Rutas que ningún sitio endurecido debe dejar pasar.
expect_blocked() {
  local host="$1" login="${2:-}" path
  for path in \
    /.env /.git/config /api/.env /wp-login.php /backup.sql /index.PHP \
    /uploads/dishes/x.php /uploads/customers/x.php /uploads/dishes/x.svg \
    /uploads/customers/a/b.webp /uploads/x.png \
    /actuator/env /actuator/heapdump; do
    expect "$host" "$path" 404 "$login"
  done
}

# Enrutamiento de un sitio del ERP que no debe cambiar.
expect_erp_routes() {
  local host="$1" backend="$2" frontend="$3" login="${4:-}"
  expect "$host" / "$frontend" "$login"
  expect "$host" /pos "$frontend" "$login"
  expect "$host" /.well-known/assetlinks.json "$frontend" "$login"
  expect "$host" /api/v1/orders "$backend" "$login"
  expect "$host" /uploads/dishes/dish_1a2b-3c_9f.webp "$backend" "$login"
  expect "$host" /uploads/customers/customer_7.JPG "$backend" "$login"
  expect "$host" /actuator/health 404 "$login"
}

# Enrutamiento de un sitio del backoffice que no debe cambiar.
# <health> es lo que ya respondía /actuator/health en ese sitio.
expect_admin_routes() {
  local host="$1" backend="$2" frontend="$3" health="$4" login="${5:-}"
  expect "$host" / "$frontend" "$login"
  expect "$host" /tenants "$frontend" "$login"
  expect "$host" /.well-known/assetlinks.json "$frontend" "$login"
  expect "$host" /api/platform/tenants "$backend" "$login"
  expect "$host" /actuator/health "$health" "$login"
}

expect_api_routes() {
  local host="$1" backend="$2"
  expect "$host" /api/v1/orders "$backend"
  expect "$host" /actuator/health "$backend"
  expect "$host" /uploads/dishes/dish_1.png "$backend"
}

echo "== Caddyfile.cloud + staging.caddy.template ($IMAGE)"
SCHEME=https
start_proxy 443 \
  -e ACME_EMAIL=ci@example.com -e ROOT_DOMAIN=root.localhost \
  -e APP_DOMAIN=app.localhost -e API_DOMAIN=api.localhost \
  -e ADMIN_DOMAIN=admin.localhost -e LOGS_DOMAIN=logs.localhost \
  -e DOZZLE_ADMIN_USER="${LOGIN%:*}" -e DOZZLE_ADMIN_PASSWORD_HASH="$hash" \
  -e STAGING_APP_DOMAIN=staging-app.localhost -e STAGING_API_DOMAIN=staging-api.localhost \
  -e STAGING_ADMIN_DOMAIN=staging-admin.localhost \
  -e STAGING_BASIC_AUTH_USER="${LOGIN%:*}" -e STAGING_BASIC_AUTH_HASH="$hash" \
  -v "$ROOT/docker/caddy/Caddyfile.cloud:/etc/caddy/Caddyfile:ro" \
  -v "$ROOT/docker/caddy/conf.d/staging.caddy.template:/etc/caddy/conf.d/staging.caddy:ro"
wait_for app.localhost
wait_for staging-api.localhost

for host in app.localhost admin.localhost api.localhost staging-api.localhost; do
  expect_blocked "$host"
done
expect_erp_routes app.localhost backend erp-frontend
expect_admin_routes admin.localhost backend backoffice-frontend 404
expect_api_routes api.localhost backend
expect_api_routes staging-api.localhost backend-staging

# Dozzle: la autenticación sigue yendo antes que los bloqueos.
expect logs.localhost / 401
expect logs.localhost /.env 401
expect logs.localhost / dozzle "$LOGIN"
expect_blocked logs.localhost "$LOGIN"

# Staging: sin credenciales solo /api/*; con ellas, los mismos bloqueos.
for host in staging-app.localhost staging-admin.localhost; do
  expect "$host" / 401
  expect "$host" /.env 401
  expect "$host" /uploads/dishes/x.php 401
  expect "$host" /api/.env 404
  expect_blocked "$host" "$LOGIN"
done
expect staging-app.localhost /api/v1/orders backend-staging
expect staging-admin.localhost /api/platform/tenants backend-staging
expect_erp_routes staging-app.localhost backend-staging erp-frontend-staging "$LOGIN"
expect_admin_routes staging-admin.localhost backend-staging backoffice-frontend-staging 404 "$LOGIN"

expect root.localhost / 301

echo "== Caddyfile.testing-local ($IMAGE)"
SCHEME=http
start_proxy 80 -v "$ROOT/docker/caddy/Caddyfile.testing-local:/etc/caddy/Caddyfile:ro"
wait_for app.localhost

for host in app.localhost admin.localhost api.localhost localhost; do
  expect_blocked "$host"
done
expect_erp_routes app.localhost backend erp-frontend
# En testing-local, admin no tiene handle de /actuator/*: el health llega al frontend.
expect_admin_routes admin.localhost backend backoffice-frontend backoffice-frontend
expect_api_routes api.localhost backend
# Origen único de http://localhost: a diferencia de app.localhost, expone el health.
expect localhost / erp-frontend
expect localhost /api/v1/orders backend
expect localhost /actuator/health backend
expect localhost /uploads/dishes/dish_1.webp backend
expect logs.localhost / dozzle

printf '\n%d comprobaciones correctas, %d fallidas\n' "$PASSED" "$FAILED"
[[ "$FAILED" -eq 0 ]]
