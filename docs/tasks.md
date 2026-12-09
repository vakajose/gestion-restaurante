---
title: "Tablero Activo de Ejecución — Sprint 10"
category: "tasks"
sprint: 10
status: "planning"
tags:
  - tasks
  - sprint-10
  - execution
last_updated: "2026-12-04"
---

# 🚀 Tablero Activo — Sprint 10 (`TASK-10XX` / `BUG-10XX`)

> **Rama Base:** `develop` *(Sprint 9 archivado en [`sprint_09_backlog.md`](./project/sprints/sprint_09_backlog.md))*  
> **Planificación por Hilos:** [`sprint_10_planning.md`](./project/sprints/sprint_10_planning.md)  
> **Product Backlog (Iniciativas e Hitos):** [`docs/project/product_backlog/README.md`](./project/product_backlog/README.md)  
> **Histórico de Sprints:** [`docs/project/sprints/README.md`](./project/sprints/README.md)

---

## 📋 Reglas de Trabajo del Sprint 10

1. **Taxonomía de 3 Niveles:** Cada tarea o bug (`TASK-10XX` / `BUG-10XX`) pertenece a un **Hito / Feature (`PB-XXX`)** dentro de una **Iniciativa (`INI-XX`)** y debe **iniciar y finalizar dentro del Sprint 10**.
2. **SDD + TDD Estricto (`/ub-mode`):** Ningún hilo pasa a construcción sin especificación aprobada por el usuario (`Fase 1–2`); la ejecución aplica `Red → Green → Refactor` y pruebas de comportamiento observable (N1–N4).
3. **Quality Gates:** Backend (`./mvnw clean test` + `spotbugs:check -Psecurity`), ERP Angular (`npm run lint && npm test -- --watch=false && npm run build`), Backoffice React (`npm run lint && npm test -- --run && npm run build`), DevSecOps y Playwright POM cuando aplique.
4. **Cierre Atómico:** Al terminar cada tarea, marcar `[x]` aquí, actualizar [`inventario_de_pruebas.md`](./testing/inventario_de_pruebas.md) si cambia cobertura y ejecutar **commit local atómico** (`git push` prohibido sin orden directa).

---

## 🧵 Hilo A (`INI-03`) — Rendimiento, Estrés, Capacidad, Seguridad y Caché *(Análisis + Ejecución)*

### [`INI-03`] `PB-101` + `PB-102` (`P1`) — Auditoría de Capacidad, Estrés, Seguridad y Caché de Menús/RBAC
> *Objetivo: definir suite estándar de pruebas de carga/estrés, medir techo de tenants/usuarios en la infra actual, revisar seguridad bajo estrés, implementar caché de menús/permisos (`PB-102`) y entregar plan de escalamiento.*

*(En Fase 1/2 — sin tareas desglosadas hasta acordar estrategia y herramientas)*

---

## 🧵 Hilo B (`INI-01` / `INI-04`) — Gimnasio v2, Pago Mixto, Coaches y Reportería *(Análisis + Ejecución)*

### 1. [`INI-01`] `PB-099` (`P1`) — POS Pago Mixto, Voz en Accesos, Pase Diario y Teclado Independiente
> *Incluye: Pago Mixto en POS (genérico), Web Speech API parametrizable en accesos, flujo claro Pase Diario sin registro, y `KioskInputStrategy` sin robo de foco al cajero.*

- [x] **TASK-1001 [CONFIG/UX] [ALL] (`PB-099`, absorbe `PB-055`):** Tipo de parámetro `MULTI_ENUM` en backend (`SystemParameterCatalog` + normalización CSV), migración de `pos.enabled_order_modes` a `MULTI_ENUM`, nuevos parámetros `pos.enabled_payment_methods` (`CASH,QR,CARD,TRANSFER`) y `pos.mixed_payment_enabled` (`true`), más componente UI compartido `<app-multi-select-chips>` cableado en `ParametersComponent`.
- [x] **TASK-1002 [POS/FINANCE/OFFLINE] [ALL] (`PB-099`, `V42`):** Pago Mixto en POS (tabla `order_payments` + backfill, validación contra `pos.enabled_payment_methods` y `pos.mixed_payment_enabled`, vuelto solo sobre efectivo), desglose real por método de pago en Cierre de Caja, Cierre de Jornada y tickets, y soporte offline en Dexie (`LocalOrderRepository`).
- [x] **TASK-1003 [GYM/ACCESS/AUDIO] [ALL] (`PB-099`):** Voz parametrizable en Control de Acceso (`gym.access_audio_mode` default `BEEP_AND_SPEECH`, plantillas de saludo/rechazo y flag opcional para Recepción) mediante `AccessAudioService` (`window.speechSynthesis` + fallback beep) en `/gym/kiosk` y `/gym/reception`.
- [x] **TASK-1004 [GYM/KIOSK/HARDWARE] [ALL] (`PB-099`):** Marcado independiente sin robar foco al cajero mediante Patrón Strategy (`KioskInputStrategy`: `STANDARD_FOCUS`, `WEB_SERIAL`, `LOCAL_BRIDGE_WS`) y mini-agente local `tools/kiosk-input-bridge` (`tecton-kiosk-bridge.exe` con menú contextual en bandeja `NotifyIcon`: toggle Habilitar/Deshabilitar captura al vuelo, selector `Modo 1: Sin driver (Raw Input + Hook)` por defecto / `Modo 2: Driver Kernel (Interception)`, re-emparejar teclado USB, estado de conexión, *Iniciar con Windows* y *Salir*, persistido en `config.json` local).
- [x] **TASK-1005 [POS/UX] [FRONTEND] (`PB-099`):** Favoritos fijables por cajero en POS (`PosFavoritesService` en `localStorage` por `tenant + branch + user`, botón estrella/contextual y barra superior filtrada por Lista de Ventas activa) + prueba de venta exprés de Pase Diario sin cliente.
- [x] **TASK-1006 [CI/HARDWARE] [DEVOPS] (`PB-099`):** Workflow condicional [`.github/workflows/build-kiosk-bridge.yml`](.github/workflows/build-kiosk-bridge.yml) filtrado por `paths: ['tools/kiosk-input-bridge/**']` (`windows-latest`, `dotnet publish` single-file win-x64, `SHA256SUMS.txt`, artifact + subida opcional a bucket vía `KIOSK_BRIDGE_PAR_URL`).

### 2. [`INI-01`] `PB-104` (`P1`) — Gestión de Coaches / Colaboradores y Políticas de Comisiones
> *Incluye: directorio de coaches, modalidad con/sin horario y motor de reglas de comisiones/pago.*

- [x] **TASK-1007 [COACHES/COMMISSIONS] [BACKEND] (`PB-104`, `V43`):** Módulo `modules.coaches` (`coaches` + `coach_commission_entries`), permisos `coaches:read`/`coaches:write`, programas `COACHES_MANAGEMENT` (`/coaches`) y `REPORTS_CENTER` (`/reports`), cálculo de comisiones (`PERCENTAGE`, `FIXED_PER_SESSION`, `NONE`), liquidación batch (`PENDING -> PAID`) y anulación (`PENDING -> VOIDED`).

### 3. [`INI-04`] `PB-103` (`P1`) — Centro de Reportería Interactiva Screen-First (`/reports`)
> *Incluye: vista interactiva en pantalla (gráficos + tablas + filtros + impresión bajo demanda sobre la consulta) conectada a Accesos (`PB-095`) y Liquidación de Coaches (`PB-104`).*

- [x] **TASK-1008 [ANALYTICS/REPORTS] [BACKEND] (`PB-103`):** Módulo `modules.analytics` (`/api/v1/reports/access`, `/api/v1/reports/coach-commissions`, `/api/v1/reports/stock`) agregando solo APIs públicas (`.api`) de `subscriptions`, `coaches`, `inventory` y `company`.
- [x] **TASK-1009 [COACHES + REPORTS/UX] [FRONTEND] (`PB-104` + `PB-103`):** Gráfica interactiva SVG compartida (`<app-interactive-bar-chart>`), pantalla `/coaches` (directorio + liquidaciones) y centro `/reports` Screen-First con filtros, gráficos interactivos, tablas e impresión bajo demanda.
- [x] **BUG-1001 [SIDEBAR/MENU] [FULLSTACK]:** Corregida ruta `"roles"` en perfil `GYM` (`"/roles"` $\rightarrow$ `"/users/roles"` + alias `roles` $\rightarrow$ `users/roles` en `app.routes.ts` e inclusión de `gym-coaches` en `buildDefaultGymMenuSections()`), y contraste del grupo padre/submenú activo en tema `forest-light` (`.sidebar-group-active` y `.sidebar-child-active` en lugar de `text-primary` invisible sobre `--bg-sidebar: #1e3b2f`).
- [x] **BUG-1002 [BACKOFFICE/MENU]:** Sincronizados `ERP_SCREEN_PRESETS` (`gym-coaches` `/coaches`, `reports-center` `/reports` y permiso `roles:read` en `roles`) y `MENU_ICON_OPTIONS` (`pie-chart`) en `backoffice-frontend/src/utils/menuBuilder.ts`.
- [x] **BUG-1003 [POS/UX]:** Validación en cascada en Pago Mixto (`PosComponent`): cada combo `k` excluye métodos elegidos en filas `0..k-1`, rotación automática sin duplicados y límite máximo de filas igual a `pos.enabled_payment_methods`. Registrada Ronda 4 de observaciones (`OBS-031`–`OBS-036`) en `docs/observaciones_y_hallazgos.md`.
- [x] **BUG-1004 [CONFIG/KIOSK] [FRONTEND]:** Corregido `[selected]="opt.value === param.effectiveValue"` en `<select>` ENUM de `ParametersComponent` (evita revertir visualmente a opción 0 tras F5 cuando ya persistió en BD) y agregados logs `[KioskBridge]` en consola de navegador para diagnosticar WebSocket y lecturas externas en `/subscriptions/kiosk`.
- [x] **TASK-1010 [BLOQUE-1 / OBS-033 + OBS-034] [FULLSTACK + BRIDGE + DOCS]:** Resuelto Bloque 1 de QA: (1) `DispatcherType.ASYNC`/`ERROR` en `SecurityConfig` & `BackofficeSecurityConfig` + `navigator.locks` en refresh de `backoffice-frontend`; (2) cámara persistente tras check-in, botón táctil grande `Siguiente socio`, dígitos en vivo y filtrado estricto numérico/QR en `KioskComponent`; (3) hilo dedicado Raw Input + correlación `WH_KEYBOARD_LL`, mini ventana de confirmación/lista HID/monitor en vivo e ícono `T` de Tecton en `tools/kiosk-input-bridge`; (4) guía de instalación del agente y driver oficial `Interception` (Modo 2) en `docs/manuals/gimnasio/03_recepcion_y_kiosco.md` y Wiki `/help/wiki`.
- [x] **TASK-1011 [BLOQUE-2 / OBS-032] [BACKEND + FLYWAY V44]:** Permiso granular `subscriptions:assign_without_payment` (`V44`, `SystemPermissions`) solo para `ADMIN_TENANT`/`SUPERADMIN`, soporte `SUBSCRIPTION_UNPAID` en `ShiftAuthorizationService`/`AuthorizationController` y bloqueo de asignaciones manuales sin cobro en `CustomerSubscriptionServiceImpl` salvo onboarding gratuito, permiso explícito, PIN de supervisor o autorización remota aprobada.
- [x] **TASK-1012 [BLOQUE-2 / OBS-032] [FRONTEND POS + AUTH]:** Servicio local `PosHeldCartsService` (`localStorage` por `tenant + branch + user`) con botón `En Espera (N)`, acción `En espera` en carrito, modal de confirmación antes de sobrescribir comanda activa y soporte completo de `SUBSCRIPTION_UNPAID` en `<app-authorization-queue>`.
- [x] **TASK-1013 [BLOQUE-2 / OBS-035 + OBS-036] [FRONTEND PLANS]:** Renovación UI de `/subscriptions/plans` (`PlansComponent`): sección **Reglas de Asignación Automática**, buscador `<app-searchable-select>` de catálogo, creación inline de servicio equivalente en catálogo (`SERVICE` / sin inventario) y controles de días permitidos (`allowedDaysMask`), rango horario, tope de ingresos diarios y cobertura multisede (`MULTI_BRANCH`).
- [x] **TASK-1014 [BLOQUE-2 / OBS-032] [FRONTEND MEMBERS + RECEPTION + DOCS]:** Selección opcional de plan POS en alta de socios (`/customers`) con handoff a POS / carrito en espera y badge informativo para prueba gratuita automática; conversión de asignación en `/subscriptions/reception` a sidepanel `pageDrawer` con `<app-searchable-select>`, fecha sugerida post-vigencia, envío a POS y autorización de supervisor (PIN / remota) cuando falta `subscriptions:assign_without_payment`, más actualización de manuales y Wiki.
- [x] **TASK-1015 [CI/HARDWARE + GITIGNORE] [DEVOPS]:** Exclusión de artefactos `.NET 8` (`tools/kiosk-input-bridge/bin/`, `obj/`, `dist/`, `**/bin/`, `**/obj/`, `*.pdb`, `*.user`, `*.nupkg`) en `.gitignore` y empaquetado todo-en-uno en `.github/workflows/build-kiosk-bridge.yml` (`tecton-kiosk-bridge.exe` + `Interception v1.0.1` `interception.dll` / `install-interception.exe` + `instalar-modo2-interception.bat` en `tecton-kiosk-bridge-win-x64.zip`).
- [x] **BUG-1005 [GYM/ONBOARDING] [BACKEND]:** Corregido orden de parámetros en `SubscriptionPlanServiceImpl.seedStarterPlansForGymOnboarding` (`new SubscriptionPlanBranch(savedPack.getId(), tenantId, branchId)`) evitando violación FK `membership_plan_branches_plan_id_fkey` en `TenantOnboardedEvent` para `GYM_STANDARD`.
- [x] **BUG-1006 [POS/DB] [BACKEND + FLYWAY V45]:** Migración `V45__allow_mixed_payment_method_on_orders.sql` actualizando `orders_payment_method_check` para admitir `'MIXED'` en PostgreSQL junto a `CASH`, `CARD`, `QR`, `TRANSFER`.
- [x] **BUG-1007 [PLANS/CATALOG] [FRONTEND]:** Corregido `inventoryStrategy: 'COMMERCIAL_NO_INVENTORY'` en creación inline de servicio desde `PlansComponent`, reorganizada cabecera de **Reglas de Asignación Automática** en 2 filas (título/subtítulo + barra de acciones) con banner de confirmación post-creación en catálogo.
- [x] **BUG-1008 [MEMBERS/RECEPTION] [FRONTEND]:** Validación de turno de caja abierto (`FinanceService.hasOpenShift()`) en `ReceptionComponent` y `MembersComponent` deshabilitando cobro/envío POS con aviso en la misma tarjeta cuando caja está cerrada, y reemplazo del modal superpuesto de `MembersComponent` por tarjeta inline dentro del drawer.
- [x] **BUG-1009 [POS/OFFLINE] [FRONTEND]:** Corregido `PosService.checkout()` para distinguir fallos reales de red (`status === 0/502/503/504`) de rechazos HTTP del servidor (`4xx`/`5xx`), preservando carrito y limpiando el registro no confirmado de Dexie ante error de servidor.
- [x] **BUG-1010 [POS/CASH-CONTROL] [FRONTEND]:** Retirado botón ciego `Limpiar Cola` en POS, reemplazado por inspector `Ver Cola (N)` (`pos-offline-queue-drawer`) con estado por venta y descarte individual exclusivo para registros `FAILED`, más sección visible de ventas locales pendientes en `CashControlComponent`.
- [x] **BUG-1011 [AUTH/CORE] [FRONTEND]:** Renovación silenciosa proactiva single-flight en `authInterceptor` tras recarga `F5` (`isAuthenticated() && !token`, omitida si `navigator.onLine === false`) eliminando la ráfaga de errores `401 (Unauthorized)` en consola al recargar, manteniendo intacta la salvaguarda offline POS.
- [x] **TASK-1016 [UI-KIT/STYLES] [FRONTEND]:** Definida clase elevada `.tecton-card` en `styles.css` (alto contraste sobre `--bg-canvas`), ajuste `transform: none` + `backwards` en animaciones de entrada para no atrapar capas `fixed`, migración de `<app-searchable-select>` a posicionamiento flotante `position: fixed` con auto-flip para eliminar recortes/scrolls en drawers, y creación de los primitivos compartidos `<app-step-section>` (acordeón colapsable con resumen) y `<app-table-pagination>`.
- [x] **TASK-1017 [GYM/COACHES UX] [FRONTEND]:** Rediseño estilo Stitch con tarjetas/tablas contrastadas, buscadores integrados y `<app-table-pagination>` en Clientes/Socios (paginación servidor real), Recepción (suscripciones + bitácora sin scroll interno), Planes (grilla paginada y etiquetas exactas `Crear Servicio y Asociar` | `Añadir Servicio Existente`) y Coaches (migración de formulario a sidepanel `pageDrawer` con fix `(closed)` + directorios/comisiones paginados), todos usando `<app-step-section>` colapsable.
- [x] **TASK-1018 [POS/UX] [FRONTEND]:** Límite estricto `MAX_POS_FAVORITES = 5` en `PosFavoritesService` con notificación de tope en `PosComponent`, emoji temático de categoría en vistas **Compacto**, **Lista** y barra de **Favoritos** (`(N/5)`), iconos `<app-icon>` por sección y tipografía numérica ampliada (`text-3xl`/`text-2xl`/`text-xl` `tabular-nums`) junto a tarjetas estilizadas de **Pago Mixto** en `Confirmar Pago`.

- [x] **TASK-1019 [POS/FINANCE/AUDIT] [ALL] (`PB-099`, `V46`):** Panel in-situ de confirmación de venta y ticket en `<aside>` de `PosComponent` con animación 3D flip (`.animate-card-flip-in`) + salida tipo impresora (`.animate-receipt-slide-out`), vista previa HTML exacta de la plantilla activa (`ReportingService`) en `<iframe sandbox="">` (miniatura/ampliación para `LETTER` y sin selector de formato en POS), alta en segundo plano al carrito (`Nueva Venta (N en carrito)`), y trazabilidad de impresiones `receipt_print_count` / `last_printed_at` / `last_printed_by` (`V46`, `POST /api/v1/pos/orders/{id}/prints`, `TenantAuditEvent` `RECEIPT_PRINTED`/`RECEIPT_REPRINTED`) con indicador `🖨️ N` resaltado en ámbar (`N >= 2`) en Control de Caja y Auditoría de Turno en Finanzas.
- [x] **TASK-1020 [REPORTING/POS/FINANCE/REPORTS] [ALL] (`PB-075` / `PB-080` / `PB-103`, `V47`):** Motor de Reportería v2 productivo: migración `V47` (`visual_config` en `report_templates` + 7 presets reales `POS/SALES_RECEIPT`, `FINANCE/SHIFT_SUMMARY` y `REPORTS/ANALYTICS_TABLE`), catálogo cerrado tipado (`GET /api/v1/reporting/catalog`), caché `CompanyService.currentCompany`, intérprete AST seguro sin `eval` (`template-engine.ts`), constructor visual paramétrico (`template-visual-builder.ts`), rediseño `/settings/reporting` (pestañas *Plantillas* vs *Hardware*, selector protagonista `Módulo → Documento`, datos reales de empresa/vertical en vista previa y modal 50/50 *Diseño Visual* + *WYSIWYG* + *HTML/CSS*), e integración real en `PosComponent` (incluye vuelto/NIT/logo/reimpresión), `CashControlComponent` (`Imprimir Resumen`), `ShiftSalesDetailViewComponent` (`Imprimir Acta de Turno`) y `ReportsComponent` (`/reports`).
- [x] **TASK-1021 [E2E/PLAYWRIGHT] [ALL]:** Suite E2E Sprint 10 (`frontend/e2e/sprint10-operations.spec.ts` + `Sprint10Page`), soporte `E2E_BASE_URL` en `playwright.config.ts` / `scripts/run-e2e.sh`, sincronización de POM legacy (`pos.page.ts`, `sprint8.page.ts`, `gym.page.ts`, `sprint7-8-operations.spec.ts`), y certificación live contra `http://app.localhost` (`V1`–`V47`: `5/5` PASS en `sprint10-operations`, `sprint8-multivertical` y `sprint9b-gym`; specs legacy con `demo-admin-btn` requieren entorno `dev` por `TASK-612`).
- [x] **BUG-1012 [REPORTING/POS/ANDROID] [FRONTEND]:** Corregido el doble fallo en plantillas personalizadas e impresión térmica Android: (1) protección de etiquetas Handlebars (`{{#each}}`/`{{#if}}`) dentro de `<table>` mediante `protectTemplateBlocksInTables`/`restoreTemplateBlocksFromDom` en el editor WYSIWYG (`ReportingTemplatesComponent`) más auto-reparación `repairFosterParentedLoops` en `template-engine.ts` para plantillas ya guardadas con foster-parenting HTML5 (evita ítems vacíos `x 60.00` y filas fantasmas `Desc. : -Bs.`); y (2) codificación ESC/POS fiel de la plantilla personalizada interpolada (`encodeHtmlReceipt` en `EscPosEncoderService`, compartido vía `receipt-renderer.ts` con `ThermalPrinterService`), reconexión automática GATT Bluetooth (`chunkSize = 20` MTU-safe para Android BLE), limpieza `afterprint` en `ReportPrintService` y envío explícito de `branchId` en `PosComponent.printTicket()`.
- [x] **TASK-1023 [REPORTING/UX] [FULLSTACK]:** Todos los campos y bloques del constructor visual de plantillas (`/settings/reporting`) pasan a ser configurables (agregar, quitar y reordenar): `showLegalName`, `showBranchName`, `showCashier`, `showModality`, `showCustomer`, `showUnitPrice` (eliminada la anulación forzada en `DETAILED`), `showSubtotal`, `showDiscounts`, `showNotes` (`Nota de la Venta`), `showCustomNote` + `customNote` (`Nota Personalizada Fija`), `subtitle` en cabecera, más `showCashier`/`showPaymentBreakdown`/`showNotes` en `SHIFT_SUMMARY`, botones `+ Agregar componente` / `× Quitar` en `sectionOrder` sincronizados con los checkboxes y variable `notesText` expuesta en `ReportDocumentCatalog` (`POS/SALES_RECEIPT`).
- [ ] **TASK-1022 [CI/HARDWARE] [DEVOPS] (`PB-099`):** Configurar storage/bucket en la nube para distribuir el agente `tecton-kiosk-bridge` en producción/staging y reactivar el disparo automático (`push:`) junto al paso de subida en `.github/workflows/build-kiosk-bridge.yml`.

---

## 🧵 Hilo C (`INI-02`) — Inventario Genérico Independiente *(Solo Fases 1 y 2: Spec para Sprint 11)*

### [`INI-02`] `PB-100` (`P1`) — Estudio Profundo y Especificación Congelada de Inventario Independiente
> *Objetivo en Sprint 10: congelar modelo de datos (costos, lotes, compras, materias primas, productos directos, integración POS y base activos fijos), ADR y contratos `.api` para implementar en Sprint 11.*

*(En Fase 1/2 — estudio arquitectónico independiente)*
