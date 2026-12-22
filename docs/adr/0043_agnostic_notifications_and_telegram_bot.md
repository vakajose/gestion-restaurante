---
title: "ADR-0043: Puerto Agnóstico de Notificaciones Operativas y Canal Telegram Bot API"
category: "adr"
adr_number: "0043"
status: "accepted"
date: "2026-12-22"
tags:
  - notifications
  - telegram
  - event-driven
  - outbox
  - backoffice
  - security
  - sprint-11
---

# ADR-0043: Puerto Agnóstico de Notificaciones Operativas y Canal Telegram Bot API

## Contexto

Tras implementar el motor agnóstico de correo transaccional ([ADR-0042](./0042_agnostic_event_driven_transactional_mail_and_housekeeping.md) / `core.mail`), los flujos críticos de identidad (`AUTH_PASSWORD_RESET`, `ONBOARDING_WELCOME`) quedan cubiertos por **Brevo** (cuota gratuita de 300 correos/día). Sin embargo, las alertas operativas en tiempo real (cierres de caja, anulaciones, incidentes de plataforma) no deben consumir cuota de correo ni depender de bandejas de entrada que el dueño o supervisor rara vez monitorea en vivo.

En **Sprint 10 (`TASK-1035` / `PB-107`)** se completa exclusivamente la **Fase 1–2 (Análisis y Diseño)**, dejando la **implementación planificada para Sprint 11** con un alcance inicial básico, seguro y extensible.

## Decisión

1. **Módulo agnóstico `core.notifications` orientado a eventos (Spring Modulith):**
   - Los módulos emisores (`modules.finance`, `modules.pos`, `modules.backoffice`, `modules.inventory`, `modules.subscriptions`) publican `NotificationRequestedEvent` (`tenantId`, `branchId?`, `eventType`, `targetUserIds` / `audience`, `variables`, `idempotencyKey`) sin acoplarse a Telegram ni a ningún canal externo.
   - `NotificationChannelStrategy` define el puerto intercambiable con dos implementaciones iniciales:
     - `NOOP`: entornos `dev`/`test` (registro estructurado en BD sin tráfico saliente).
     - `TELEGRAM_BOT`: llamadas directas con `RestClient` hacia `https://api.telegram.org/bot<token>/sendMessage` (`parse_mode=HTML`), sin SDKs externos pesados.
   - La arquitectura queda preparada para añadir futuros canales (WhatsApp, Web Push, Webhook Slack/Discord) implementando el mismo contrato.

2. **Patrón Outbox ACID + Virtual Threads (paridad con `ADR-0042`):**
   - `@EventListener` persiste el mensaje `QUEUED` en `notification_messages` dentro de la transacción de origen (respetando `idempotency_key`) y registra `TransactionSynchronization.afterCommit` para despachar de forma asíncrona en Virtual Threads (`@Async`).
   - Reintentos con backoff exponencial configurables desde Backoffice y auditoría por intento en `notification_delivery_attempts`.
   - **Fail-safe estricto:** un fallo, latencia o bloqueo en Telegram **nunca** interrumpe ventas POS, cierres de caja ni accesos en kiosco.

3. **Bot único de plataforma y administración centralizada en Backoffice:**
   - Un único bot oficial administrado desde Backoffice (`notification_provider_config`), evitando exigir a cada cliente crear y mantener su propio bot en `@BotFather`.
   - Campos clave: `enabled`, `provider` (`NOOP` | `TELEGRAM_BOT`), `bot_username`, `bot_token_encrypted` (AES-256-GCM, reutilizando el estándar de `MailCredentialCrypto`), `webhook_secret_encrypted`, `sandbox_override_chat_id` y parámetros de reintento (`max_attempts`, `initial_delay_seconds`, `backoff_multiplier`, `max_delay_seconds`).

4. **Vinculación segura sin `chat_id` manual:**
   - El usuario autenticado solicita conectar Telegram desde su perfil y recibe un deep-link temporal `https://t.me/<BotUsername>?start=<token>`.
   - `notification_link_tokens` almacena únicamente el hash **SHA-256** del token efímero (TTL 15 min, un solo uso) ligado a `(tenant_id, user_id, branch_id?)`.
   - Al recibir `/start <token>` en el webhook, se valida el token, se crea/reactiva el vínculo en `notification_channel_bindings` (`status = ACTIVE`, `subscribed_events` opt-in) y se invalida el token. El comando `/stop` desvincula inmediatamente.

```mermaid
sequenceDiagram
    participant U as Usuario ERP/Backoffice
    participant API as Backend (core.notifications)
    participant DB as PostgreSQL
    participant TG as Telegram Bot API

    U->>API: Solicitar enlace "Conectar Telegram"
    API->>DB: Guardar SHA-256(token) TTL 15 min
    API-->>U: https://t.me/TectonBot?start=<token>
    U->>TG: Pulsa "Iniciar" (/start <token>)
    TG->>API: POST webhook (X-Telegram-Bot-Api-Secret-Token)
    API->>DB: Validar hash + crear binding (ACTIVE)
    API->>TG: Confirmación HTML escapada
```

5. **Seguridad, Rate Limits (HTTP 429) y Housekeeping:**
   - **Webhook autenticado:** `POST /api/v1/public/notifications/telegram/webhook` exige header `X-Telegram-Bot-Api-Secret-Token` validado en tiempo constante (`MessageDigest.isEqual`). Solo procesa `/start <token>` y `/stop`; ignora cualquier otro comando o payload.
   - **HTTP 429 nativo:** ante respuesta `429 Too Many Requests` de Telegram, leer `parameters.retry_after` del JSON y reprogramar `next_attempt_at = now + retry_after`.
   - **HTTP 403 (`bot was blocked by the user`):** marcar `notification_channel_bindings.status = DISCONNECTED` sin entrar en bucles de reintento.
   - **Escapado HTML estricto:** escapar `&`, `<`, `>` en todas las variables antes de enviar con `parse_mode=HTML`.
   - **Aislamiento multi-tenant:** todo binding y mensaje conserva `tenant_id` (y `branch_id` opcional), con preferencias *opt-in* por evento.
   - **Retención configurable:** agregar `housekeeping.notification_messages_retention_days` en `platform_settings` y purga de registros terminales en `DatabaseHousekeepingService`.

## Catálogo Base — Top 5 Casos de Uso (Multi-Vertical)

| # | Caso de Uso | Disparador / Módulo | Destinatarios | Ola Planificada (Sprint 11+) |
| :---: | :--- | :--- | :--- | :---: |
| **1** | **Cierre de Caja y Arqueo** | `modules.finance` (cierre de turno/jornada) | `ADMIN_TENANT`, `BRANCH_MANAGER` | **MVP Sprint 11** |
| **2** | **Anulaciones y Acciones Críticas** | `OrderCancelledEvent` (`modules.pos`), gastos aprobados, `SUBSCRIPTION_UNPAID` | Dueño / Supervisor | **MVP Sprint 11** |
| **3** | **Alertas de Plataforma SaaS** | `TenantOnboardedEvent`, `FAILED` definitivo en `core.mail`, picos `RATE_LIMIT_EXCEEDED` | SuperAdmin (Backoffice) | **MVP Sprint 11** |
| **4** | **Stock Bajo / Agotamiento** | `modules.inventory` (con *cooldown* anti-spam por ítem, ej. 6 h) | Encargado de Inventario / Dueño | **Extensión v2** |
| **5** | **Accesos y Vencimientos (Gym/CRM)** | `AccessCheckInRecordedEvent` (`DENIED` repetido) o resumen diario de vencimientos | Recepción / Dueño *(y socio en v2+)* | **Extensión v2** |

## Modelo de Datos de Partida (Flyway Sprint 11)

- `notification_provider_config` — Configuración global cifrada del proveedor y política de reintentos.
- `notification_link_tokens` — Tokens efímeros de un solo uso (`token_hash` SHA-256, `expires_at`, `used_at`).
- `notification_channel_bindings` — Vínculos opt-in `(tenant_id, user_id, branch_id?, channel, external_chat_id, status, subscribed_events)`.
- `notification_messages` — Cola/outbox y bitácora de entregas con `idempotency_key` único.
- `notification_delivery_attempts` — Auditoría por intento (`attempt_number`, `status`, `error_code`, `error_message`, `duration_ms`, `retry_after_seconds`).

## Exclusiones Explícitas del MVP Sprint 11

- Bots personalizados por negocio (*white-label* `@BotFather`).
- Comandos interactivos conversacionales (`/hoy`, `/caja`, menús con botones inline).
- Envío masivo promocional o notificaciones directas a clientes/socios finales.
- Grupos/canales compartidos por sucursal (se evaluará tras validar vínculos individuales).

## Consecuencias

- **Positivas:** Cero impacto en el corte `v1.0.0` (`PB-106`), cero cuota consumida en Brevo para alertas operativas, reutilización total de patrones ya probados en `core.mail`, y base extensible a múltiples canales.
- **Compromisos:** La implementación completa (migración Flyway `V(N+1)`, `core.notifications`, consola Backoffice `/platform/notifications`, sección *Conectar Telegram* en Perfil ERP y casos de uso #1–#3) se agenda en **Sprint 11**.
