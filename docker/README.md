# Infraestructura Docker, Staging On-Demand y Producción OCI (ADR-0026)

Este directorio contiene la topología completa de contenedores para los entornos dockerizados del sistema (`testing-local`, `staging-nube` y `prod`) manteniendo separación estricta entre **VM 1 (Infra compartida Caddy/Dozzle + Aplicaciones Prod/Staging desacopladas)** y **VM 2 (PostgreSQL 16)**.

---

## 1. Mapa de Archivos

| Archivo | Propósito |
| :--- | :--- |
| `docker-compose.yml` | PostgreSQL 16 local persistente exclusivamente para desarrollo nativo (`dev` en IDE). |
| `docker-compose.testing-local.yml` | Emulación local completa (`Caddy` + `Backend` + `Nginx ERP` + `Nginx Backoffice` + `Dozzle` + `PostgreSQL` efímero) a costo `$0`. |
| `docker-compose.infra.yml` | Infraestructura compartida agnóstica al ambiente en VM 1 (`Caddy` + `Dozzle`) conectada a la red externa compartida `restaurant_edge`. |
| `docker-compose.prod.yml` | Stack exclusivo de servicios de aplicación de Producción 24/7 en VM 1 (`backend`, `erp-frontend`, `backoffice-frontend`) conectado a `restaurant_edge` (sin BD local). |
| `docker-compose.staging.yml` | Stack **Staging Efímero On-Demand** mediante Compose `profiles: ["staging"]` conectado a `restaurant_edge` (apagado por defecto = `0 MB` RAM, sin levantar `prod`). |
| `caddy/Caddyfile.testing-local` | Enrutamiento HTTP local (`app.localhost`, `admin.localhost`, `api.localhost`, `logs.localhost`). |
| `caddy/Caddyfile.cloud` | Proxy reverso TLS automático (Let's Encrypt) + `basic_auth` sobre Dozzle, **sin montar `/var/run/docker.sock`**. |
| `caddy/conf.d/staging.caddy.template` | Plantilla de subdominios staging protegidos con `basic_auth` (copiar a `staging.caddy` al activar staging). |
| `postgres-vm2/*` | Tuning `postgresql.conf`, plantilla `pg_hba.conf` Zero-Trust e `init-databases-and-roles.sql` para `erp_prod` y `erp_staging`. |
| `.env.cloud.example` | Plantilla Twelve-Factor de variables obligatorias para despliegue nube. |

---

## 2. Rotación Estricta de Logs (Prevención `Disk Full`)

1. **Nivel Docker Engine / Compose:** Todos los servicios declaran `driver: json-file` con `max-size: "10m"` y `max-file: "5"` (`<= 50 MB` máx. por contenedor).
2. **Nivel Spring Boot (`backend/src/main/resources/logback-spring.xml`):** En perfiles `testing-local`, `staging` y `prod`, `ROLLING_FILE` rota cada `10MB` con compresión `.gz`, retención máxima de `30` días y `totalSizeCap` global de `500MB`.

---

## 3. Operación por Entorno

### A. Desarrollo diario (`dev` nativo)
```bash
docker compose -f docker/docker-compose.yml up -d
```

### B. Testing Local End-to-End (`testing-local`)
```bash
docker compose -f docker/docker-compose.testing-local.yml up --build -d
# ERP:        http://app.localhost
# Backoffice: http://admin.localhost
# API Health: http://api.localhost/actuator/health
# Dozzle:     http://logs.localhost
```

### C. Producción (VM 1 + VM 2)
```bash
cp docker/.env.cloud.example .env
# Completar secretos y dominios en .env
docker network inspect restaurant_edge >/dev/null 2>&1 || docker network create restaurant_edge
docker compose -f docker/docker-compose.infra.yml --env-file .env up -d
docker compose -f docker/docker-compose.prod.yml --env-file .env up -d
```

### D. Staging Efímero On-Demand (VM 1)
```bash
docker network inspect restaurant_edge >/dev/null 2>&1 || docker network create restaurant_edge
cp docker/caddy/conf.d/staging.caddy.template docker/caddy/conf.d/staging.caddy
docker compose -f docker/docker-compose.infra.yml --env-file .env up -d
docker compose -f docker/docker-compose.staging.yml --profile staging --env-file .env up -d
docker compose -f docker/docker-compose.infra.yml exec caddy caddy reload --config /etc/caddy/Caddyfile

# Al finalizar la certificación QA (libera 100% RAM/CPU de staging sin afectar infra ni prod):
rm -f docker/caddy/conf.d/staging.caddy
docker compose -f docker/docker-compose.infra.yml exec caddy caddy reload --config /etc/caddy/Caddyfile
docker compose -f docker/docker-compose.staging.yml --profile staging down
```

---

## 4. Respaldos Automatizados y Restore Drill (VM 2 -> Object Storage)

> **Nota operativa de PostgreSQL 16 en Docker (`VM 2`):** `docker-compose.db.yml` fija `shm_size: "1gb"` (evita el límite por defecto de `64 MB` en `/dev/shm` para consultas paralelas), `stop_grace_period: 60s` (apagado limpio sin `SIGKILL` a los 10s), `shared_buffers = 1GB` (`25%` de los 4 GB RAM, ajustable reiniciando el contenedor) y volumen persistente `vm2_pg_data`. El respaldo `pg_dump` diario permite migrar la base íntegra a cualquier otro PostgreSQL 16+ (RPO = 24h diario, o 0 pérdida ejecutando un respaldo manual previo a migrar).

Ver scripts [`scripts/db/backup-postgres-s3.sh`](../scripts/db/backup-postgres-s3.sh) y [`scripts/db/restore-postgres-s3.sh`](../scripts/db/restore-postgres-s3.sh):

```bash
# Respaldo cifrado AES-256 + subida a OCI Object Storage (cron diario recomendado en VM 2: 03:00 UTC)
BACKUP_ENCRYPTION_PASSPHRASE="..." S3_ENDPOINT="..." BACKUP_S3_BUCKET="restaurant-db-backups" \
  ./scripts/db/backup-postgres-s3.sh

# Prueba de restauración segura sobre base temporal (Restore Drill)
BACKUP_ENCRYPTION_PASSPHRASE="..." \
  ./scripts/db/restore-postgres-s3.sh --file /tmp/restaurant-backups/erp_prod_YYYYMMDDTHHMMSSZ.sql.gz.gpg --target-db restaurant_restore_drill
```
