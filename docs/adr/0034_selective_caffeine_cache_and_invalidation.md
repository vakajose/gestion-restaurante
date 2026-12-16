---
title: "ADR-0034: Caché Selectivo Multi-Tenant (Spring Cache + Caffeine) e Invalidación AFTER_COMMIT"
category: "adr"
tags:
  - adr
  - architecture
  - performance
  - caching
  - caffeine
  - multi-tenant
last_updated: "2026-11-25"
status: "accepted"
---

# ADR-0034: Caché Selectivo Multi-Tenant (`Spring Cache + Caffeine`) e Invalidación `AFTER_COMMIT`

## Contexto

Durante la auditoría previa al Sprint 9 se identificaron rutas calientes ejecutadas en cada petición HTTP o renderizado de POS/Catálogo que consultaban repetidamente PostgreSQL o utilizaban tres `ConcurrentHashMap` en memoria sin cota ni métricas (`ParameterCacheService`, `PlatformSettingsServiceImpl`, `TenantEntitlementServiceImpl`). Asimismo:
1. `TenantConfigServiceImpl` y `BranchConfigServiceImpl` presentaban llamadas internas (`this.getString(...)`) susceptibles de omitir futuros proxies AOP.
2. `JwtAuthenticationFilter` validaba propiedad de sucursal mediante consultas directas en BD por request.
3. Las lecturas base de catálogo y permisos RBAC (`RolePermissionService`) generaban presión repetitiva de lectura, mientras que el inventario (Kardex/stock), cupos en vivo (`ShiftMenuItem`), caja y futuras asistencias de gimnasio (`GYM`) requieren consistencia transaccional estricta y **jamás** deben servirse desde caché.

## Decisión

Se adopta **`spring-boot-starter-cache` con Caffeine** como proveedor único en memoria acotado (`CacheConfig`), bajo las siguientes reglas inviolables:

1. **Cachés acotados y observables (`recordStats()`):** Todas las cachés operan con `maximumSize`, TTL corto y `recordStats()` exportado a Micrometer (`11` cachés nombradas en `CacheConfig`). Se reemplazan los tres `ConcurrentHashMap` sin cota (`ParameterCacheService`, `PlatformSettingsServiceImpl`, `TenantEntitlementServiceImpl`).
2. **Claves compuestas multi-tenant obligatorias y prohibición de `allEntries = true`:** Toda caché de datos de inquilino usa clave explícita que incluye `tenantId` (y `branchId` / parámetros aplicables). Queda estrictamente prohibido usar `allEntries = true` para evitar que mutaciones de un restaurante/sucursal invaliden la caché de los demás.
3. **Invalidación estricta post-commit (`AFTER_COMMIT`):** Toda escritura publica eventos de dominio o invoca `CacheEvictionSupport` registrando la expulsión mediante `TransactionSynchronizationManager` / `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`, evitando invalidaciones prematuras ante rollbacks o lecturas sucias entre hilos concurrentes.
   - `BranchChangedEvent` -> `BranchOwnershipCacheService` (respaldado por `BranchRepository.existsByTenantIdAndId`).
   - `RolePermissionsChangedEvent` -> `RolePermissionService`.
   - `CatalogCacheInvalidatedEvent` & `InventoryCostChangedEvent` -> `CatalogCacheSupport` para lecturas base inmutables en `CatalogServiceImpl` (menú base activo, combos activos, grupos de modificadores, costos base).
4. **Solo DTOs/Records inmutables y exclusiones obligatorias:** Nunca se cachean entidades JPA administradas por Hibernate (`@Version`/lazy proxies). Se prohíbe explícitamente cachear stock/Kardex (`modules.inventory`), cupos de turno en vivo (`ShiftMenuItem`, `BranchServiceSession`), órdenes (`modules.pos`), caja (`modules.finance`) ni futuros registros de asistencia o aforos (`GYM`).
5. **Consultas ligeras (`existsByIdAndTenantId` / `getReferenceById`):** Las validaciones puras de existencia utilizan `existsByIdAndTenantId` sin hidratar entidades completas.

## Consecuencias

### Positivas
- Eliminación de crecimiento de memoria sin cota en servicios núcleo.
- Reducción significativa de consultas repetitivas de configuración, validación de sucursal, permisos RBAC y catálogo base sin sacrificar aislamiento multi-tenant ni consistencia ACID.
- Visibilidad real de *hit/miss ratio* y expulsiones por caché vía Micrometer.

### Riesgos y Mitigaciones
- *Riesgo:* Caché obsoleta tras una actualización si una ruta nueva omite emitir el evento de invalidación.
- *Mitigación:* TTL corto de respaldo en `CacheConfig`, invalidación centralizada vía eventos en cada caso de uso de escritura, y pruebas de integración dedicadas (`SelectiveCaffeineCacheIntegrationTest`) que verifican hit/evict y no contaminación cruzada entre tenants.

## Referencias

- [backend/src/main/java/com/restaurant/app/core/common/CacheConfig.java](../../backend/src/main/java/com/restaurant/app/core/common/CacheConfig.java)
- [backend/src/main/java/com/restaurant/app/core/common/CacheEvictionSupport.java](../../backend/src/main/java/com/restaurant/app/core/common/CacheEvictionSupport.java)
- [backend/src/main/java/com/restaurant/app/modules/catalog/internal/CatalogCacheSupport.java](../../backend/src/main/java/com/restaurant/app/modules/catalog/internal/CatalogCacheSupport.java)
- [backend/src/test/java/com/restaurant/app/core/common/SelectiveCaffeineCacheIntegrationTest.java](../../backend/src/test/java/com/restaurant/app/core/common/SelectiveCaffeineCacheIntegrationTest.java)

## Documentos Relacionados

- [ADR-0001: Arquitectura Spring Modulith](./0001_spring_modulith_monolith.md)
- [ADR-0030: Aislamiento de Catálogo por Sucursal](./0030_catalog_branch_isolation_by_default.md)
- [02. Especificación Técnica de Backend](../sdd/02_backend_spec.md)

---

## Extensión Sprint 10 (`PB-102` — Caché de Menús Dinámicos, Programas y Permisos Efectivos)

> **Estado:** **Implementada y verificada** (`TASK-1047`, `376` `@Test` Backend / SpotBugs `0` / `0` queries SQL en warm cache via `MenuAndRbacCacheIntegrationTest`).

1. **Retiro de `ensureSeeded()` del hot-path:** `ProgramRegistryService.ensureSeeded()` pasa a ejecutarse una única vez al arranque (`ApplicationReadyEvent` + bandera en memoria); las lecturas quedan estrictamente `@Transactional(readOnly = true)`.
2. **5 Nuevas Cachés Acotadas en `CacheConfig` (`recordStats()`, DTOs/Sets inmutables, cero `allEntries = true` por tenant):**
   - `systemPrograms` (`"ALL"`, máx. `10`, TTL `30m`)
   - `verticalPrograms` (`verticalCode`, máx. `20`, TTL `15m`)
   - `verticalProfiles` (`verticalCode`, máx. `20`, TTL `15m`)
   - `tenantVerticalProfile` (`tenantId`, máx. `2_000`, TTL `5m` — árbol de menú, capacidades y programas efectivos)
   - `tenantEffectivePermissions` (`tenantId`, máx. `2_000`, TTL `5m` — respaldo de `TenantEffectivePermissionsPort`)
3. **Invalidación Estricta `AFTER_COMMIT`:** Al guardar `tenant_program_overrides` / `tenant_menu_overrides` (Backoffice) se evictan puntualmente las claves de `tenantId` + publica `RolePermissionsChangedEvent(tenantId, null)`. Al guardar plantilla o programas de rubro (`vertical_profiles`, `vertical_programs`), se evicta el rubro afectado y los `tenantId` pertenecientes a ese rubro.
4. **Intersección RBAC ante `REVOKE` de Programas (`AuthService`):** Al autenticar (`login`) o renovar (`refresh`), los permisos de rol (`RolePermissionService`) se intersecan con `TenantEffectivePermissionsPort.resolveAllowedPermissionsForTenant(tenantId)` para impedir permisos huérfanos tras revocar un programa en Backoffice.
5. **Validación Condicional HTTP (`ETag` / `304 Not Modified`):** `GET /api/v1/company/vertical-profile` expone `ETag` derivado del `VerticalProfileDto` cacheado para devolver `304` en recargas sin cambios.
