---
title: "Auditoría de Seguridad Delta OWASP Top 10 — Sprint 9 y Sprint 10 (V32–V59)"
category: "security"
sprint: 10
tags:
  - security
  - owasp
  - devsecops
  - spotbugs
  - trivy
  - gitleaks
  - anti-xss
  - anti-idor
  - rate-limit
  - sprint-10
last_updated: "2026-12-22"
status: "verified"
---

# 🛡️ Auditoría de Seguridad Delta OWASP Top 10 — Sprint 9 & Sprint 10 (`TASK-1040`)

> **Alcance Auditado (Delta post Sprint 8):** `HEAD develop` (`V32`–`V59`), cubriendo Reportería v2 (AST / WYSIWYG / ESC-POS), Personal/Horarios/Compensación (`PB-109`/`PB-110`), Analytics (`/api/v1/reports/*`), Gobernanza de Ciclo de Vida & Papelera (`PB-105`), Motor Agnóstico de Correo (`ADR-0042` / `TASK-1033`), Recuperación de Contraseña & Bienvenida (`TASK-1034`), Versión Pública (`TASK-1064`), Vencimientos en Kiosco (`TASK-1067`), Cámara WebP de Socios (`TASK-1068`), Hardening Edge/Tomcat (`BUG-1019`/`TASK-1036`), Rate Limiting adaptativo & Auditoría particionada (`ADR-0036`).
> **Referencia base:** [Auditoría OWASP Sprint 8 (`V1`–`V31`)](./owasp_sprint8_audit.md).

---

## 1. Resumen Ejecutivo de Herramientas DevSecOps Ejecutadas

| Control / Herramienta | Comando / Entorno Ejecutado | Resultado Verificado | Estado |
| :--- | :--- | :--- | :---: |
| **Detección de Secretos (Git & History)** | `gitleaks git . --config=/repo/.gitleaks.toml` (Docker, `318` commits) | `0` secretos o `.env`/llaves privadas versionadas; allowlist limpio para falso positivo histórico `tecton_kiosk_ui_prefs_v1` (`3443dc29`) | ✅ **PASS** |
| **Hardening de Contenedores** | `./scripts/security/run-security-scan.sh --full` | `USER` non-root verificado en `backend/Dockerfile`, `frontend/Dockerfile` y `backoffice-frontend/Dockerfile` | ✅ **PASS** |
| **SAST Backend Java 25** | `./mvnw -B compile spotbugs:check -Psecurity` (`733` fuentes) | `BugInstance size is 0`, `Error size is 0`, `0` hallazgos bloqueantes SpotBugs + FindSecBugs | ✅ **PASS** |
| **SCA Dependencias ERP (`npm`)** | `cd frontend && npm audit --omit=dev --audit-level=high` | `found 0 vulnerabilities` (sin vulns HIGH/CRITICAL en producción) | ✅ **PASS** |
| **SCA Dependencias Backoffice (`npm`)** | `cd backoffice-frontend && npm audit --omit=dev --audit-level=high` | `found 0 vulnerabilities` (sin vulns HIGH/CRITICAL en producción) | ✅ **PASS** |
| **Trivy FS + Misconfig** | `trivy fs --offline-scan --scanners vuln,misconfig --severity HIGH,CRITICAL --ignore-unfixed` | `0` vulns HIGH/CRITICAL en `backend/pom.xml` (incluye `tomcat.version=11.0.29` de `BUG-1019`), `package-lock.json` (x2), `.deps.json` (x2); `0` misconfigs en Dockerfiles y Terraform | ✅ **PASS** |
| **Límites Modulares & Suite Completa** | `RestaurantModularityTests` (`4/4`) + suites Java/Angular/React | `426` `@Test` Backend, `89` specs / `731` tests ERP, `19` archivos / `45` tests Backoffice | ✅ **PASS** |

---

## 2. Auditoría Manual del Delta por Vector de Riesgo

### 2.1 XSS y Ejecución de Plantillas (Reportería v2, WYSIWYG, ESC/POS y Motor de Correo)
- **Intérprete AST de Comprobantes (`frontend/src/app/core/reporting/template-engine.ts`):**
  - Libre de `eval` y `new Function`. Las variables `{{var}}` se escapan con `escapeTemplateHtml()` y la salida final pasa por `sanitizeRenderedHtml()` (`ReportPrintService.sanitizeHtml()`), removiendo tags y atributos peligrosos.
- **Previsualizaciones `<iframe>` (`reporting-templates.component.html`, `pos.component.html`, `MailPage.tsx`):**
  - Las 7 instancias de `[srcdoc]` / `srcDoc` operan con el atributo restrictivo `sandbox=""` (sin `allow-scripts`, `allow-same-origin` ni navegación top-level).
- **Motor de Plantillas de Correo (`SafeMailTemplateRenderer.java`):**
  - Catálogo cerrado SSOT (`MailTemplateCatalog`: `TEST_EMAIL`, `AUTH_PASSWORD_RESET`, `ONBOARDING_WELCOME`). Solo admite `{{var}}` y `{{#if var}}...{{/if}}` (cero SSTI), escapa valores HTML, sanitiza cabeceras de asunto contra inyección CRLF y restringe enlaces (`resetUrl`, `loginUrl`) a esquemas `https://` o `http://localhost` validados por `URI`.
- **Hallazgo y Remediación Inmediata (`EscPosEncoderService.parseHtmlRoot`):**
  - *Hallazgo:* Al convertir HTML personalizado a bytes térmicos ESC/POS, `parseHtmlRoot(html)` asignaba `document.createElement('div').innerHTML = html` en el documento activo del navegador, lo que podría disparar handlers inline (`onerror`) al pre-parsear DOM aunque `walkDomNode` omitiera `script`/`img`/`svg`.
  - *Corrección (`TASK-1040`):* Migrado a `new DOMParser().parseFromString(html, 'text/html').body` (con fallback `document.implementation.createHTMLDocument('')`), garantizando parsing estrictamente inerte sin ejecución de scripts ni handlers, verificado en `esc-pos-encoder.service.spec.ts`.

### 2.2 IDOR, Autorización RBAC y Aislamiento Multi-Tenant (`V32`–`V59`)
- **Staff, Horarios, Compensación y Papelera (`StaffController`, `SchedulingController`, `CompensationController`, `RecycleBinController`):**
  - Todos derivan `tenantId` exclusivamente de `TenantContextHolder.getRequiredTenantId()` (JWT verificado) con anotaciones `@PreAuthorize` granulares (`staff:*`, `scheduling:*`, `compensation:*`, `*:delete` solo `ADMIN_TENANT`/`SUPERADMIN`).
- **Analytics (`/api/v1/reports/*`, `AnalyticsReportController` & `AnalyticsReportService`):**
  - Aunque el endpoint acepta `branchId`, `customerId` y `coachId`, `resolveBranchId(tenantId, requestedBranchId)` valida pertenencia contra `branchPublicApi.getBranchById(tenantId, requestedBranchId)` y todas las consultas filtran por `tenantId` del JWT, previniendo enumeración o acceso cross-tenant.
- **Clientes y Fotos WebP (`CustomerController`, `MediaStorageServiceImpl`, `LocalStorageStrategy`):**
  - `POST /api/v1/customers/{customerId}/photo` (`TASK-1068`) verifica existencia en `(customerId, tenantId)` antes de almacenar, valida tipo MIME real/tamaño máximo mediante `MediaValidationSupport.validateDishImage` y normaliza rutas evitando *path traversal* (`targetFile.startsWith(targetDir)`).

### 2.3 Rate Limiting, Recuperación de Contraseña, Versión Pública y Secretos
- **Recuperación de Contraseña y Bienvenida (`PasswordResetService`, `AuthController`, `AuthRateLimitFilter`):**
  - `POST /api/v1/auth/forgot-password` aplica anti-enumeración estricta (siempre `200 OK` con mensaje genérico), genera tokens opacos `SecureRandom` de `48` bytes y almacena únicamente el hash **SHA-256** (`token_hash`) con expiración de `30` minutos. Al restablecer, revoca todas las sesiones activas y limpia `mustChangePassword`. Los cuerpos sensibles (`AUTH_PASSWORD_RESET`) se marcan `contains_secret = true` (`[CONTENIDO_SENSIBLE_REDACTADO]` en estados terminales y prohibido su reenvío en Backoffice).
  - Ambos endpoints (`/forgot-password` por IP/hora y `/reset-password` por IP/minuto) están protegidos por `AuthRateLimitFilter` (Caffeine) devolviendo HTTP `429` + `Retry-After` y registrando auditoría inmediata (`ImmediateSecurityAuditEvent`).
- **Cifrado de Credenciales SMTP (`MailCredentialCrypto`):**
  - Llave SMTP cifrada en reposo con **AES-256-GCM** (IV aleatorio por escritura) sin retorno en claro al frontend Backoffice.
- **Endpoint de Versión y Kiosco (`TASK-1064`, `TASK-1067`):**
  - `GET /api/v1/public/version` devuelve únicamente `{ version, commit }` (commit truncado a 7 caracteres) sin datos de runtime ni dependencias. `CheckInResultDto.activePlans` (`TASK-1067`) expone solo etiqueta comercial, fecha límite y saldo para tarjetas activas/vencidas ya consultadas en el check-in autorizado.

---

## 3. Seguimiento Diferido y Excepciones Documentadas

- **`TASK-1063` (Excepción temporal `.trivyignore`):** Se mantienen documentadas con expiración `2027-01-18` las excepciones sobre `CVE-2026-124747` y `CVE-2026-38754` (`busybox` en base `alpine 3.24 aarch64`) hasta que Alpine publique `1.37.0-r35+` y se migre `nginxinc/nginx-unprivileged` $\rightarrow$ `nginx/nginx-unprivileged`.
- **Operación manual Post-Go-Live:** Rotar/retirar credenciales temporales S3 en archivo local no versionado `oci.md` tras completar el corte `v1.0.0`.
