---
title: "ADR-0036: Rate Limiting Adaptativo sobre Caffeine y Auditoría core.audit Particionable"
category: "adr"
tags:
  - adr
  - security
  - rate-limiting
  - audit
  - postgresql
  - partitioning
last_updated: "2026-11-25"
status: "accepted"
---

# ADR-0036: Rate Limiting Adaptativo sobre Caffeine y Auditoría `core.audit` Particionable

## Contexto

Para elevar la postura OWASP (A07 Fallos de Identificación/Autenticación y A09 Registro y Monitoreo Insuficientes) sin introducir dependencias externas pesadas ni cuellos de botella transaccionales:
1. Los endpoints públicos de alto costo criptográfico (Argon2id en `/login`, `/refresh`, `/onboarding`, `/check-slug`) carecían de limitación de tasa configurable en caliente desde Backoffice, y una limitación naive solo por IP bloquearía sucursales enteras detrás de NAT compartida.
2. Los eventos críticos de seguridad y negocio requerían persistencia desacoplada por eventos Spring Modulith y una tabla diseñada para alto volumen histórico en PostgreSQL 16.

## Decisión

### 1. Rate Limiting Adaptativo Nativo (`RateLimiterPort` + `CaffeineRateLimiterAdapter`)
- Se implementa un adaptador nativo de ventana fija sobre **Caffeine** tras la interfaz `RateLimiterPort` (en lugar de `bucket4j-core`), evitando dependencias adicionales en el classpath y permitiendo recarga inmediata al modificar las 6 claves `security.rate_limit.*` en `platform_settings` (`V33__rate_limiting_platform_settings.sql`) desde `PlatformSettingsPage` en Backoffice (con fallback por defecto en `application.yml`).
- `AuthRateLimitFilter` (registrado en `SecurityConfig` y `BackofficeSecurityConfig`, con `CachedBodyHttpServletRequest` para inspección no destructiva del cuerpo) aplica una doble cubeta:
  - **Clave compuesta `(IP + identificador normalizado/tenant)`** mediante `ClientIpResolver` (confiando únicamente en `request.getRemoteAddr()` tras `server.forward-headers-strategy: framework` y `internal-proxies`) para detener ataques de fuerza bruta por cuenta sin afectar otras cajas en la misma IP.
  - **Umbral amplio por IP** contra abuso masivo distribuido.
- Al excederse cualquier umbral, retorna `HTTP 429 Too Many Requests` (RFC 7807 `ProblemDetail`) con header `Retry-After` y emite auditoría inmediata.

### 2. Auditoría Desacoplada `core.audit` y Particionamiento Mensual (`V34`)
- Se crea el módulo `core.audit` (`api` + `internal`) con doble canal:
  - `TenantAuditEvent`: consumido vía `@ApplicationModuleListener` + `@Async` para operaciones de negocio/RBAC tras commit (`ROLE_*`, `USER_*`, `LOGIN_SUCCESS`, `ORDER_CANCELLED`).
  - `ImmediateSecurityAuditEvent`: consumido vía `@EventListener @Async` y persistido por `TenantAuditWriter` en `Propagation.REQUIRES_NEW` para asegurar registro incluso cuando el flujo emisor lanza excepción y hace rollback (`LOGIN_FAILED`, `SUSPICIOUS_TOKEN_REUSE_DETECTED`, `RATE_LIMIT_EXCEEDED`).
- `V34__tenant_audit_logs_partitioned.sql` crea `tenant_audit_logs` como tabla particionada por rango mensual (`PARTITION BY RANGE (created_at)`) con llave primaria compuesta `(id, created_at)`, índice `(tenant_id, created_at DESC)`, función SQL `ensure_tenant_audit_log_partition(DATE)`, particiones mensuales iniciales + partición `DEFAULT`, y tarea programada (`TenantAuditPartitionMaintenanceService`, `@EnableScheduling`).

## Consecuencias

### Positivas
- Protección contra fuerza bruta en Argon2id ajustable en caliente desde Backoffice sin reiniciar el backend ni dañar sucursales tras NAT.
- Arquitectura desacoplada vía `RateLimiterPort` que permitiría enchufar Redis en el futuro si se escala a múltiples réplicas horizontales.
- Trazabilidad forense garantizada incluso ante rollbacks transaccionales, sobre una tabla preparada para retención por `DROP TABLE` de particiones mensuales.

### Riesgos y Mitigaciones
- *Riesgo:* Estado de ventanas de rate limit en Caffeine es local a la instancia JVM.
- *Mitigación:* Aceptable para la topología actual de nodo único; documentado en `RateLimiterPort` para futura sustitución distribuida. En perfiles `test` se desactiva por defecto (`enabled: false` en `application-test.yml`) salvo activación explícita en pruebas dedicadas.

## Referencias

- [backend/src/main/resources/db/migration/V33__rate_limiting_platform_settings.sql](../../backend/src/main/resources/db/migration/V33__rate_limiting_platform_settings.sql)
- [backend/src/main/resources/db/migration/V34__tenant_audit_logs_partitioned.sql](../../backend/src/main/resources/db/migration/V34__tenant_audit_logs_partitioned.sql)
- [backend/src/main/java/com/restaurant/app/core/security/ratelimit/CaffeineRateLimiterAdapter.java](../../backend/src/main/java/com/restaurant/app/core/security/ratelimit/CaffeineRateLimiterAdapter.java)
- [backend/src/main/java/com/restaurant/app/core/security/ratelimit/AuthRateLimitFilter.java](../../backend/src/main/java/com/restaurant/app/core/security/ratelimit/AuthRateLimitFilter.java)
- [backend/src/main/java/com/restaurant/app/core/audit/internal/TenantAuditEventListener.java](../../backend/src/main/java/com/restaurant/app/core/audit/internal/TenantAuditEventListener.java)
- [backend/src/main/java/com/restaurant/app/core/audit/internal/TenantAuditPartitionMaintenanceService.java](../../backend/src/main/java/com/restaurant/app/core/audit/internal/TenantAuditPartitionMaintenanceService.java)

## Documentos Relacionados

- [02. Especificación Técnica de Backend](../sdd/02_backend_spec.md)
- [04. Esquema de Base de Datos](../sdd/04_database_schema.md)
- [Inventario Maestro de Pruebas](../testing/inventario_de_pruebas.md)
