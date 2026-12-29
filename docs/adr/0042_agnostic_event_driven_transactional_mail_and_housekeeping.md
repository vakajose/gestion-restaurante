---
title: "ADR-0042: Motor Agnóstico, Asíncrono y Orientado a Eventos de Correo Transaccional y Housekeeping Configurable"
category: "adr"
adr_number: "0042"
status: "accepted"
date: "2026-12-22"
tags:
  - mail
  - smtp
  - event-driven
  - outbox
  - backoffice
  - housekeeping
  - security
---

# ADR-0042: Motor Agnóstico, Asíncrono y Orientado a Eventos de Correo Transaccional y Housekeeping Configurable

## Contexto

Con el dominio `tecton.work` y Brevo listos para la salida a producción (`TASK-1031`, `TASK-1032`), el sistema requiere enviar correos transaccionales críticos (recuperación de contraseña, bienvenida de onboarding y pruebas operativas) sin acoplar los módulos de negocio (`core.security`, `modules.company`, `modules.backoffice`) a un proveedor específico ni bloquear transacciones HTTP o perder envíos ante fallos transitorios de red.

Adicionalmente, el crecimiento continuo de tablas operativas y de auditoría (`event_publication`, `refresh_tokens`, `platform_refresh_tokens`, `mail_messages`, `password_reset_tokens`) exige políticas de retención configurables desde el Backoffice.

## Decisión

1. **Módulo abierto `core.mail` orientado a eventos (Spring Modulith):**
   - Los módulos emisores publican `TransactionalMailRequestedEvent` vía `ApplicationEventPublisher` sin depender de proveedores ni plantillas HTML.
   - `MailEventListener` (`@EventListener`) persiste el mensaje `QUEUED` en `mail_messages` dentro de la misma transacción ACID del emisor (respetando `idempotency_key`) y registra `TransactionSynchronization.afterCommit` para disparar `MailOutboxDispatcher.dispatchAsync` en Virtual Thread (`@Async`), evitando el patrón de self-deadlock HikariCP en `@TransactionalEventListener` documentado en `PB-101`.

2. **Proveedores intercambiables y configuración en Backoffice (`mail_provider_config`):**
   - `MailProviderStrategy` desacopla `NOOP` (entornos `dev`/`test`) y `SMTP` universal (`JavaMailSender`, listo para Brevo STARTTLS `587` y portable a SES/Resend/ZeptoMail/SMTP2GO), con fallback Twelve-Factor a variables de entorno (`APP_MAIL_*`).
   - La contraseña SMTP se cifra en reposo con AES-256-GCM (`MailCredentialCrypto`) y jamás se expone en texto plano en APIs ni logs.
   - Los reintentos con backoff exponencial son configurables desde Backoffice dentro de cotas estrictas (`retry_max_attempts` `1..10`, `retry_initial_delay_seconds` `15..3600`, `retry_backoff_multiplier` `1..5`, `retry_max_delay_seconds` `60..86400`), y cada intento queda auditado en `mail_delivery_attempts` (`provider`, `status`, `provider_message_id`, `error_code`, `error_message`, `duration_ms`).

3. **Plantillas seguras con catálogo cerrado (`mail_templates` + `MailTemplateCatalog`):**
   - Catálogo cerrado SSOT (`TEST_EMAIL`, `AUTH_PASSWORD_RESET`, `ONBOARDING_WELCOME`) con interpolación `SafeMailTemplateRenderer` (`{{var}}` y `{{#if var}}...{{/if}}`) con auto-escape HTML, validación de URLs permitidas y detección de variables desconocidas (cero SSTI/eval), más versión `text/plain` automática (`multipart/alternative`) y layout base con marca dinámica (`platform.brand_name`).

4. **Privacidad de secretos en bitácora y modo Sandbox QA:**
   - Las plantillas marcadas con `redactBodyInLog = true` (`AUTH_PASSWORD_RESET`) nunca exponen su cuerpo o enlace real en el visor del Backoffice, prohíben reenvío manual y redactan el cuerpo en BD al alcanzar estado terminal.
   - `sandbox_override_recipient` permite redirigir todos los correos en Staging hacia una bandeja controlada sin riesgo de contactar clientes reales.

5. **Housekeeping unificado con retención configurable (`DatabaseHousekeepingService` + `platform_settings`):**
   - Se parametrizan las ventanas de retención (`housekeeping.event_publication_retention_days`, `housekeeping.refresh_tokens_retention_days`, `housekeeping.mail_messages_retention_days`, `housekeeping.password_reset_tokens_retention_days`) en `platform_settings` con rangos acotados y ejecución diaria programada (`03:30 UTC`).

## Consecuencias

- Cero acoplamiento entre módulos de negocio y el proveedor de correo; cambiar de Brevo a otro SMTP/API toma minutos desde `/platform/mail`.
- Trazabilidad completa por correo e intento de entrega sin exponer enlaces sensibles de restablecimiento de clave.
- Crecimiento controlado de PostgreSQL en `VM 2` mediante purgas configurables por política de retención.
