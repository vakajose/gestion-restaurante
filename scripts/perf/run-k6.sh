#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SCENARIO="${1:-all}"
DOCKER_NETWORK="${DOCKER_NETWORK:-restaurant-testing-local_restaurant_internal}"
K6_IMAGE="${K6_IMAGE:-grafana/k6:0.55.0}"
RESULTS_DIR="${RESULTS_DIR:-/tmp/k6-results}"
API_BASE_URL="${API_BASE_URL:-http://localhost}"
INTERNAL_BASE_URL="${INTERNAL_BASE_URL:-http://backend:8080}"

mkdir -p "$RESULTS_DIR"
export API_BASE_URL INTERNAL_BASE_URL PERF_ENV_FILE="$RESULTS_DIR/perf-env.json"

echo "=== [1/3] Bootstrap de tenants de rendimiento (RESTAURANT + GYM) ==="
python3 "$SCRIPT_DIR/bootstrap-perf-tenants.py"

run_k6_container() {
  local name="$1"
  local script="$2"
  shift 2
  echo "--- Ejecutando k6 [$name]: $script ---"
  docker run --rm -i \
    --network "$DOCKER_NETWORK" \
    -v "$SCRIPT_DIR:/scripts:ro" \
    -v "$RESULTS_DIR:/results" \
    "$@" \
    "$K6_IMAGE" run \
    --summary-export "/results/${name}_summary.json" \
    "/scripts/${script}"
}

echo "=== [2/3] Snapshot Actuator Pre-Carga + Validación Edge ==="
run_k6_container "actuator_pre" "snapshot_actuator.js" -e PHASE=PRE

case "$SCENARIO" in
  e1)
    run_k6_container "e1_auth" "e1_auth_ratelimit.js"
    ;;
  e2)
    run_k6_container "e2_cache" "e2_menu_rbac_cache.js"
    ;;
  e3)
    run_k6_container "e3_pos" "e3_pos_checkout.js"
    ;;
  e4)
    run_k6_container "e4_gym" "e4_gym_checkin_sse.js"
    ;;
  gate)
    run_k6_container "gate_v1" "suite_gate_and_stress.js" -e MODE=gate
    ;;
  stress)
    run_k6_container "stress_300" "suite_gate_and_stress.js" -e MODE=stress
    ;;
  all)
    run_k6_container "e1_auth" "e1_auth_ratelimit.js"
    run_k6_container "e2_cache" "e2_menu_rbac_cache.js"
    run_k6_container "e3_pos" "e3_pos_checkout.js"
    run_k6_container "e4_gym" "e4_gym_checkin_sse.js"
    run_k6_container "gate_v1" "suite_gate_and_stress.js" -e MODE=gate
    run_k6_container "stress_300" "suite_gate_and_stress.js" -e MODE=stress
    ;;
  *)
    echo "Escenario desconocido: $SCENARIO. Usa: e1 | e2 | e3 | e4 | gate | stress | all" >&2
    exit 1
    ;;
esac

echo "=== [3/3] Snapshot Actuator Post-Carga ==="
run_k6_container "actuator_post" "snapshot_actuator.js" -e PHASE=POST
echo "Resultados guardados en: $RESULTS_DIR"
