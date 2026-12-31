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

6. **Planes con varias disciplinas** (paso opcional **Disciplinas y reparto del plan**): pulsa **Agregar disciplina** por cada una que incluya el plan. El sistema reparte el porcentaje por igual y puedes cambiarlo; el total debe sumar **100 %**. Para cada disciplina puedes indicar:
   - **Orden:** la de arriba tiene prioridad cuando un ingreso puede contar a varias.
   - **Horario:** **Libre** (vale a cualquier hora del turno) o **De referencia** (vale cerca del inicio de la clase).
   - **Cupo diario** y **Salón**, si aplican.
   - Si una disciplina tiene porcentaje y ningún colaborador en los próximos 14 días, o tiene 0 % y sus colaboradores cobran por valor de sesión, verás un aviso antes de guardar.
   - Los planes que sirven en **varias sucursales** solo admiten disciplinas comunes a todas.
7. **Cambiar las disciplinas de un plan que ya usas:** al guardar, el sistema te avisa y puedes:
   - **Crear plan nuevo** con otro nombre y los cambios. Si dejas marcado **Desactivar** el original, ya no se asigna (no se archiva y sus socios no cambian) y las reglas de venta pasan al nuevo. Si no lo marcas, las reglas se quedan en el original.
   - **Cambiar este plan**, sabiendo que los períodos aún sin liquidar se calcularán con los valores nuevos.

> 💡 **Productos físicos y bebidas:** El agua, suplementos o accesorios siguen registrándose como artículos físicos con control de inventario y conviven en el mismo Punto de Venta.

---

## Paso 2 · Cobrar en Punto de Venta o Retomar Ventas en Espera

1. Al cobrar una membresía en el **Punto de Venta**, busca y vincula al **Socio** antes de confirmar el cobro: su vigencia se activará de inmediato (o se programará automáticamente a continuación de su membresía actual si ya tiene una activa).
2. Si necesitas atender a otro cliente mientras el socio confirma su pago o busca efectivo, usa **En espera** en el carrito para guardar la orden localmente en tu terminal y retómala desde el botón **En Espera (N)** cuando desees. Si ya tienes ítems cargados al retomar, el sistema te preguntará si deseas guardar el carrito actual en espera o reemplazarlo.

> ⚠️ **Control de asignaciones sin pago:** Para evitar activar membresías pagas sin cobrar en caja, solo usuarios autorizados pueden otorgar cortesías directas. Si un recepcionista sin ese permiso necesita asignar una cortesía, deberá validar el **PIN de un supervisor** o enviar una **solicitud remota de autorización** hacia Caja/Supervisión.
