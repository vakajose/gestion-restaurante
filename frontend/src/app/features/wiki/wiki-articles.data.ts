export interface WikiArticle {
  id: string;
  title: string;
  category:
    | 'Primeros Pasos'
    | 'Punto de Venta'
    | 'Caja y Arqueos'
    | 'Catálogo y Ventas'
    | 'Inventario y Stock'
    | 'Gimnasio y Membresías'
    | 'Impresión de Tickets'
    | 'Configuración y Seguridad';
  summary: string;
  tags: string[];
  verticals: ('ALL' | 'RESTAURANT' | 'GYM')[];
  permissions?: string[];
  anyPermissions?: string[];
  markdown: string;
}

export const WIKI_ARTICLES: WikiArticle[] = [
  {
    id: 'acceso-directo-slug',
    title: 'Ingreso rápido y enlace propio de tu negocio',
    category: 'Primeros Pasos',
    summary: 'Aprende a entrar directo a la pantalla de tu empresa y a instalar el sistema como acceso directo en tu computadora o tablet.',
    tags: ['acceso', 'inicio', 'empresa', 'escritorio', 'guia'],
    verticals: ['ALL'],
    markdown: `
# Tu enlace directo de ingreso

Cada negocio tiene una dirección web exclusiva para que tú y tu equipo entren sin equivocarse de empresa.

## Ventajas en el día a día
- El navegador recuerda automáticamente tu empresa para iniciar turno más rápido.
- Evita errores al iniciar sesión cuando varias personas comparten un mismo mostrador.
- Puedes fijar el sistema como una **aplicación directa en el escritorio o tablet**.

## Cómo configurarlo en 3 pasos
1. Abre la **Guía Inicial** desde el botón superior y copia el enlace de acceso de tu negocio.
2. Guárdalo en los favoritos de tu navegador o elige **Instalar aplicación** desde el menú del navegador.
3. Si en algún momento necesitas ingresar a otra sucursal o empresa distinta, pulsa **Cambiar empresa** en la pantalla de bienvenida.
    `.trim(),
  },
  {
    id: 'apertura-cobro-pos',
    title: 'Cómo realizar ventas y cobrar en el Punto de Venta',
    category: 'Punto de Venta',
    summary: 'Guía paso a paso para elegir productos o servicios, asociar clientes, cobrar y seguir vendiendo aunque se corte internet.',
    tags: ['pos', 'ventas', 'cobro', 'pagos', 'sin-conexion'],
    verticals: ['ALL'],
    markdown: `
# Vender rápido desde el Punto de Venta

El Punto de Venta está pensado para cobrar en segundos con teclado, mouse o pantalla táctil.

## Flujo diario de atención
1. Verifica que tengas un **turno de caja abierto**. Si la caja está cerrada, haz clic en el indicador **Caja cerrada** en la esquina superior derecha para abrir tu turno con el monto inicial de efectivo.
2. Elige productos, servicios o combos desde el catálogo o usando el buscador superior. Si necesitas aplicar notas u opciones adicionales, selecciona las variantes antes de confirmar.
3. Si corresponde a una suscripción, cliente frecuente o facturación nominativa, vincula al **cliente o socio** antes de cobrar.
4. Pulsa **Cobrar Pedido**, revisa el resumen rápido de ítems, selecciona el medio de pago (**Efectivo**, **QR** o **Tarjeta**) y emite el ticket o comprobante.

## ¿Qué pasa si se corta el internet?
- No detengas la atención: toda venta cobrada se guarda de forma segura en tu equipo al instante.
- Cuando regrese la conexión, las ventas pendientes se envían automáticamente al servidor central sin duplicarse.
- Si deseas verificar o enviar pendientes manualmente en cuanto vuelva la señal, utiliza el botón **Sincronizar** en la barra superior.
    `.trim(),
  },
  {
    id: 'turnos-arqueo-anulaciones',
    title: 'Control de caja, gastos menores y cierre de turno',
    category: 'Caja y Arqueos',
    summary: 'Cómo abrir tu caja, registrar retiros o ingresos de efectivo, reimprimir tickets y realizar el arqueo final sin descuadres.',
    tags: ['caja', 'arqueo', 'gastos', 'anulacion', 'reimprimir'],
    verticals: ['ALL'],
    anyPermissions: ['finance:shifts', 'finance:shifts_supervisor', 'finance:reports'],
    markdown: `
# Control ordenado de tu caja

Mantén siempre cuadrada tu gaveta registrando cada movimiento de entrada y salida de dinero durante el turno.

## Durante el turno
- **Movimientos de caja menor:** Registra pagos a proveedores, compras de emergencia o ingresos adicionales desde **Control de Caja** indicando siempre un motivo claro.
- **Reimpresión de tickets:** Desde el historial de ventas del turno o detalle de caja puedes volver a imprimir cualquier comprobante en segundos.

## Anulación de tickets cobrados
- Si cometiste un error de cobro, selecciona la venta y elige **Anular**.
- Según la política configurada por administración, el sistema solicitará el **PIN de supervisor** y, en productos físicos o elaborados, te preguntará el destino del stock para evitar mermas incorrectas.

## Cierre de turno (Arqueo)
1. Al finalizar tu horario, cuenta el efectivo físico de la gaveta.
2. Ingresa el monto contado en **Cerrar Turno** para comparar el **Efectivo Esperado** contra el dinero real.
3. Confirma el cierre para generar el resumen automático de ventas por método de pago.
    `.trim(),
  },
  {
    id: 'catalogo-menu-del-dia',
    title: 'Catálogo, Combos, Listas de Venta y Menús',
    category: 'Catálogo y Ventas',
    summary: 'Cómo organizar categorías, productos directos, elaborados o servicios y armar Listas de Venta (o Menús) reutilizables.',
    tags: ['catalogo', 'productos', 'servicios', 'listas-de-venta', 'combos', 'precios'],
    verticals: ['ALL'],
    anyPermissions: ['catalog:write', 'catalog:read', 'inventory:read'],
    markdown: `
# Organiza tu oferta comercial en Catálogo

En **Catálogo** administras todo lo que vendes en cada sucursal y decides cómo se presenta en el Punto de Venta.

## Productos, Servicios y Categorías
- Toda empresa cuenta con la categoría base **General** y puede crear categorías propias con icono y prefijo de código.
- Al registrar un ítem nuevo, elige su naturaleza:
  - **Producto Físico Directo:** Artículos listos para vender por unidad (bebidas, suplementos, mercadería) con control opcional de stock directo.
  - **Producto Elaborado:** Artículos preparados a partir de materias primas o insumos con receta de descuento automático.
  - **Servicio / Intangible:** Planes, pases diarios, asesorías o atenciones que nunca descuentan almacén físico.

## Listas de Venta (y Menús en Gastronomía)
- Usa **Inclusión** para habilitar categorías completas, tipos de producto o ítems puntuales con cupo limitado o precio promocional.
- Usa **Exclusión** para mantener disponible todo tu catálogo activo excepto determinadas categorías o artículos específicos, heredando siempre los precios y existencias reales sin configuraciones repetitivas.
- También puedes marcar los **días predeterminados de la semana** para que el sistema sugiera la lista correcta al abrir cada jornada.

## Combos y Reglas Automáticas de Precio
- Crea **Combos** combinando ítems fijos o dejando elegir opciones de una categoría; si dejas el precio base en cero, el total se calcula sumando los componentes fijos.
- En **Reglas Automáticas**, configura descuentos por volumen, horarios o monto mínimo que se aplican solos al momento de cobrar.
    `.trim(),
  },
  {
    id: 'jornadas-consolidacion-finanzas',
    title: 'Jornadas diarias y cierre consolidado en Finanzas',
    category: 'Caja y Arqueos',
    summary: 'Cómo abrir la jornada comercial de la sucursal, supervisar turnos activos y generar el consolidado diario.',
    tags: ['jornada', 'finanzas', 'consolidado', 'turnos', 'arqueo'],
    verticals: ['ALL'],
    anyPermissions: ['finance:shifts', 'finance:shifts_supervisor', 'finance:reports'],
    markdown: `
# Jornadas Operativas en Finanzas

Las **Jornadas** agrupan todos los turnos de caja de una sucursal en un mismo día operativo y permiten consolidar los resultados al cierre.

## Cómo abrir una Jornada
1. Ingresa a **Finanzas y Arqueos** en la pestaña de **Jornadas**.
2. Selecciona **Catálogo Completo** o combina una o más **Listas de Venta / Menús** compatibles para el servicio del día.
3. Si la sucursal tiene habilitada la apertura automática, cuando el primer cajero abra su turno el sistema tomará la lista sugerida para hoy o el catálogo completo sin pasos extra.

## Cierre seguro y Consolidado General
- Por control financiero, el sistema impide cerrar la jornada si todavía queda algún **turno de caja abierto**.
- Una vez cerrados todos los turnos de caja, pulsa **Cerrar y Consolidar Jornada** para obtener el reporte consolidado con fondo inicial, ventas por método de pago, gastos menores, efectivo esperado, efectivo contado y diferencia neta.
    `.trim(),
  },
  {
    id: 'inventario-kardex-lotes',
    title: 'Inventario físico, compras por lote y libro Kardex',
    category: 'Inventario y Stock',
    summary: 'Registra ingresos de mercadería con su costo de compra, ajusta conteos físicos y revisa el historial completo en el Kardex.',
    tags: ['inventario', 'kardex', 'lotes', 'compras', 'stock'],
    verticals: ['ALL'],
    permissions: ['inventory:read'],
    markdown: `
# Control de stock y costos en Inventario

El módulo de **Inventario y Kardex** mantiene al día las existencias reales de materias primas, insumos y mercadería directa.

## Flujo recomendado de almacén
1. **Stock Actual:** Consulta los niveles disponibles en la sucursal, alertas de stock mínimo y realiza ajustes justificados tras un conteo físico.
2. **Cargar Compra / Lotes:** Ingresa tus facturas o recibos de compra en un solo formulario indicando cantidad recibida y costo total para recalcular automáticamente el costo promedio ponderado.
3. **Bitácora de Lotes y Kardex:** Revisa cuándo ingresó cada lote y audita cada descuento automático por venta o devolución tras una anulación.
    `.trim(),
  },
  {
    id: 'impresion-termica-escpos',
    title: 'Configuración de impresoras térmicas ESC/POS',
    category: 'Impresión de Tickets',
    summary: 'Elige cómo imprimir tus comprobantes y recibos desde el navegador, Bluetooth, cable USB o impresora de red local.',
    tags: ['impresora', 'termica', 'escpos', 'bluetooth', 'usb', 'red', 'ticket'],
    verticals: ['ALL'],
    permissions: ['settings:read'],
    markdown: `
# Estación de impresión de tickets

Desde **Configuración → Reportería y Comprobantes** eliges el medio de salida para las impresoras térmicas ESC/POS de este mostrador.

## Opciones disponibles
- **Impresión estándar del navegador:** Funciona con cualquier impresora instalada en tu computadora (Windows, Mac o Linux).
- **Bluetooth directo:** Conecta impresoras térmicas portátiles compatibles sin instalar controladores adicionales.
- **Cable USB directo:** Envía tickets de alta velocidad en rollo de 58 mm u 80 mm con apertura automática de gaveta de efectivo si tu impresora está conectada al cajón.
- **Red local (WiFi / Cable Ethernet):** Permite enviar recibos directo a una impresora de red interna de la sucursal cuando administración habilita la impresión en red local en parámetros.

> CONSEJO: Realiza siempre una **Impresión de prueba** después de cambiar el ancho de papel o conectar una impresora nueva para comprobar alineación y corte.
    `.trim(),
  },
  {
    id: 'seguridad-roles-parametros',
    title: 'Roles del personal, PIN de supervisión y parámetros',
    category: 'Configuración y Seguridad',
    summary: 'Asigna permisos mínimos por puesto, activa autorizaciones con PIN y ajusta tiempos de bloqueo por inactividad.',
    tags: ['roles', 'permisos', 'seguridad', 'pin', 'personal'],
    verticals: ['ALL'],
    permissions: ['settings:read'],
    markdown: `
# Seguridad operativa y permisos por puesto

Configura qué puede ver y hacer cada integrante del equipo sin necesidad de soporte técnico externo.

## Buenas prácticas recomendadas
- **Privilegio mínimo por rol:** Otorga acceso a **Punto de Venta** y **Control de Caja** al personal de mostrador, y reserva **Roles**, **Parámetros** o **Finanzas** para encargados y administración.
- **PIN de Supervisor:** Activa la solicitud de clave rápida de supervisor en **Parámetros del Sistema** antes de permitir anulaciones de tickets pagados o descuentos excepcionales.
- **Bloqueo por inactividad:** Define un tiempo de espera corto en terminales compartidos para proteger la sesión cuando el cajero se ausente.
    `.trim(),
  },
  {
    id: 'gym-planes-pos',
    title: 'Gimnasio: Crear planes y activar membresías desde el POS',
    category: 'Gimnasio y Membresías',
    summary: 'Aprende a enlazar servicios del catálogo con planes de duración o paquetes de sesiones para activar suscripciones al cobrar.',
    tags: ['gimnasio', 'planes', 'membresias', 'pos', 'servicios'],
    verticals: ['GYM'],
    anyPermissions: ['subscription_plans:read', 'pos:access'],
    markdown: `
# Planes y activación automática en el cobro

![Flujo de Planes y Activación desde POS](/assets/wiki-diagrams/flujo_planes_pos.svg)

## Cómo configurarlo paso a paso
1. Ingresa a **Planes de Suscripción**, crea el plan eligiendo si funciona por **días calendario** o por **paquete de sesiones**, define las sucursales habilitadas, los días de la semana, el rango horario permitido, el límite de ingresos diarios y cuántos días de congelamiento admite.
2. En **Reglas de Asignación Automática**, busca y enlaza el servicio del catálogo que activa el plan al venderse, o usa **+ Crear Servicio equivalente y asociar** para crear el producto vendible en ese mismo momento sin cambiar de pantalla. También puedes añadir una regla de **Alta de Nuevo Socio** si deseas otorgar una prueba gratuita al registro.
3. Cuando registres o cobres la membresía en el **Punto de Venta**, selecciona al socio antes de confirmar el pago: su vigencia se activará de inmediato o quedará programada automáticamente para iniciar al vencer su plan actual.
4. Si necesitas pausar un cobro para atender a otra persona o recibes un alta pendiente desde **Socios** o **Recepción**, usa los botones **En espera** y **En Espera (N)** para guardar y retomar ventas locales sin perder ningún artículo.

> IMPORTANTE: Las membresías pagas no se activan sin un cobro confirmado en el Punto de Venta, salvo que cuentes con permiso especial de cortesía o con la autorización de un supervisor (por PIN presencial o solicitud remota). Si anulas una venta cuando el socio aún no registró asistencias en esa membresía, la suscripción se cancela automáticamente.
    `.trim(),
  },
  {
    id: 'gym-socios-qr',
    title: 'Gimnasio: Registro de socios, pase QR y congelamiento',
    category: 'Gimnasio y Membresías',
    summary: 'Alta rápida de socios, descarga y renovación del código QR personal, cambios de fecha de inicio y congelamientos.',
    tags: ['socios', 'clientes', 'qr', 'congelamiento', 'vigencia'],
    verticals: ['GYM'],
    anyPermissions: ['customers:read', 'subscriptions:read'],
    markdown: `
# Ficha de socios, pase QR y vigencias

![Ciclo de Vida de la Suscripción y Freeze](/assets/wiki-diagrams/ciclo_vida_suscripcion.svg)

## Operación diaria en recepción
1. Desde **Clientes y Miembros**, pulsa **Nuevo Socio** para completar sus datos de identificación (el número de documento agiliza el ingreso sin tarjeta) y contacto de emergencia.
2. Cada socio obtiene al instante su **código QR personal**, listo para descargar como imagen o reemitir con un clic en caso de pérdida.
3. Si una membresía aún no tiene asistencias usadas, puedes ajustar su **fecha de inicio**. Cuando un socio viaje o se ausente por motivo médico, aplica un **Congelamiento (Freeze)** desde su ficha y el sistema extenderá automáticamente la fecha de vencimiento por los días pausados.
    `.trim(),
  },
  {
    id: 'gym-recepcion-kiosco',
    title: 'Gimnasio: Control en Recepción, Monitor en Vivo y Kiosco QR',
    category: 'Gimnasio y Membresías',
    summary: 'Valida ingresos en escritorio o modo pantalla completa desatendida con lector QR/documento y panel En Vivo.',
    tags: ['recepcion', 'kiosco', 'qr', 'asistencia', 'acceso'],
    verticals: ['GYM'],
    anyPermissions: ['access:checkin', 'access:checkin_kiosk', 'access:live_feed'],
    markdown: `
# Control de acceso y terminal de Kiosco

![Validación Multi-Plan, Kiosco QR/CI y Stream en Vivo](/assets/wiki-diagrams/control_acceso_recepcion_kiosco.svg)

## Recepción y pantalla de Kiosco
1. En **Recepción y Vigencias** puedes buscar socios al instante, validar su entrada, revisar el motivo si un pase está vencido o congelado y consultar el historial diario de accesos.
2. Haz clic en **En Vivo** en la barra superior para abrir el panel deslizante con cada marcación en tiempo real sin interrumpir lo que estás haciendo.
3. Al abrir **Control de Acceso (Kiosco)**, se despliega en una pestaña independiente lista para pantalla completa donde los socios escanean su QR con la cámara o digitan su documento. Si la conexión cae momentáneamente, el kiosco registra la entrada de respaldo y la sincroniza al reconectar.

## Teclado o Lector USB Exclusivo para Kiosco (Windows)
Si usas la misma PC para cobrar en caja mientras los socios digitan su carnet en un segundo teclado o lector USB:
1. Descarga y ejecuta **Tecton Kiosk Bridge** (\`tecton-kiosk-bridge.exe\`) desde el enlace proporcionado por tu administrador. Verás una ventana de confirmación y el ícono con la letra **T** junto al reloj de Windows.
2. Haz doble clic en el ícono **T**, selecciona tu teclado o lector USB de la lista (o usa **Detectar presionando 1 tecla**) y confirma en el monitor en vivo que las teclas queden aisladas.
3. En **Configuración → Parámetros del Sistema → Gimnasio / Suscripciones**, selecciona **Agente Local Windows** en *Estrategia de Lectura Independiente en Kiosco*.

### Activar Modo 2 Determinístico (Driver Interception en Windows)
Para un aislamiento total que garantice que ninguna tecla rápida escape hacia otras ventanas:
1. Descarga **Interception** desde el repositorio oficial: https://github.com/oblitum/Interception/releases y descomprime el archivo descargado.
2. Copia el archivo **interception.dll** (carpeta \`library\\x64\`) junto a \`tecton-kiosk-bridge.exe\`.
3. Abre **Símbolo del sistema (CMD) como Administrador**, entra a la carpeta \`command line installer\` y ejecuta: \`install-interception.exe /install\`.
4. **Reinicia la PC**. Al iniciar nuevamente **Tecton Kiosk Bridge** (ícono **T**), selecciona **Modo 2: Driver Kernel (Interception)** en la ventana de control.
    `.trim(),
  },
];
