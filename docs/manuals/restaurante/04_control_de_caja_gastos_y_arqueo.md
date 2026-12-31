---
title: "Manual de Control de Caja, Gastos Menores y Arqueo"
category: "end-user-manual"
module: "erp"
tags:
  - manual
  - caja
  - arqueo
  - gastos
  - anulaciones
  - turno
  - obsidian
last_updated: "2026-12-31"
status: "verified"
---

# 💰 Manual de Control de Caja, Gastos Menores y Arqueo

> ⬅️ **Índice:** [Manuales del Restaurante](./README.md) | [Manual del Cajero POS](./03_manual_cajero_pos.md) | [Guía del Dueño: Finanzas y Personal](./06_dueno_finanzas_personal_y_reglas.md)

En **`Control de Caja`** administras la operación **en vivo** del turno actual: abrir caja, revisar ventas del turno, anular pedidos con autorización, registrar gastos menores de caja chica y realizar el arqueo de cierre. Para revisar cierres pasados o consolidar días anteriores, el dueño o encargado usa **`Finanzas y Arqueos`**.

---

## 1. Abrir Turno de Caja

Antes de cobrar debes abrir turno. Puedes hacerlo desde **`Control de Caja`** o directamente desde el **POS**: en ambos lugares se abre el mismo panel lateral **`Abrir turno de caja`**.

1. Ingresa el **Fondo inicial en gaveta (Bs.)** (el sencillo/cambio con el que arranca el cajón) o toca uno de los importes rápidos, y pulsa **`Abrir turno`**. No tienes que elegir menú: la lista de ventas del día la define el administrador en la Jornada.
2. Según cómo esté configurado el restaurante en `Parámetros del Sistema`:
   - **Una sola caja por sucursal vs Caja individual por cajero:** Si trabajan con caja compartida, hay un único turno abierto por sucursal; si trabajan con caja individual, cada cajero abre y rinde su propio turno independiente (y el encargado puede elegir en pantalla qué turno activo supervisar).
   - **Quién puede abrir:** Puede estar habilitado para todos los cajeros autorizados o restringido únicamente a supervisores.
   - **Jornada de servicio:** Si la apertura automática con `Toda la Carta` está activa, tu primer turno habilita de inmediato la venta en el POS sin pasos extra.

---

## 2. Pestaña `Ventas y Pedidos` y Anulación de Pedidos

Aquí ves en tiempo real todos los pedidos emitidos durante el turno seleccionado, sus montos, modalidad y medio de pago.

### Cómo anular una venta paso a paso
Si un cliente cancela a tiempo o hubo un error al cobrar:

1. Abre el detalle del pedido en **`Ventas y Pedidos`** y pulsa **`Anular venta`**.
2. Se abre un panel a la derecha. Completa:
   - **Motivo de la anulación**.
   - **¿Cómo se devuelve el dinero?** **`Efectivo`** (sale de la caja del turno abierto y resta del efectivo esperado) o **`Digital`** (quien autoriza decide de dónde sale).
   - **¿Qué pasa con los productos?** Aparece cuando corresponde: si regresan al inventario o se dan de baja.
3. Pulsa **`Solicitar anulación`**. La venta no cambia hasta que se autorice.

### Cómo se autoriza
- **En la caja, con PIN:** en la pestaña **`Autorizaciones`** pulsa **`Autorizar con PIN`**. El supervisor escribe su PIN y la venta queda anulada en ese momento.
- **A distancia:** el supervisor la aprueba desde **`Finanzas y Arqueos`**. Después, en la caja, abre el pedido y pulsa **`Anular venta`**: ya no se pide PIN.
- **Si quien anula es el administrador** (o un supervisor con permiso para autorizarse), el botón dice directamente **`Anular venta`**.

### Devoluciones digitales
Quien autoriza indica de dónde sale el dinero. No hay una opción marcada de antemano:
- **De la caja digital de este turno.**
- **La asume el administrador, fuera del sistema** (por ejemplo, desde su cuenta personal).

### Dónde quedan registradas
Cada devolución aparece en el detalle del turno, en **`Devoluciones`**, con la venta, el monto, el medio, de dónde salió el dinero, quién la pidió y quién la autorizó.

> **Sin turno abierto no se puede anular.** La devolución siempre se registra en un turno. Si no hay ninguno, el administrador abre uno, registra la devolución y lo cierra; queda bajo su responsabilidad. Si la venta era de un turno anterior, se marca así y el turno antiguo no cambia.

---

## 3. Pestaña `Gastos Caja Menor`

Sirve para registrar compras urgentes o salidas menores del día (hielo, bolsas, gas, taxis, propinas operativas) sin perder el cuadre:

1. Registra un nuevo gasto indicando **Descripción**, **Categoría**, **Monto (Bs.)** y si se pagó con **efectivo del cajón (Caja Chica)** o **pago externo**.
2. **Comprobante (`Enlace del comprobante (opcional)`):** Puedes escribir un número de factura, recibo o enlace web del comprobante. *(Nota: hoy este campo acepta texto o URL; la captura directa de foto desde cámara no está incluida en el formulario de gastos actual).*
3. **Tope y Control Dual:**
   - Tu sucursal define un monto máximo por gasto de caja chica (por defecto **Bs. 100,00**).
   - Según la regla de auto-aprobación: cuando un cajero registra un gasto, puede elegir **`Autorizar ahora con PIN`** (el supervisor escribe su PIN en el mismo panel y el gasto queda aprobado al instante) o **`Enviar solicitud`** (queda **`Pendiente`** en la pestaña **`Autorizaciones`**). Cuando el **Administrador de Empresa** registra un gasto, queda aprobado automáticamente.
   - Únicamente los gastos **aprobados** pagados con efectivo de caja descuentan del efectivo esperado al cerrar.

---

## 4. Pestaña `Autorizaciones`

Reúne en un solo lugar todas las solicitudes del turno: gastos de caja, anulaciones de venta y suscripciones sin cobro.

1. Pulsa **`Autorizar con PIN`** en la solicitud pendiente.
2. Revisa el resumen que aparece en el panel lateral: quién la pidió, por qué y por cuánto.
3. El supervisor escribe su **PIN** y pulsa **`Autorizar`**. No hace falta cerrar la sesión del cajero.

El supervisor también puede aprobar o rechazar desde su propia sesión, en **`Finanzas y Arqueos`**.

> **Importante:** mientras quede una solicitud pendiente **no se puede cerrar el turno**, y tampoco la jornada de la sucursal.

---

## 5. Cerrar Turno y Arqueo de Caja

Al terminar tu turno, en **`Control de Caja`**:

1. Resuelve las autorizaciones pendientes. Si queda alguna, el cierre está bloqueado y verás **`Revisar autorizaciones`**. Las ventas hechas sin conexión también deben terminar de subir.
2. Pulsa **`Cerrar turno`**. Desde ese momento el turno queda **En cierre**: las ventas y los movimientos se pausan para que el dinero no cambie mientras cuentas.
3. **Contar caja:** cuenta todos los billetes y monedas de la gaveta, incluido el fondo inicial, y escribe el total. Puedes agregar una nota.
4. **Confirmar:** revisa el monto y pulsa **`Confirmar cierre`**. Después ya no podrás cambiarlo, salvo que un supervisor te lo devuelva.
5. Verás el efectivo esperado, el contado y la diferencia: **Cuadrado**, **Sobrante** o **Faltante**. El turno pasa a **En revisión**.

> **¿Por qué no aparece el monto esperado antes?** Para que anotes lo que realmente hay en la gaveta, sin guiarte por el resultado.

**El monto esperado** es: fondo inicial + ventas en efectivo − gastos aprobados pagados con la caja − devoluciones en efectivo.

### Si necesitas interrumpir el cierre

- **`Guardar y seguir después`** conserva tu conteo. Para retomarlo, pulsa **`Continuar cierre`**.
- **`Cancelar cierre`** vuelve a abrir el turno y las ventas se reanudan.
- Un supervisor puede liberar un cierre que otra persona dejó a medias, indicando el motivo.

### Quién puede cerrar

- **Caja compartida:** cualquiera de los cajeros que la usan.
- **Caja propia:** solo quien la abrió. Un supervisor puede hacerlo como excepción y queda registrado.

---

## 6. Pestaña `Mis Turnos`

Aquí el cajero consulta **sus propios** turnos ya cerrados, del más reciente al más antiguo, sin entrar a Finanzas:

- La tabla muestra apertura, cierre, fondo inicial, ventas, efectivo esperado, efectivo contado y si el turno quedó **Cuadrado**, con **Sobrante** o con **Faltante**.
- La columna **Estado** indica si está **En revisión**, **Devuelto** o **Consolidado**.
- Pulsa **`Ver detalle`** para ver el arqueo, las ventas por medio de pago, los gastos, los pedidos y el historial de ese turno.
- Si un supervisor te devolvió el turno, pulsa **`Corregir conteo`**, lee el motivo, escribe el monto correcto y confirma otra vez.

Cada cajero ve los turnos que abrió, cerró o en los que vendió. Los encargados siguen viendo todos en **`Finanzas y Arqueos`**.

---

## Relacionado

- [Manual del Cajero: Punto de Venta (POS)](./03_manual_cajero_pos.md)
- [Guía del Dueño: Finanzas, Personal y Reglas](./06_dueno_finanzas_personal_y_reglas.md)
- [Insumos, Recetas, Conteos y Kardex](./05_insumos_recetas_y_kardex.md)
- [Flujo de Jornada y Arqueo de Caja (Procesos de Negocio)](../../business-processes/02-caja-y-finanzas/01_flujo_jornada_y_arqueo_caja.md)
- [Flujo de Gastos y Autorizaciones (Procesos de Negocio)](../../business-processes/02-caja-y-finanzas/02_flujo_gastos_y_autorizaciones.md)
