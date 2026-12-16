# Suite Efímera de Carga, Estrés y Seguridad (`k6` + Actuator)

> **Hito:** `PB-101` / `TASK-1048` (`ADR-0026`)  
> **Principio:** cero huella en producción (`grafana/k6:0.55.0` corre en contenedor Docker efímero externo; `/actuator/metrics` responde exclusivamente por red interna Docker autenticado con JWT plataforma y es bloqueado con `404` por Caddy en el edge público).

## Escenarios Incluidos
- **`e1_auth_ratelimit.js` (`E1`):** Login/Refresh rotación (`200`) + ráfaga con credenciales inválidas validando `429 Too Many Requests` (`AuthRateLimitFilter`) y `0` errores `5xx`.
- **`e2_menu_rbac_cache.js` (`E2`):** Bootstrap cálido Menú/RBAC (`PB-102`) sobre `/api/v1/company/vertical-profile` (`200` + validación condicional `If-None-Match` -> `304 Not Modified`), `/api/v1/company` y `/api/v1/branches`.
- **`e3_pos_checkout.js` (`E3`):** Consulta catálogo POS + emisión idempotente de ventas (`POST /api/v1/pos/orders` con UUID `clientTransactionId`).
- **`e4_gym_checkin_sse.js` (`E4`):** Check-in QR en recepción de gimnasio (`GRANTED`) + consulta de bitácora (`/api/v1/access/logs`).
- **`suite_gate_and_stress.js` (`gate` / `stress`):**
  - `MODE=gate`: carga mixta realista (`60 → 100 VUs` con think-time humano `1–3 s`), umbral `p95 < 300 ms` y `0% 5xx`.
  - `MODE=stress`: rampa progresiva `50 → 100 → 150 → 200 → 250 → 300 VUs` para detectar punto de saturación y comportamiento de HikariCP / JVM / CPU.

## Ejecución Rápida sobre `testing-local`
```bash
# 1. Levantar entorno testing-local completo
docker compose -f docker/docker-compose.testing-local.yml up --build -d

# 2. Ejecutar suite completa (e1, e2, e3, e4, gate y stress)
./scripts/perf/run-k6.sh all

# O un escenario puntual:
./scripts/perf/run-k6.sh gate

# 3. Apagar entorno y limpiar volúmenes temporales
docker compose -f docker/docker-compose.testing-local.yml down -v
```
