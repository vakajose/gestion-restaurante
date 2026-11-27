# Manual 02 · Registro de Socios, Pase QR Digital y Ciclo de Vida

> **Audiencia:** Recepcionistas y administradores de sede.  
> **Objetivo:** Registrar socios, gestionar fotografía y QR digital, y entender los estados de vigencia y congelamiento (*Freeze*).

![Ciclo de Vida de la Suscripción y Freeze](./diagrams/ciclo_vida_suscripcion.svg)

---

## Paso 1 · Alta de Socio y Emisión de QR

1. Ve a **Socios y QR** (`/gym/members`) y haz clic en **Nuevo Socio**.
2. Completa los datos mínimos:
   - **Nombre Completo** (obligatorio).
   - **CI / Documento** (recomendado: permite check-in con teclado numérico en el Kiosco).
   - **Teléfono / Email** y **Ficha de Emergencia** (contacto de emergencia, observaciones médicas y vigencia de certificado).
3. Pulsa **Crear Socio**. En cuanto se guarda:
   - El sistema genera un **Pase QR único** (`GYM-QR-...`).
   - Si existe un plan con disparador *Alta de Nuevo Socio*, activa el período de prueba automáticamente.

> 📸 **Fotografía y Tarjeta QR:** Desde la ficha lateral del socio puedes subir su fotografía (para identificación visual en Recepción y Kiosco), descargar su QR en **PNG** o rotarlo (*Rotar QR*) si el socio perdió su teléfono o tarjeta.

---

## Paso 2 · Estados de una Suscripción

- **`SCHEDULED` (Programada):** Venta comprada por adelantado o encadenada tras otro plan vigente. Mientras tenga `0` ingresos registrados (`usedCount == 0`), recepción puede ajustar la fecha de inicio.
- **`ACTIVE` (Vigente):** Habilita el ingreso en Recepción y Kiosco según horario, días permitidos y sede.
- **`FROZEN` (Congelada):** Pausa temporal por viaje o reposo. Al aplicarse desde Recepción, el sistema prorroga `endDate` sumando los días del rango congelado dentro del tope `maxFreezeDays` del plan.
- **`EXPIRED` (Vencida):** Al superar `endDate` o agotar sesiones. Puede gozar de días de gracia configurables en **Parámetros → Gimnasio**.
- **`CANCELLED` (Anulada):** Anulación auditada con usuario, fecha y motivo.

> ℹ️ **Medidas Corporales (`PB-097`):** En la ficha del socio verás el bloque *Peso / Altura / Objetivo* marcado como **Próximamente**; su módulo completo de antropometría llegará en una iteración posterior.
