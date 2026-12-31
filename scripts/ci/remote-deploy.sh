#!/usr/bin/env bash
# Despliegue en la VM (TASK-1123). Se envía por SSH: `ssh host 'bash -s -- <entorno>' < remote-deploy.sh`
# desde /opt/gestion-restaurante, con APP_TAG y APP_COMMIT definidos.
set -euo pipefail

infra() { docker compose -f docker/docker-compose.infra.yml --env-file .env "$@"; }
caddy() { infra exec -T caddy caddy "$1" --config /etc/caddy/Caddyfile; }

deploy_staging() {
  local app=(docker compose -f docker/docker-compose.staging.yml --profile staging --env-file .env)
  export STAGING_IMAGE_TAG="$APP_TAG" STAGING_APP_COMMIT="$APP_COMMIT"
  cp docker/caddy/conf.d/staging.caddy.template docker/caddy/conf.d/staging.caddy
  "${app[@]}" pull
  "${app[@]}" up -d --remove-orphans
  # El proxy atiende también producción: staging nunca lo recrea, solo lo recarga.
  infra up -d --no-recreate
  if ! caddy validate; then
    rm -f docker/caddy/conf.d/staging.caddy
    echo "ERROR: el fragmento de Caddy de staging no es válido; se retiró sin recargar el proxy." >&2
    return 1
  fi
  caddy reload
}

deploy_prod() {
  local app=(docker compose -f docker/docker-compose.prod.yml --env-file .env)
  export IMAGE_TAG="$APP_TAG"
  "${app[@]}" pull
  "${app[@]}" up -d --remove-orphans
  infra up -d --force-recreate caddy
  infra up -d
  caddy validate
}

wait_for_backend() { # <contenedor>
  local attempt
  echo "Esperando healthcheck /actuator/health=UP en $1..."
  for attempt in $(seq 1 36); do
    if docker exec "$1" wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"UP"'; then
      echo "$1 HEALTHY (intento ${attempt})."
      return 0
    fi
    sleep "${HEALTH_INTERVAL:-5}"
  done
  echo "ERROR: $1 no alcanzó estado UP." >&2
  docker logs --tail 50 "$1" >&2 || true
  return 1
}

main() {
  : "${APP_TAG:?}" "${APP_COMMIT:?}"
  docker network inspect restaurant_edge > /dev/null 2>&1 || docker network create restaurant_edge
  export APP_COMMIT
  case "${1:-}" in
    staging) deploy_staging ;;
    prod) deploy_prod ;;
    *) echo "ERROR: entorno desconocido '${1:-}' (staging|prod)" >&2; return 1 ;;
  esac
  # Sentencia aparte: encadenado con `&&` bash ignoraría los fallos dentro del despliegue.
  wait_for_backend "restaurant-$1-backend"
}

# En una sola línea y con todo en funciones: el script llega por stdin y `compose exec`
# se traga lo que quede sin leer (así se omitía antes el chequeo de salud).
main "$@" < /dev/null; exit
