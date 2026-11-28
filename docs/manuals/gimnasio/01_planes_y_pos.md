# Manual 01 · Configuración de Planes y Venta en POS (Gimnasio)

> **Audiencia:** Administradores, encargados de gimnasio y cajeros.  
> **Objetivo:** Configurar un servicio vendible en POS, enlazarlo a un Plan de Membresía y activar vigencias automáticamente al cobrar.

![Flujo de Planes y Activación desde POS](./diagrams/flujo_planes_pos.svg)

---

## Paso 1 · Crear el ítem vendible como Servicio (`SERVICE`)

1. Abre **Catálogo → Platos / Planes y Productos** (`/catalog`).
2. Pulsa **Nuevo** y selecciona el tipo **Servicio (`SERVICE`)**.
3. El sistema bloqueará automáticamente la estrategia de inventario en **Comercial sin Inventario** (`COMMERCIAL_NO_INVENTORY`) para no descontar stock físico.
4. Define nombre comercial (ej. *Mensualidad Full* o *Paquete 10 Sesiones*) y precio de venta.

> 💡 **Suplementos y bebidas:** Los productos físicos (agua, proteínas, candados) mantienen el tipo **Producto Físico** (`PHYSICAL_PRODUCT`) y conviven en el mismo POS.

---

## Paso 2 · Crear el Plan y enlazar sus Disparadores (`Triggers N:M`)

1. Ingresa a **Planes y Triggers** (`/gym/plans`) y pulsa **Nuevo Plan**.
2. Elige la modalidad:
   - **Por Duración (`DURATION`):** Define cantidad de días calendario (ej. `30` días).
   - **Por Paquete de Sesiones (`SESSION_PACK`):** Define cupo de sesiones + vigencia máxima (ej. `10` sesiones en `60` días).
3. Define el alcance entre sucursales (**Sede única**, **Multisede** o **Todas las sedes**) y si permite congelamiento (*Freeze*).
4. En **Disparadores Automáticos**, agrega una fila **Venta en POS (Ítem)** y selecciona el ítem `SERVICE` creado en el Paso 1.
   - Si ofreces **1 día de prueba gratis al registrar socio**, añade también el disparador **Alta de Nuevo Socio**.

---

## Paso 3 · Cobrar en Mostrador (POS) asociando al Socio

1. Abre un turno de caja e ingresa al **POS** (`/pos`).
2. Agrega el servicio de membresía y/o suplementos al carrito.
3. En la pantalla de cobro, busca y vincula al **Socio registrado** por su nombre o CI.
4. Confirma el pago (`Efectivo`, `QR`, `Tarjeta` o `Transferencia`). Al instante, el motor emite el evento `OrderPaidEvent` y activa o encadena la suscripción del socio sin pasos manuales.

> ⚠️ **Anulación de orden POS:** Si anulas la venta desde Control de Caja antes de que el socio haya consumido ingresos (`usedCount == 0`), la suscripción vinculada se anula automáticamente con trazabilidad.
