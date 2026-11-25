---
title: "ADR-0035: Sesión Segura HttpOnly + Access Token en RAM con Salvaguardas POS Offline y Kiosko GYM"
category: "adr"
tags:
  - adr
  - security
  - authentication
  - cookies
  - offline
  - kiosk
last_updated: "2026-11-25"
status: "accepted"
---

# ADR-0035: Sesión Segura (`HttpOnly` Cookie + Access Token en RAM) con Salvaguardas POS Offline y Kiosko `GYM`

## Contexto

Anteriormente, tanto el ERP Angular como el Backoffice React persistían el *Access Token* y/o *Refresh Token* en `localStorage`, exponiéndolos ante cualquier vector XSS en la sesión del navegador. Sin embargo, migrar de forma ingenua a "solo RAM" rompería dos casos operativos críticos del negocio:
1. **POS Offline (`ADR-0003`):** Si un cajero recarga la pestaña (`F5`) durante un corte de internet (`status === 0`), el Access Token en RAM desaparece y `/refresh` no puede contactar al servidor, por lo que expulsarlo a `/auth/login` bloquearía las ventas locales respaldadas por Dexie.js.
2. **Terminales Permanentes Kiosko `GYM` (`access:checkin_kiosk`):** Las terminales de recepción/asistencia en gimnasio deben permanecer activas indefinidamente sin cerrarse tras 15–30 minutos de inactividad visual mientras exista conectividad.

## Decisión

Se adopta un modelo híbrido de doble aplicación:

1. **Backend (`RefreshTokenCookieHelper` + Controladores Auth):**
   - `AuthController`, `OnboardingController` y `PlatformAuthController` emiten el *Refresh Token* en cookie `HttpOnly` (`Set-Cookie` con `SameSite` configurable y `Secure: true` activo en perfiles `staging` y `prod` mediante `app.security.cookies.{secure,same-site,domain}`) y lo limpian explícitamente en `/logout`.
   - `/refresh` y `/logout` priorizan la cookie `HttpOnly`, manteniendo fallback opcional en el body JSON únicamente para clientes no navegador o pruebas de integración API heredadas.
   - Los endpoints de mutación de sesión exigen el header `X-Requested-With: XMLHttpRequest` en los clientes web como defensa adicional anti-CSRF junto con `SameSite`.

2. **Backoffice SaaS React (`backoffice-frontend`):**
   - Estándar estricto sin modo offline: `tokenStorage.ts` almacena el Access Token exclusivamente en RAM (purgando llaves legadas en `localStorage` al arranque).
   - `httpClient.ts` opera con `credentials: 'include'`, header `X-Requested-With` y `tryBootstrapSession()` en `AuthProvider` para hidratar la sesión vía cookie `HttpOnly` al recargar (`F5`).

3. **ERP Angular (`frontend`) con Salvaguardas POS Offline y Kiosko `GYM`:**
   - `AuthService` mantiene el JWT Access Token **únicamente** en un Signal en RAM (`0` tokens JWT en `localStorage`).
   - Se conserva un marcador no sensible de sesión offline (`AUTH_OFFLINE_SESSION_KEY`) y perfil básico de UI para permitir operar la cola Dexie tras un `F5` sin red (`status === 0`) en `authInterceptor`, restaurando la sesión real automáticamente al recuperar conectividad (`attemptSilentRecoveryOnOnline()`).
   - `IdleTimerService` expone `KIOSK_EXEMPT_PERMISSION = 'access:checkin_kiosk'`, `isKioskExempt`, `setKioskExemption()` y `evaluateKioskExemption()`; acoplado a `enableKioskKeepAlive()` / `disableKioskKeepAlive()` en `AuthService` para ejecutar *silent refresh* continuo en terminales Kiosko mientras haya red.

## Consecuencias

### Positivas
- Zero tokens JWT (ni access ni refresh) expuestos a `localStorage` en ambas aplicaciones web.
- Continuidad garantizada para recargas offline del POS sobre Dexie.js (`ADR-0003`).
- Base lista en `AuthService` y `IdleTimerService` para el futuro módulo `GYM` (`/gym/kiosk`) sin requerir cambios de contrato en Track 9B.

### Riesgos y Mitigaciones
- *Riesgo:* Ambientes HTTP locales sin TLS (`http://localhost` / `testing-local`) fallarían cookies con `Secure=true`.
- *Mitigación:* `app.security.cookies.secure` se parametriza por perfil (`false` en `dev`/`test`/`testing-local` y `true` en `staging`/`prod`).

## Referencias

- [backend/src/main/java/com/restaurant/app/core/security/internal/RefreshTokenCookieHelper.java](../../backend/src/main/java/com/restaurant/app/core/security/internal/RefreshTokenCookieHelper.java)
- [frontend/src/app/core/services/auth.service.ts](../../frontend/src/app/core/services/auth.service.ts)
- [frontend/src/app/core/interceptors/auth.interceptor.ts](../../frontend/src/app/core/interceptors/auth.interceptor.ts)
- [frontend/src/app/core/services/idle-timer.service.ts](../../frontend/src/app/core/services/idle-timer.service.ts)
- [backoffice-frontend/src/services/httpClient.ts](../../backoffice-frontend/src/services/httpClient.ts)
- [backoffice-frontend/src/services/tokenStorage.ts](../../backoffice-frontend/src/services/tokenStorage.ts)

## Documentos Relacionados

- [ADR-0003: Offline-First Dexie Sync](./0003_offline_first_dexie_sync.md)
- [ADR-0011: Ciclo de Vida de Sesión y Silent Refresh](./0011_session_lifecycle_and_silent_refresh.md)
- [03. Especificación Técnica de Frontend](../sdd/03_frontend_spec.md)
