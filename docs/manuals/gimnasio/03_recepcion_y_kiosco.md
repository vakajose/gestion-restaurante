# Manual 03 · Control de Acceso en Recepción, Sidebar En Vivo y Kiosco

> **Audiencia:** Recepcionistas, personal de puerta y supervisores de turno.  
> **Objetivo:** Validar ingresos con CI o QR, supervisar asistencias en vivo y operar el terminal Kiosco incluso ante caídas de red.

![Validación Multi-Plan, Kiosco QR/CI y Stream en Vivo](./diagrams/control_acceso_recepcion_kiosco.svg)

---

## Paso 1 · Recepción, Resumen y Registro Asistido

1. Entra a **Recepción y Vigencias**.
2. En la parte superior ves el resumen de membresías (**Activas**, **Programadas**, **Congeladas**, **Por Vencer** y **Vencidas**).
3. Para validar ingreso manual en mostrador:
   - Elige **CI / Documento** o **Código QR**, digita o escanea al socio y pulsa **Registrar Ingreso**.
   - Si el socio tiene más de un plan activo (por ejemplo, una mensualidad y una tiquetera de 10 sesiones), el sistema aplica la regla elegida en configuración (conservar primero el plan con límite o descontar primero el plan con límite) para priorizar el plan correcto.

---

### Disciplina de cada ingreso y horarios del socio

Solo para socios con planes que incluyen varias disciplinas (ver [Manual 04](./04_pago_a_entrenadores_por_disciplina.md)):

- En la **Bitácora de Ingresos**, cada ingreso muestra la disciplina a la que cuenta, o **Pendiente de revisión**. La ven quienes pueden consultar pagos o ajustar ingresos.
- Para corregirla, pulsa **Ajustar**, marca la disciplina (o varias) y **Guardar ajuste**. Con **Volver a cálculo automático** deshaces tu cambio.
- En **Suscripciones de Socios**, el botón **Horarios** anota a qué hora suele venir el socio a cada disciplina (días, turno u horario propio y salón). Es opcional.

---

## Paso 2 · Panel **Ingresos en Vivo**

1. Haz clic en el botón **En Vivo** de la barra superior derecha (visible cuando la sede tiene control de acceso activo).
2. Se abre el panel lateral acoplado de altura completa mostrando cada marcación enviada desde Recepción o Kiosco sin recargar la página.
3. Si abres el **Tour Guiado**, ambos paneles laterales se alternan automáticamente sin superponerse.

---

## Paso 3 · Terminal Autónomo Kiosco

1. Abre **Control de Acceso** desde el menú: la pantalla oculta la barra lateral para dejar el lector QR de cámara y el teclado numérico táctil listos para el socio.
2. Si activaste los anuncios auditivos en **Parámetros del Sistema**, la terminal dará la bienvenida por voz al socio al registrar su ingreso.
3. Tras mostrar el resultado (**Acceso Permitido**, **Período de Gracia** o **Acceso Denegado**), puedes pulsar el botón grande **Siguiente socio** o esperar unos segundos a que se reinicie automáticamente.
4. **Modo Contingencia sin Internet:** Si cae el internet temporalmente, las marcaciones quedan guardadas en el equipo y muestran un contador en la cabecera. Al volver la red, pulsa **Sincronizar**.
5. **Salir de sesión:** Al pie de la pantalla encontrarás el botón **Salir de sesión** para cerrar el terminal al finalizar la jornada.

---

## Paso 4 · Usar un Teclado o Lector USB Externo sin Interrumpir la Caja (Windows)

Si el cajero usa la misma computadora para cobrar en el Punto de Venta mientras los socios marcan en una segunda pantalla o con un teclado numérico/lector USB exclusivo:

1. Descarga el programa **Tecton Kiosk Bridge** (`tecton-kiosk-bridge.exe`) desde la sección de descargas compartida por tu administrador y ejecútalo en Windows.
2. En el primer inicio verás la **ventana de confirmación** indicando que el servicio quedó instalado y activo. Cuando la cierres, seguirá corriendo en segundo plano con el ícono de la letra **T** junto al reloj de Windows.
3. En esa ventana (o haciendo doble clic en el ícono **T**):
   - Elige de la lista el **teclado o lector USB exclusivo para el Kiosco** (o pulsa **Detectar presionando 1 tecla** y toca una tecla en ese teclado externo), y verifica en el monitor en vivo que las teclas aparezcan como aisladas.
4. En el sistema web ve a **Configuración → Parámetros del Sistema → Gimnasio / Suscripciones** y cambia **Estrategia de Lectura Independiente en Kiosco** a **Agente Local Windows**.

### Modo 2 Determinístico (Recomendado si el teclado externo aún interfiere con otras ventanas)

Si necesitas aislamiento garantizado a nivel de sistema para evitar que cualquier tecla rápida llegue por error a otra aplicación en Windows:

1. Descarga el paquete oficial gratuito **Interception** desde:
   - `https://github.com/oblitum/Interception/releases` (descarga el archivo `.zip` de la última versión y descomprímelo).
2. Copia el archivo **`interception.dll`** correspondiente (`x64`) a la misma carpeta donde guardaste **`tecton-kiosk-bridge.exe`**.
3. Abre el menú de Windows, busca **Símbolo del sistema (CMD)**, haz clic derecho → **Ejecutar como administrador**, navega a la carpeta descomprimida `command line installer` y ejecuta:
   ```text
   install-interception.exe /install
   ```
4. **Reinicia la computadora Windows.** Al volver a abrir **Tecton Kiosk Bridge** (ícono **T**), verás habilitada la opción **Modo 2: Driver Kernel (Interception)** para seleccionarla de forma definitiva.
