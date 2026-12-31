# Runbook de Paso a Producción: Oracle Cloud Infrastructure (`Go-Live`)

> **Prerrequisito:** Haber completado íntegramente [`RUNBOOK_OCI_QA_STAGING.md`](./RUNBOOK_OCI_QA_STAGING.md).  
> Por lo tanto, ya existen y están operativos en OCI (`us-ashburn-1` / `cmp-erp`):
> - Gobernanza CIS (`ops-erp`, `svc-erp-s3`, Budget `$1.00 USD`).
> - VCN Zero-Trust (`vcn-erp`), `VM 1` (`129.80.29.124` / `10.0.0.10`) y `VM 2` (`10.0.1.20` privada).
> - PostgreSQL **19** (`postgres:19-alpine`) en `VM 2` con bases `erp_prod` (`app_prod`) y `erp_staging` (`app_staging`), `pg_hba.conf` estricto y `cron` diario de backup GPG (`0 3 * * *`) hacia `erp-db-backups`.
> - Buckets S3 `erp-media-prod`, `erp-media-staging` y `erp-db-backups`.

Este Runbook cubre **únicamente los pasos diferenciales** para promover el sistema a **Producción 24/7** en **`tecton.work`**.

---

## 📋 Checklist Rápido de Go-Live Producción (`v1.0.0`)

- [x] **P1. Auditoría de Seguridad Delta (`TASK-1040`):** Escaneo completo SpotBugs/FindSecBugs, `npm audit`, Trivy FS/Misconfig y Gitleaks (`318` commits, `0` leaks) registrado en [`docs/security/owasp_sprint9_10_delta_audit.md`](../../docs/security/owasp_sprint9_10_delta_audit.md).
- [x] **P2. Dominio propio y DNS (`TASK-1032`):** Registros `A` (`@`, `www`, `app`, `admin`, `api`, `logs`) en Spaceship apuntando a `129.80.29.124` y dominio autenticado en Brevo.
- [ ] **P3. `.env` de `VM 1` actualizado para Producción (`TASK-1043`):** Dominios `tecton.work`, `ROOT_DOMAIN`, `JWT_SECRET`/`PLATFORM_JWT_SECRET` distintos, buckets S3 separados (`erp-media-prod` vs `STAGING_S3_BUCKET=erp-media-staging`) y bloque `APP_MAIL_*` (Brevo SMTP + `APP_MAIL_ENCRYPTION_KEY`).
- [ ] **P4. Monitoreo y Backups (`TASK-1042`):** Monitor 24/7 en `https://api.tecton.work/actuator/health`, verificación de `cron` diario en `VM 2` y regla Lifecycle `> 30 días` en `erp-db-backups`.
- [ ] **P5. Variables y Aprobación en GitHub (`TASK-1043`):** `OCI_PROD_DEPLOY_ENABLED=true`, `APP_DOMAIN=app.tecton.work` y `Required reviewers` en `Environment: production`.
- [ ] **P6. Liberación GitFlow (`main` + Tag `v1.0.0`):** PR hacia `main`, tag SemVer final, aprobación manual en `cd-production.yml`.
- [ ] **P7. Certificación Go-Live (`TASK-1041` / `TASK-1043`):** HTTPS verde, `SuperAdmin` operativo (cambio de clave inicial), prueba S3 `erp-media-prod`, envío real Brevo, *Restore Drill* en `VM 2`, cookies *same-origin* en móvil/Safari, y decisión de mantener Staging en modo liviano (`~1.1 GB` cap) o apagarlo.

---

## 🛠️ Guía Detallada de Paso a Producción

### PASO P1 — Cerrar Prerrequisitos de Seguridad y Branding (`docs/tasks.md`)
Antes de abrir tráfico a clientes reales:
1. **`TASK-705` *(ex `TASK-641`)*:** Confirmar en `root` la política `Allow service objectstorage-us-ashburn-1 to manage object-family in compartment id <OCID_CMP_ERP>` (vía Consola o `create_iam_lifecycle_policy = true` en `iam_governance.tf`) y verificar `enable_bucket_lifecycle = true` (`> 30 días`) sobre `erp-db-backups` (`storage.tf`).
2. **`TASK-706` *(ex `TASK-642`)*:** Configurar el nombre comercial definitivo de la aplicación desde Backoffice (`platform_settings`).
3. **`TASK-643`:** Ejecutar el escaneo integral **OWASP Top 10** y pruebas de seguridad de extremo a extremo contra el entorno de QA/Staging antes de promover a `main`.

---

### PASO P2 — Dominio Propio y Configuración DNS
Una vez comprado tu dominio definitivo (ej. `miapp.com` en Cloudflare Registrar, Porkbun, etc.):
1. En el panel DNS de tu proveedor, crea **4 registros `A`** apuntando a la IP pública reservada de `VM 1` (**`129.80.29.124`**):
   - `app` $\rightarrow$ `129.80.29.124` (ERP POS)
   - `admin` $\rightarrow$ `129.80.29.124` (Backoffice SaaS)
   - `api` $\rightarrow$ `129.80.29.124` (Backend Spring Boot)
   - `logs` $\rightarrow$ `129.80.29.124` (Dozzle)
2. **Nota importante si usas Cloudflare:**
   - Inicialmente deja la nube en **Gris (`DNS Only`)** para que Caddy obtenga directamente los certificados Let's Encrypt sin interferencias.
   - Si luego activas proxy naranja en Cloudflare, configura SSL/TLS en modo **`Full (Strict)`** (nunca `Flexible`, o habrá bucles de redirección con Caddy).
3. Verifica resolución desde tu terminal local:
   ```bash
   getent hosts app.<tu-dominio> api.<tu-dominio> admin.<tu-dominio> logs.<tu-dominio>
   ```

---

### PASO P3 — Actualizar `/opt/gestion-restaurante/.env` en `VM 1`
Conéctate a `VM 1` (`ssh oci-vm1`) y edita `/opt/gestion-restaurante/.env`:
1. Verifica los dominios de Producción, redirección raíz y CORS:
   ```env
   ACME_EMAIL=ops@tecton.work
   ROOT_DOMAIN=tecton.work
   APP_DOMAIN=app.tecton.work
   ADMIN_DOMAIN=admin.tecton.work
   API_DOMAIN=api.tecton.work
   LOGS_DOMAIN=logs.tecton.work
   CORS_ALLOWED_ORIGINS=https://app.tecton.work,https://admin.tecton.work
   ```
2. Confirma que `JWT_SECRET` y `PLATFORM_JWT_SECRET` sean **distintos** (`openssl rand -base64 48`). En `prod`, `application-prod.yml` exige `PLATFORM_JWT_SECRET` sin fallback (*fail-fast*).
3. **Separa explícitamente los buckets S3** para no mezclar imágenes de prueba con producción:
   ```env
   APP_STORAGE_TYPE=S3
   S3_BUCKET=erp-media-prod
   S3_PUBLIC_BASE_URL=https://<TU_NAMESPACE>.compat.objectstorage.us-ashburn-1.oraclecloud.com/erp-media-prod
   STAGING_S3_BUCKET=erp-media-staging
   STAGING_S3_PUBLIC_BASE_URL=https://<TU_NAMESPACE>.compat.objectstorage.us-ashburn-1.oraclecloud.com/erp-media-staging
   BACKUP_S3_BUCKET=erp-db-backups
   ```
4. Agrega el bloque del **motor transaccional de correo (Brevo SMTP)**:
   ```env
   APP_MAIL_ENABLED=true
   APP_MAIL_PROVIDER=SMTP
   APP_MAIL_FROM_ADDRESS=no-reply@tecton.work
   APP_MAIL_FROM_NAME=Tecton
   APP_MAIL_ENCRYPTION_KEY=<minimo_32_caracteres_aleatorios>
   APP_MAIL_SMTP_HOST=smtp-relay.brevo.com
   APP_MAIL_SMTP_PORT=587
   APP_MAIL_SMTP_USERNAME=<tu_login_smtp_brevo>
   APP_MAIL_SMTP_PASSWORD=<tu_clave_smtp_brevo>
   ```
5. Verifica `PROD_DB_NAME=erp_prod` y `PROD_DB_USER=app_prod`. (`IMAGE_TAG` y `APP_COMMIT` los inyecta automáticamente `cd-production.yml` con el tag `vX.Y.Z` y el commit exacto).
6. **Coexistencia liviana con Staging en `VM 1` (8 GB RAM):** `docker-compose.staging.yml` limita Staging a `1g` (`backend-staging` con `SerialGC`) + `64m` por cada frontend (`~1.1 GB` tope total / `~400 MB` RSS en reposo), permitiendo mantenerlo encendido durante las pruebas iniciales junto a Producción. Al concluir QA puedes apagarlo con el paso final.

---

### PASO P4 — Habilitar Producción en GitHub
En tu repositorio en **GitHub.com $\rightarrow$ `Settings`**:
1. **`Secrets and variables -> Actions -> Variables`:**
   - Cambia **`OCI_PROD_DEPLOY_ENABLED`** de `false` a **`true`**.
   - Actualiza **`APP_DOMAIN`** a `app.<tu-dominio>`.
2. **`Environments -> production`:**
   - Confirma que **`Required reviewers`** está activo con tu usuario.
   - Confirma que los 4 secrets (`OCI_VM1_HOST`, `OCI_VM1_USER`, `OCI_VM1_SSH_KEY`, `OCI_VM1_KNOWN_HOSTS`) están cargados.

---

### PASO P5 — Liberación GitFlow (`main` + Tag SemVer Final)
Según [cd-production.yml](../../.github/workflows/cd-production.yml) (no construye: promueve las imágenes de un `vX.Y.Z-rc.N` de la misma versión que haya pasado Staging, con código y `docker/` idénticos):
1. Integra `develop` $\rightarrow$ `release/sprint-X` $\rightarrow$ **Pull Request hacia `main`** (con CI verde).
2. Una vez aprobado y mergeado el PR en `main`, crea y sube el **tag SemVer final** (sin sufijos `-rc` ni `-staging`):
   ```bash
   git checkout main
   git pull origin main
   git tag -a v1.0.0 -m "Release Producción v1.0.0"
   git push origin v1.0.0
   ```
3. En **GitHub Actions**, el workflow **`CD Production Release`**:
   - Ejecutará `release-quality-gate` (tests, SpotBugs, `npm audit`, devsecops).
   - Compilará y escaneará con Trivy las imágenes `linux/arm64`, publicando `:latest` y `:sha-...` en GHCR.
   - Se detendrá en **`Deploy Production (Manual Approval Required)`** esperando tu clic de aprobación (`Review deployments -> Approve and deploy`).

---

### PASO P6 — Certificación Go-Live y Cierre
1. **Healthcheck HTTPS:** `curl -i https://api.<tu-dominio>/actuator/health` (`HTTP/2 200`, `"status":"UP"`).
2. **Backoffice (`https://admin.<tu-dominio>`):** Inicia sesión con `PLATFORM_ADMIN_EMAIL`, cambia la contraseña inicial si aplica, prueba **Storage $\rightarrow$ Probar conexión S3** contra `erp-media-prod` y configura parámetros globales (`TASK-642`).
3. **ERP (`https://app.<tu-dominio>`):** Realiza el onboarding del primer restaurante real o prueba de humo de venta + subida de imagen.
4. **Restore Drill de verificación (en `VM 2`):** Ejecuta al menos una prueba de restauración sobre una BD temporal (`restore-postgres-s3.sh --target-db erp_restore_drill`) para certificar que tus backups cifrados en `erp-db-backups` son 100% recuperables.
5. **Apagar Staging si quedó levantado:**
   ```bash
   cd /opt/gestion-restaurante
   rm -f docker/caddy/conf.d/staging.caddy
   docker compose -f docker/docker-compose.infra.yml exec caddy caddy reload --config /etc/caddy/Caddyfile
   docker compose -f docker/docker-compose.staging.yml --profile staging down
   ```

---

## Actualizar las imágenes de infraestructura (`TASK-1144`)

Versiones fijadas y medidas el 31/12/2026 con Trivy (`linux/arm64`, solo `HIGH`/`CRITICAL` con parche):

| Imagen | Antes | Ahora | Pendiente |
| :--- | :--- | :--- | :--- |
| Caddy | `2.9-alpine`: 7 críticas, 89 altas | `2.11.9-alpine`: 0 y 21 | 13 en paquetes de Alpine y 8 en el binario, hasta que se publique una imagen nueva |
| Dozzle | `v8.12.7`: 2 y 57 | `v11.6.7`: 0 y 0 | — |
| PostgreSQL | `19-alpine` (etiqueta móvil) | `19.0-alpine3.25`: 1 y 32 | La crítica y 29 altas son de `gosu`; `govulncheck -mode=binary` no halla en él ninguna función afectada |

El CI no escanea estas tres imágenes. Para repetir la medición:

```bash
docker run --rm aquasec/trivy:latest image --image-src remote --platform linux/arm64 --severity HIGH,CRITICAL --ignore-unfixed caddy:2.11.9-alpine
```

### VM 1: Caddy y Dozzle

Caddy atiende producción y staging; se interrumpe unos segundos al recrearse. El despliegue de producción copia `docker/` y aplica las versiones nuevas. **Mientras `TASK-1123` no esté integrada, el despliegue de staging también las aplica.** Para hacerlo a mano:

1. Respaldar el compose y los certificados:
   ```bash
   cd /opt/gestion-restaurante
   cp docker/docker-compose.infra.yml ~/docker-compose.infra.yml.anterior
   docker run --rm -v restaurant-infra_caddy_data:/data:ro caddy:2.9-alpine tar czf - -C /data . > ~/caddy_data.tgz
   ```
2. Desde el equipo local, copiar el archivo nuevo:
   ```bash
   scp docker/docker-compose.infra.yml <usuario>@<VM1>:/opt/gestion-restaurante/docker/
   ```
3. Descargar y validar la configuración con la imagen nueva, sin tocar el proxy en marcha:
   ```bash
   docker compose -f docker/docker-compose.infra.yml --env-file .env pull
   docker compose -f docker/docker-compose.infra.yml --env-file .env run --rm --no-deps caddy caddy validate --config /etc/caddy/Caddyfile
   ```
4. Aplicar:
   ```bash
   docker compose -f docker/docker-compose.infra.yml --env-file .env up -d
   ```
5. Comprobar que `app`, `admin` y `https://api.<dominio>/actuator/health` responden, y que `logs.<dominio>` pide contraseña y muestra registros en vivo.

**Vuelta atrás:** restaurar `~/docker-compose.infra.yml.anterior` en `docker/` y repetir el paso 4.

**Dozzle 11:** cambia la interfaz. No usamos su inicio de sesión ni sus acciones: el acceso lo sigue controlando Caddy. No vincular *Dozzle Cloud* ni crear alertas con *webhook*, porque enviarían registros fuera del servidor.

### VM 2: PostgreSQL

Reinicia la base de producción **y** de staging. Requiere respaldo verificado y aprobación explícita antes del paso 3. No es urgente: el paso de `19-alpine` a `19.0-alpine3.25` mantiene la versión 19.0.

1. Anotar la imagen actual, para la vuelta atrás:
   ```bash
   docker inspect restaurant-vm2-postgres --format '{{.Image}}'
   ```
2. Respaldar `erp_prod` como indica el paso D4 de [`RUNBOOK_OCI_QA_STAGING.md`](./RUNBOOK_OCI_QA_STAGING.md) y restaurarlo en una base temporal (*Restore Drill*).
3. Con la aprobación, cambiar en `/opt/gestion-restaurante/postgres-vm2/docker-compose.db.yml` la línea `image:` a `postgres:19.0-alpine3.25` y, desde esa misma carpeta (así se conserva el volumen de datos):
   ```bash
   docker compose -f docker-compose.db.yml --env-file .env pull
   docker compose -f docker-compose.db.yml --env-file .env up -d
   ```
4. Comprobar `docker compose -f docker-compose.db.yml ps` (`healthy`) y `/actuator/health` de producción.

**Vuelta atrás:** poner en `image:` el identificador anotado en el paso 1 y repetir `up -d`.
