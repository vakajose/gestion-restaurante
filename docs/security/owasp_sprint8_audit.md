---
title: "Auditoría de Seguridad OWASP Top 10 — Sprint 8 (Release v2 Pre-Staging)"
category: "security"
sprint: 8
tags:
  - security
  - owasp
  - devsecops
  - spotbugs
  - anti-ssrf
  - anti-xss
  - sprint-8
last_updated: "2026-11-21"
status: "verified"
---

# 🛡️ Auditoría de Seguridad OWASP Top 10 — Sprint 8 (`TASK-806`)

> **Alcance Auditado:** Rama `feat/sprint-8` (Backend Java 25 / Spring Boot 4.1 / Spring Modulith 2.1, Frontend ERP Angular 22, Backoffice SaaS React 19, Dockerfiles y migraciones Flyway `V1`–`V31`).

---

## 1. Resumen Ejecutivo de Herramientas DevSecOps Ejecutadas

| Control / Herramienta | Comando Ejecutado | Resultado Verificado | Estado |
| :--- | :--- | :--- | :---: |
| **Detección de Secretos (Git & History)** | `./scripts/security/run-security-scan.sh --quick` (`gitleaks` Docker) | `195 commits scanned`, `0` secretos o `.env`/llaves versionadas | ✅ **PASS** |
| **Hardening de Contenedores** | `./scripts/security/run-security-scan.sh --quick` (Dockerfiles) | Non-root verified en `backend/`, `frontend/`, `backoffice-frontend/` | ✅ **PASS** |
| **SAST Java / FindSecBugs** | `cd backend && ./mvnw -B test-compile spotbugs:check -Psecurity` | `BugInstance size is 0`, `Error size is 0` en 438 fuentes | ✅ **PASS** |
| **SCA Dependencias ERP (`driver.js`, etc.)** | `cd frontend && npm audit --omit=dev --audit-level=high` | `found 0 vulnerabilities` | ✅ **PASS** |
| **SCA Dependencias Backoffice** | `cd backoffice-frontend && npm audit --omit=dev --audit-level=high` | `found 0 vulnerabilities` | ✅ **PASS** |
| **Límites Modulares ArchUnit** | `RestaurantModularityTests` (`./mvnw test`) | `4` tests en verde (`0` ciclos, `inventory ↔ catalog` desacoplado) | ✅ **PASS** |

---

## 2. Evaluación por Categoría OWASP Top 10 (2021)

### A01:2021 — Broken Access Control (Anti-IDOR & Aislamiento Multi-Tenant)
- **Perfiles Verticales y Guía Inicial (`TASK-801` / `TASK-804`):**
  - `GET /api/v1/company/vertical-profile` y `GET/PUT /api/v1/company/onboarding-guide` derivan `tenantId` y `userId` exclusivamente del JWT validado en `TenantContextHolder` — jamás aceptan identificadores de tenant o usuario desde query params o request body (eliminando riesgo IDOR).
  - Verificado en `OnboardingIntegrationTests.onboardingGuideProgressPersistenceAndTenantIsolation()`: usuarios sin token reciben HTTP `401`, y el progreso persistido para el Tenant A nunca es visible ni modificable por el Tenant B.
- **Control Plane Backoffice:** Segregación estricta por audiencia JWT `platform-backoffice` y rutas `SUPERADMIN`.

### A02:2021 — Cryptographic Failures
- Contraseñas de administradores y operadores hasheadas mediante **Argon2id**; refresh tokens hashed en **SHA-256**; tokens firmados con HMAC-SHA256. Cero llaves o secretos en historial Git (`gitleaks` limpio sobre 195 commits).

### A03:2021 — Injection & XSS (Cross-Site Scripting)
- **Wiki In-App ERP y Backoffice (`TASK-805`):**
  - El parser `parseWikiMarkdown()` (`frontend/src/app/features/wiki/wiki-markdown.parser.ts`) transforma Markdown en un AST tipado (`WikiBlock`) renderizado estrictamente mediante interpolación Angular `{{ seg.text }}` — **cero `[innerHTML]`** y **cero `dangerouslySetInnerHTML`** en React (`WikiPage.tsx`).
  - Verificado mediante `wiki-markdown.parser.spec.ts` y `wiki.component.spec.ts` ante payloads `<script>alert("xss")</script>` y `<img src=x onerror=alert(1)>`.
- **Sanitización de claves en `V31` (`TASK-804`):**
  - `CompanyServiceImpl.sanitizeStepKeys()` valida cada hito contra el patrón estricto `^[a-z0-9_-]{1,64}$` (máx. `20` ítems), rechazando payloads con HTML/scripts con HTTP `400 Bad Request` (probado en `OnboardingIntegrationTests`).
- **Impresión HTML (`ReportPrintService`):** Escape explícito de entidades HTML sobre campos dinámicos en tickets.

### A04:2021 — Insecure Design
- **Bloqueo de Verticales `COMING_SOON`:** El registro público (`/api/v1/auth/onboarding`) y backoffice validan `BusinessVertical.enabled == true`, rechazando explícitamente intentos de registro para `RETAIL` y `GYM` con HTTP `400` (`OnboardingIntegrationTests.publicVerticalsAndLightOnboardingWithSampleDailyMenu`).
- **Desacoplamiento Estructural:** `ConsumptionResolverPort` en `core.inventory.api` elimina fugas de dominio entre `inventory` y `catalog` (`RestaurantModularityTests.inventoryShouldNotDependOnCatalogDirectly`).

### A05:2021 — Security Misconfiguration
- Parámetro `reporting.tcp_printing_enabled` inicializado en `false` por defecto en el catálogo de configuración (`SystemParameterCatalogTest` con 24 parámetros validados).
- Contenedores Docker configurados explícitamente como usuarios non-root verificados en `run-security-scan.sh --quick`.

### A06:2021 — Vulnerable and Outdated Components
- La incorporación de `driver.js` (`^1.14.0`) y las dependencias productivas de Angular 22 y React 19 reportan `0` vulnerabilidades altas/críticas vía `npm audit --omit=dev --audit-level=high`.

### A07:2021 — Identification and Authentication Failures
- El nuevo flujo Split-Screen (`/onboarding` y `/auth/login`, `TASK-807`) preserva confirmación explícita de contraseña en modal discreto, detección segura de `/t/:slug`, y expiración/rotación JWT estándar sin credenciales en URLs.

### A08:2021 — Software and Data Integrity Failures
- Migraciones Flyway estrictamente incrementales (`V30`, `V31`) sin alteración de scripts previos (`V1`–`V29`), y outbox transaccional de eventos Spring Modulith.

### A09:2021 — Security Logging and Monitoring Failures
- Errores de validación, rechazos anti-SSRF y mutaciones administrativas registran trazas limpias sin exponer stacktraces al cliente (`GlobalExceptionHandler` RFC 7807) ni secretos en logs.

### A10:2021 — Server-Side Request Forgery (SSRF)
- **Puente Térmico LAN/TCP (`POST /api/v1/reporting/print/tcp`, `TASK-803`):**
  - `TcpPrinterClientService` exige `reporting.tcp_printing_enabled = true`, valida longitud máxima de payload binario (`<= 64 KB`), restringe estrictamente puertos a **`9100–9109`**, resuelve IP y **bloquea toda dirección pública, multicast o link-local/cloud metadata (`169.254.0.0/16`)**, aceptando únicamente direcciones privadas locales RFC1918 (`site-local`) o loopback controlado.
  - Verificado en `TcpPrinterClientServiceTest`: rechaza `169.254.169.254:9100`, `8.8.8.8:9100` y puertos arbitrarios como `:22` (`SSH`).
