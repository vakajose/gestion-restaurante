# Manual 03 · Control de Acceso en Recepción, Sidebar En Vivo y Kiosco

> **Audiencia:** Recepcionistas, personal de puerta y supervisores de turno.  
> **Objetivo:** Validar ingresos con CI o QR, supervisar asistencias en vivo y operar el terminal Kiosco incluso ante caídas de red.

![Validación Multi-Plan, Kiosco QR/CI y Stream en Vivo](./diagrams/control_acceso_recepcion_kiosco.svg)

---

## Paso 1 · Recepción, KPIs y Check-In Asistido

1. Entra a **Recepción y Vigencias** (`/gym/reception`).
2. En la parte superior ves el resumen de membresías (**Activas**, **Programadas**, **Congeladas**, **Por Vencer** y **Vencidas**).
3. Para validar ingreso manual en mostrador:
   - Elige **CI / Documento** o **Código QR**, digita o escanea al socio y pulsa **Registrar Ingreso**.
   - Si el socio tiene más de un plan activo (por ejemplo, una mensualidad y una tiquetera de 10 sesiones), el motor aplica la estrategia configurada (`PRESERVE_LIMITED_FIRST` o `CONSUME_LIMITED_FIRST`) para priorizar el plan correcto.

---

## Paso 2 · Sidebar **Ingresos en Vivo** (`SSE`)

1. Haz clic en el botón **En Vivo** de la barra superior derecha (visible cuando la sede tiene control de acceso activo).
2. Se abre el panel lateral acoplado de altura completa mostrando cada marcación enviada desde Recepción o Kiosco sin recargar la página.
3. Si abres el **Tour Guiado**, ambos paneles laterales se alternan automáticamente sin superponerse.

---

## Paso 3 · Terminal Autónomo Kiosco (`/gym/kiosk`)

1. Abre **Kiosco de Acceso** (`/gym/kiosk`): la pantalla oculta el menú lateral para dejar el lector QR de cámara (`BarcodeDetector` / `jsQR`) y el teclado numérico táctil listos para el socio.
2. Tras mostrar el resultado (`Acceso Permitido`, `Período de Gracia` o `Acceso Denegado`), el kiosco se reinicia automáticamente tras `gym.kiosk_auto_reset_seconds` segundos.
3. **Modo Contingencia Offline:** Si cae el servidor o internet, las marcaciones se guardan en Dexie (`OFFLINE_OPTIMISTIC`) y muestran un contador en la cabecera. Al volver la red, pulsa **Sincronizar** en Kiosco o Recepción.
4. **Salir de sesión:** Al pie del Kiosco encontrarás el botón discreto **Salir de sesión** para cerrar la sesión dedicada de terminal cuando termine la jornada.
