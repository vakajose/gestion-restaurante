# Manual 01 · Configuración de Planes y Cobro en Punto de Venta (Gimnasio)

> **Audiencia:** Administradores, encargados de gimnasio y cajeros.  
> **Objetivo:** Crear planes de membresía con sus reglas de asignación automática, horarios y sucursales habilitadas, y cobrarlos en el Punto de Venta.

![Flujo de Planes y Activación desde POS](./diagrams/flujo_planes_pos.svg)

---

## Paso 1 · Crear el Plan y sus Reglas de Asignación Automática

1. Ingresa a **Planes de Suscripción** y pulsa **Nuevo Plan**.
2. Define el nombre comercial, la modalidad (**Por Días Calendario** o **Por Paquete de Sesiones**), si permite congelamiento y cuántos días máximos acumulables se admiten.
3. En **Restricciones de Acceso y Cobertura**, configura opcionalmente:
   - **Sucursales habilitadas** (sede única, varias sedes elegidas o todas las sucursales).
   - **Días de la semana permitidos** y **rango horario** (por ejemplo, planes matutinos de `06:00` a `12:00`).
   - **Límite de ingresos diarios** (por defecto sin límite, o por ejemplo `1` entrada por día).
4. En **Reglas de Asignación Automática**, pulsa **+ Añadir Regla** para enlazar un servicio o paquete existente usando el buscador, o haz clic en **+ Crear Servicio equivalente y asociar** para crear el servicio vendible de caja en ese mismo instante sin salir de la pantalla.
5. Si ofreces **1 día de prueba gratuita** al registrar un socio nuevo, añade una regla de tipo **Alta de Nuevo Socio**.

> 💡 **Productos físicos y bebidas:** El agua, suplementos o accesorios siguen registrándose como artículos físicos con control de inventario y conviven en el mismo Punto de Venta.

---

## Paso 2 · Cobrar en Punto de Venta o Retomar Ventas en Espera

1. Al cobrar una membresía en el **Punto de Venta**, busca y vincula al **Socio** antes de confirmar el cobro: su vigencia se activará de inmediato (o se programará automáticamente a continuación de su membresía actual si ya tiene una activa).
2. Si necesitas atender a otro cliente mientras el socio confirma su pago o busca efectivo, usa **En espera** en el carrito para guardar la orden localmente en tu terminal y retómala desde el botón **En Espera (N)** cuando desees. Si ya tienes ítems cargados al retomar, el sistema te preguntará si deseas guardar el carrito actual en espera o reemplazarlo.

> ⚠️ **Control de asignaciones sin pago:** Para evitar activar membresías pagas sin cobrar en caja, solo usuarios autorizados pueden otorgar cortesías directas. Si un recepcionista sin ese permiso necesita asignar una cortesía, deberá validar el **PIN de un supervisor** o enviar una **solicitud remota de autorización** hacia Caja/Supervisión.
