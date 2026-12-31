#!/usr/bin/env bash
# Pruebas de los scripts del pipeline (TASK-1123). Usan un repositorio git temporal
# y dobles de `docker` y `trivy`, sin red ni registro real.
# Uso: ./scripts/ci/tests/pipeline.test.sh
set -uo pipefail

CI_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TEST_ROOT="$(mktemp -d "${RUNNER_TEMP:-${TMPDIR:-/tmp}}/pipeline-test.XXXXXX")"
PASSED=0
FAILED=0

# --- Dobles ------------------------------------------------------------------
mkdir -p "$TEST_ROOT/bin"

cat > "$TEST_ROOT/bin/docker" <<'EOF'
#!/usr/bin/env bash
# Registro falso: un archivo por referencia cuyo contenido es el digest.
ref_file() { printf '%s/%s' "$FAKE_REGISTRY" "$(printf '%s' "$1" | tr '/:' '__')"; }
printf '%s\n' "$*" >> "$FAKE_LOG"
case "$1 $2 $3" in
  "buildx imagetools inspect")
    [[ -f "$(ref_file "$4")" ]] || exit 1
    cat "$(ref_file "$4")" ;;
  "buildx imagetools create")
    shift 3
    targets=()
    while [[ "$1" == "-t" ]]; do targets+=("$2"); shift 2; done
    [[ -f "$(ref_file "$1")" ]] || exit 1
    for t in "${targets[@]}"; do cp "$(ref_file "$1")" "$(ref_file "$t")"; done ;;
  *)
    # Como el real: `docker compose exec` consume la entrada estándar del script.
    if [[ "$1" == "compose" && "$*" == *" exec "* ]]; then cat > /dev/null; fi
    if [[ -n "${FAKE_FAILS:-}" && "$*" == *"$FAKE_FAILS"* ]]; then exit 1; fi
    if [[ "$*" == *"caddy validate"* && -n "${FAKE_CADDY_INVALID:-}" ]]; then exit 1; fi
    if [[ "$1" == "exec" && "$*" == *"actuator/health"* ]]; then
      printf '{"status":"%s"}\n' "${FAKE_HEALTH:-UP}"
    fi ;;
esac
EOF

cat > "$TEST_ROOT/bin/trivy" <<'EOF'
#!/usr/bin/env bash
ref="${*: -1}"
if [[ -n "${FAKE_VULNERABLE:-}" && "$ref" == *"$FAKE_VULNERABLE"* ]]; then exit 1; fi
EOF
cat > "$TEST_ROOT/bin/ssh" <<'EOF'
#!/usr/bin/env bash
# Guarda argumentos y entrada estándar de cada llamada.
n=1
while [[ -e "$WORK/ssh.$n.args" ]]; do n=$((n + 1)); done
printf '%s\n' "$*" > "$WORK/ssh.$n.args"
cat > "$WORK/ssh.$n.stdin"
EOF
chmod +x "$TEST_ROOT/bin/docker" "$TEST_ROOT/bin/trivy" "$TEST_ROOT/bin/ssh"
export PATH="$TEST_ROOT/bin:$PATH"

# --- Utilidades --------------------------------------------------------------
new_repo() {
  WORK="$(mktemp -d "$TEST_ROOT/case.XXXXXX")"
  export WORK
  export FAKE_REGISTRY="$WORK/registry" FAKE_LOG="$WORK/docker.log" GITHUB_OUTPUT="$WORK/output"
  export GITHUB_STEP_SUMMARY="$WORK/summary"
  export REGISTRY_PREFIX="ghcr.io/acme"
  unset FORCE_REBUILD FAKE_VULNERABLE FAKE_CADDY_INVALID FAKE_HEALTH FAKE_FAILS
  mkdir -p "$FAKE_REGISTRY" "$WORK/repo"
  : > "$FAKE_LOG"
  : > "$GITHUB_OUTPUT"
  cd "$WORK/repo" || exit 1
  git init -q -b main
  git config user.email test@example.com
  git config user.name test
  mkdir -p backend frontend backoffice-frontend docker docs
  local d
  for d in backend frontend backoffice-frontend docker docs; do echo "v1 $d" > "$d/file.txt"; done
  commit "init"
}

commit() { git add -A && git commit -qm "$1"; }

image() { printf '%s/gestion-restaurante-%s:%s' "$REGISTRY_PREFIX" "$1" "$2"; }
ref_path() { printf '%s/%s' "$FAKE_REGISTRY" "$(printf '%s' "$1" | tr '/:' '__')"; }
publish() { echo "$2" > "$(ref_path "$1")"; }
digest_of() { cat "$(ref_path "$1")" 2>/dev/null || echo "<sin imagen>"; }
output_of() { grep "^$1=" "$GITHUB_OUTPUT" | tail -n1 | cut -d= -f2-; }
src_tag() { printf 'src-%s' "$(git rev-parse "HEAD:$1")"; }

publish_verified() { # <rc>
  local c
  for c in backend erp backoffice; do publish "$(image "$c" "verified-$1")" "sha256:$c-$1"; done
}

publish_sources() {
  publish "$(image backend "$(src_tag backend)")" sha256:be
  publish "$(image erp "$(src_tag frontend)")" sha256:erp
  publish "$(image backoffice "$(src_tag backoffice-frontend)")" sha256:bo
}

fail() { echo "      $1" >&2; CASE_OK=0; }
assert_eq() { [[ "$1" == "$2" ]] || fail "$3: esperado '$2', obtenido '$1'"; }
assert_logged() { grep -q -- "$1" "$FAKE_LOG" || fail "no se ejecutó: $1"; }
assert_not_logged() { grep -q -- "$1" "$FAKE_LOG" && fail "no debía ejecutarse: $1"; return 0; }

images() { bash "$CI_DIR/images.sh" "$@" > "$WORK/stdout" 2>&1; }

run_case() {
  local name="$1"
  if ( CASE_OK=1; new_repo; "$name"; [[ $CASE_OK -eq 1 ]] ); then
    PASSED=$((PASSED + 1)); echo "  ok   $name"
  else
    FAILED=$((FAILED + 1)); echo "  FAIL $name"
  fi
}

# --- plan: qué se construye --------------------------------------------------
plan_construye_los_tres_si_no_hay_imagenes() {
  images plan || fail "plan falló"
  assert_eq "$(output_of backend_build)" true backend
  assert_eq "$(output_of erp_build)" true erp
  assert_eq "$(output_of backoffice_build)" true backoffice
}

plan_reutiliza_lo_ya_verificado() {
  publish_sources
  images plan || fail "plan falló"
  assert_eq "$(output_of backend_build)" false backend
  assert_eq "$(output_of erp_build)" false erp
  assert_eq "$(output_of backoffice_build)" false backoffice
}

plan_construye_solo_el_modulo_que_cambio() {
  publish_sources
  echo cambio >> frontend/file.txt
  echo cambio >> docs/file.txt
  commit "cambio en frontend y docs"
  images plan || fail "plan falló"
  assert_eq "$(output_of backend_build)" false backend
  assert_eq "$(output_of erp_build)" true erp
  assert_eq "$(output_of backoffice_build)" false backoffice
}

plan_reconstruye_si_la_imagen_tiene_vulnerabilidades() {
  publish_sources
  export FAKE_VULNERABLE="gestion-restaurante-erp:"
  images plan || fail "plan falló"
  assert_eq "$(output_of erp_build)" true erp
  assert_eq "$(output_of backend_build)" false backend
}

plan_forzado_construye_todo() {
  publish_sources
  export FORCE_REBUILD=true
  images plan || fail "plan falló"
  assert_eq "$(output_of backend_build)" true backend
  assert_eq "$(output_of backoffice_build)" true backoffice
}

plan_publica_la_matriz_para_el_workflow() {
  publish_sources
  export FORCE_REBUILD=false
  images plan || fail "plan falló"
  local matrix
  matrix="$(output_of matrix)"
  local expected
  expected="{\"component\":\"erp\",\"context\":\"frontend\",\"image\":\"gestion-restaurante-erp\",\"build\":false,\"src\":\"$(src_tag frontend)\"}"
  [[ "$matrix" == '{"include":['* && "$matrix" == *"$expected"* ]] || fail "matriz inesperada: $matrix"
}

# --- retag -------------------------------------------------------------------
retag_conserva_el_digest_en_los_tres() {
  local c
  for c in backend erp backoffice; do publish "$(image "$c" v1.2.0-rc.1)" "sha256:$c"; done
  images retag v1.2.0-rc.1 verified-v1.2.0-rc.1 || fail "retag falló"
  for c in backend erp backoffice; do
    assert_eq "$(digest_of "$(image "$c" verified-v1.2.0-rc.1)")" "sha256:$c" "$c"
  done
}

retag_puede_limitarse_a_un_componente() {
  publish "$(image erp src-abc)" sha256:erp
  ONLY=erp images retag src-abc v1.2.0-rc.1 staging || fail "retag falló"
  assert_eq "$(digest_of "$(image erp v1.2.0-rc.1)")" sha256:erp rc
  assert_eq "$(digest_of "$(image erp staging)")" sha256:erp staging
}

retag_falla_si_no_existe_el_origen() {
  if images retag v9.9.9 latest; then fail "debía fallar"; fi
}

# --- promote: producción no reconstruye --------------------------------------
promote_usa_el_ultimo_rc_verificado() {
  git tag v1.2.0-rc.2
  publish_verified v1.2.0-rc.2
  git tag v1.2.0-rc.10
  publish_verified v1.2.0-rc.10
  images promote v1.2.0 || fail "promote falló: $(cat "$WORK/stdout")"
  local c
  for c in backend erp backoffice; do
    assert_eq "$(digest_of "$(image "$c" v1.2.0)")" "sha256:$c-v1.2.0-rc.10" "$c versión"
    assert_eq "$(digest_of "$(image "$c" latest)")" "sha256:$c-v1.2.0-rc.10" "$c latest"
  done
}

promote_ignora_un_rc_que_no_paso_staging() {
  git tag v1.2.0-rc.1
  publish_verified v1.2.0-rc.1
  git tag v1.2.0-rc.2
  images promote v1.2.0 || fail "promote falló"
  assert_eq "$(digest_of "$(image backend v1.2.0)")" "sha256:backend-v1.2.0-rc.1" backend
}

promote_admite_cambios_de_documentacion() {
  git tag v1.2.0-rc.1
  publish_verified v1.2.0-rc.1
  echo notas >> docs/file.txt
  echo notas > docker/README.md
  commit "solo documentación"
  images promote v1.2.0 || fail "promote falló"
  assert_eq "$(digest_of "$(image erp v1.2.0)")" "sha256:erp-v1.2.0-rc.1" erp
}

promote_falla_si_el_codigo_difiere_del_rc() {
  git tag v1.2.0-rc.1
  publish_verified v1.2.0-rc.1
  echo hotfix >> backend/file.txt
  commit "hotfix sin rc"
  if images promote v1.2.0; then fail "debía fallar"; fi
  grep -q "rc nuevo" "$WORK/stdout" || fail "no explica que falta un rc nuevo"
  assert_eq "$(digest_of "$(image backend v1.2.0)")" "<sin imagen>" backend
}

promote_falla_si_cambio_la_configuracion_de_despliegue() {
  git tag v1.2.0-rc.1
  publish_verified v1.2.0-rc.1
  echo otro >> docker/file.txt
  commit "cambio en docker"
  if images promote v1.2.0; then fail "debía fallar"; fi
  assert_eq "$(digest_of "$(image backend v1.2.0)")" "<sin imagen>" backend
}

promote_no_usa_rc_de_otra_version() {
  git tag v1.1.0-rc.1
  publish_verified v1.1.0-rc.1
  if images promote v1.2.0; then fail "debía fallar"; fi
}

promote_no_etiqueta_nada_si_una_imagen_es_vulnerable() {
  git tag v1.2.0-rc.1
  publish_verified v1.2.0-rc.1
  export FAKE_VULNERABLE="gestion-restaurante-backoffice:"
  if images promote v1.2.0; then fail "debía fallar"; fi
  assert_eq "$(digest_of "$(image backend v1.2.0)")" "<sin imagen>" backend
  assert_eq "$(digest_of "$(image backend latest)")" "<sin imagen>" latest
}

promote_rechaza_una_version_con_formato_invalido() {
  git tag v1.2.0-rc.1
  publish_verified v1.2.0-rc.1
  if images promote 'v1.2.0-rc.1'; then fail "debía fallar"; fi
  grep -q "vX.Y.Z" "$WORK/stdout" || fail "no explica el formato esperado"
}

# --- despliegue remoto -------------------------------------------------------
deploy() { # <staging|prod>
  mkdir -p docker/caddy/conf.d
  echo "fragmento" > docker/caddy/conf.d/staging.caddy.template
  APP_TAG=v1.2.0-rc.1 APP_COMMIT=abc123 HEALTH_INTERVAL=0 \
    bash -s -- "$1" < "$CI_DIR/remote-deploy.sh" > "$WORK/stdout" 2>&1
}

deploy_staging_no_recrea_el_proxy_de_produccion() {
  deploy staging || fail "deploy falló: $(cat "$WORK/stdout")"
  assert_logged "caddy reload"
  assert_logged "up -d --no-recreate"
  assert_not_logged "--force-recreate"
  assert_not_logged "docker-compose.prod.yml"
}

deploy_staging_retira_un_fragmento_invalido() {
  export FAKE_CADDY_INVALID=1
  if deploy staging; then fail "debía fallar"; fi
  [[ ! -e docker/caddy/conf.d/staging.caddy ]] || fail "el fragmento inválido quedó instalado"
  assert_not_logged "caddy reload"
}

deploy_prod_recrea_el_proxy_con_su_configuracion() {
  deploy prod || fail "deploy falló: $(cat "$WORK/stdout")"
  assert_logged "docker-compose.prod.yml --env-file .env up -d"
  assert_logged "--force-recreate caddy"
}

deploy_comprueba_la_salud_aunque_el_script_llegue_por_stdin() {
  deploy prod || fail "deploy falló: $(cat "$WORK/stdout")"
  assert_logged "exec restaurant-prod-backend"
  grep -q "HEALTHY" "$WORK/stdout" || fail "no informó el estado de salud"
}

deploy_se_detiene_si_falla_la_descarga_de_imagenes() {
  export FAKE_FAILS=" pull"
  if deploy prod; then fail "debía fallar"; fi
  assert_not_logged " up -d"
}

deploy_falla_si_el_backend_no_queda_sano() {
  export FAKE_HEALTH=DOWN
  if deploy prod; then fail "debía fallar"; fi
  grep -q "no alcanzó estado UP" "$WORK/stdout" || fail "no explica el fallo de salud"
}

# --- envío del despliegue desde el runner -------------------------------------
send() { # <staging|prod>
  mkdir -p docker/caddy/conf.d
  touch docker/docker-compose.{staging,prod,infra}.yml docker/caddy/conf.d/staging.caddy.template docker/caddy/Caddyfile.cloud
  SSH_PRIVATE_KEY=llave KNOWN_HOSTS="${KNOWN_HOSTS-vm ssh-ed25519 AAAA}" VM1_HOST=vm VM1_USER=opc \
    GHCR_USER=bot GHCR_TOKEN=secreto-ghcr TARGET_TAG="${TARGET_TAG:-v1.2.0-rc.1}" TARGET_COMMIT=abc123 \
    bash "$CI_DIR/deploy-over-ssh.sh" "$1" . > "$WORK/stdout" 2>&1
}
synced_files() { tar -tzf "$WORK/ssh.1.stdin" | grep -v '/$' | sort | tr '\n' ' '; }

envio_exige_la_huella_del_servidor() {
  if KNOWN_HOSTS="" send staging; then fail "debía fallar"; fi
  grep -q "OCI_VM1_KNOWN_HOSTS" "$WORK/stdout" || fail "no dice qué secreto falta"
  [[ ! -e "$WORK/ssh.1.args" ]] || fail "se conectó sin verificar el servidor"
}

envio_verifica_el_servidor_en_cada_conexion() {
  send prod || fail "envío falló: $(cat "$WORK/stdout")"
  [[ -e "$WORK/ssh.1.args" ]] || fail "no hubo conexiones"
  local f
  for f in "$WORK"/ssh.*.args; do
    grep -q "StrictHostKeyChecking=yes" "$f" 2> /dev/null || fail "conexión sin verificación"
  done
}

envio_de_staging_copia_solo_lo_de_staging() {
  send staging || fail "envío falló: $(cat "$WORK/stdout")"
  assert_eq "$(synced_files)" "docker/caddy/conf.d/staging.caddy.template docker/docker-compose.staging.yml " archivos
}

envio_de_produccion_copia_docker_completo_sin_secretos() {
  mkdir -p docker/caddy/conf.d
  echo secreto > docker/.env
  echo local > docker/caddy/conf.d/staging.caddy
  send prod || fail "envío falló: $(cat "$WORK/stdout")"
  local files
  files="$(synced_files)"
  [[ "$files" == *"docker/caddy/Caddyfile.cloud"* && "$files" == *"docker/docker-compose.prod.yml"* ]] || fail "faltan archivos: $files"
  [[ "$files" != *"docker/.env"* && "$files" != *"staging.caddy "* ]] || fail "copió archivos locales: $files"
}

envio_rechaza_una_etiqueta_con_caracteres_de_shell() {
  if TARGET_TAG='v1$(reboot)' send prod; then fail "debía fallar"; fi
  grep -q "no válida" "$WORK/stdout" || fail "no explica el rechazo"
  [[ ! -e "$WORK/ssh.1.args" ]] || fail "envió una etiqueta peligrosa"
}

envio_no_expone_el_token_en_la_linea_de_comandos() {
  send prod || fail "envío falló"
  grep -q "secreto-ghcr" "$WORK"/ssh.*.args && fail "el token viaja como argumento"
  grep -q "secreto-ghcr" "$WORK"/ssh.*.stdin || fail "el token no llegó por stdin"
  grep -q "bash -s -- prod" "$WORK"/ssh.*.args || fail "no ejecutó el despliegue remoto"
  grep -q "docker logout" "$WORK"/ssh.*.args || fail "la sesión de GHCR quedó abierta en el servidor"
}

for test_case in $(declare -F | awk '{print $3}' | grep -E '^(plan|retag|promote|deploy|envio)_'); do
  run_case "$test_case"
done

echo "Pruebas del pipeline: ${PASSED} ok, ${FAILED} fallidas"
[[ $FAILED -eq 0 ]]
