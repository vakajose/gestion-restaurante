import { SolarIconName } from '../../shared/components/ui/icon/icon.component';

export type WikiTrack = 'starter' | 'area';

export type WikiAreaId =
  | 'pos-caja'
  | 'catalogo-listas'
  | 'inventario-almacen'
  | 'gimnasio-membresias'
  | 'personal-horarios'
  | 'empresa-impresoras';

export interface WikiArea {
  id: WikiAreaId;
  label: string;
  description: string;
  icon: SolarIconName;
  ctaLabel: string;
  ctaRoute: string;
  verticals: ('ALL' | 'RESTAURANT' | 'GYM')[];
}

export interface WikiArticle {
  id: string;
  title: string;
  shortTitle: string;
  track: WikiTrack;
  areaId: WikiAreaId;
  category:
    | 'Primeros Pasos'
    | 'Punto de Venta'
    | 'Caja y Arqueos'
    | 'Catálogo y Ventas'
    | 'Inventario y Stock'
    | 'Gimnasio y Membresías'
    | 'Personal y Horarios'
    | 'Impresión de Tickets'
    | 'Configuración y Seguridad';
  summary: string;
  readTime: string;
  audience: string;
  icon: SolarIconName;
  ctaLabel?: string;
  ctaRoute?: string;
  goal?: string;
  prerequisite?: string;
  hasDiagram?: boolean;
  nextArticleId?: string;
  tags: string[];
  verticals: ('ALL' | 'RESTAURANT' | 'GYM')[];
  permissions?: string[];
  anyPermissions?: string[];
  markdown: string;
}

export const WIKI_AREAS: WikiArea[] = [
  {
    id: 'pos-caja',
    label: 'Punto de Venta y Caja',
    description: 'Turnos, gastos de gaveta, anulaciones y jornadas diarias.',
    icon: 'wallet-money',
    ctaLabel: 'Ir a Control de Caja',
    ctaRoute: '/cash-control',
    verticals: ['ALL'],
  },
  {
    id: 'gimnasio-membresias',
    label: 'Gimnasio, Socios y Kiosco',
    description: 'Planes, altas con Pase QR, congelamientos y control de acceso.',
    icon: 'fitness',
    ctaLabel: 'Ir a Recepción',
    ctaRoute: '/subscriptions/reception',
    verticals: ['GYM'],
  },
  {
    id: 'catalogo-listas',
    label: 'Catálogo y Listas de Ventas',
    description: 'Productos, combos, recetas vendibles y listas reutilizables.',
    icon: 'tag',
    ctaLabel: 'Ir a Catálogo',
    ctaRoute: '/catalog',
    verticals: ['ALL'],
  },
  {
    id: 'inventario-almacen',
    label: 'Inventario y Almacén',
    description: 'Stock, compras por lote, conteo físico y reportes valorizados.',
    icon: 'box-minimalistic',
    ctaLabel: 'Ir a Inventario',
    ctaRoute: '/inventory',
    verticals: ['ALL'],
  },
  {
    id: 'personal-horarios',
    label: 'Personal y Horarios',
    description: 'Disciplinas, plantillas semanales, turnos y liquidaciones.',
    icon: 'users-group',
    ctaLabel: 'Ir a Personal',
    ctaRoute: '/staff',
    verticals: ['ALL'],
  },
  {
    id: 'empresa-impresoras',
    label: 'Empresa e Impresoras',
    description: 'Roles, PIN de supervisor, parámetros e impresoras térmicas.',
    icon: 'settings',
    ctaLabel: 'Ir a Configuración',
    ctaRoute: '/settings/parameters',
    verticals: ['ALL'],
  },
];

export const WIKI_ARTICLES: WikiArticle[] = [
  {
    id: 'acceso-directo-slug',
    title: 'Ingreso rápido y enlace propio de tu negocio',
    shortTitle: 'Enlace de ingreso',
    track: 'starter',
    areaId: 'empresa-impresoras',
    category: 'Primeros Pasos',
    summary: 'Aprende a entrar directo a la pantalla de tu empresa y a instalar el sistema como acceso directo en tu computadora o tablet.',
    readTime: '2 min',
    audience: 'Todos',
    icon: 'link',
    ctaLabel: 'Ir a Aplicaciones',
    ctaRoute: '/apps',
    goal: 'Entrar directo a tu negocio en un clic y fijar el sistema en tu escritorio o tablet.',
    prerequisite: 'Ninguno.',
    nextArticleId: 'apertura-cobro-pos',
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
1. Abre tu **Checklist de Primer Día** desde el enlace al pie del Centro de Ayuda y copia el enlace de acceso de tu negocio.
2. Guárdalo en los favoritos de tu navegador o elige **Instalar aplicación** desde el menú del navegador.
3. Si en algún momento necesitas ingresar a otra sucursal o empresa distinta, pulsa **Cambiar empresa** en la pantalla de bienvenida.

> [TIP] Guarda este enlace como marcador en todos los mostradores para ahorrar tiempo en cada cambio de turno.
    `.trim(),
  },
  {
    id: 'apertura-cobro-pos',
    title: 'Cómo realizar ventas y cobrar en el Punto de Venta',
    shortTitle: 'Tu primer turno',
    track: 'starter',
    areaId: 'pos-caja',
    category: 'Punto de Venta',
    summary: 'Guía paso a paso para elegir productos o servicios, asociar clientes, cobrar y seguir vendiendo aunque se corte internet.',
    readTime: '3 min',
    audience: 'Cajero / Dueño',
    icon: 'pos-terminal',
    ctaLabel: 'Ir al Punto de Venta',
    ctaRoute: '/pos',
    hasDiagram: true,
    goal: 'Abrir tu caja, cobrar en efectivo, QR o tarjeta y emitir el comprobante en segundos.',
    prerequisite: 'Tener al menos un producto, plan o servicio cargado.',
    nextArticleId: 'turnos-arqueo-anulaciones',
    tags: ['pos', 'ventas', 'cobro', 'pagos', 'sin-conexion', 'ticket'],
    verticals: ['ALL'],
    markdown: `
# Vender rápido desde el Punto de Venta

![Ciclo diario de tu turno de caja](/assets/wiki/diagrams/flujo_turno_caja_pos.svg)

El Punto de Venta está pensado para cobrar en segundos con teclado, mouse o pantalla táctil.

![Pantalla real del Punto de Venta con productos y carrito](/assets/wiki/screenshots/pos_cobro.webp)

## Flujo diario de atención
1. Verifica que tengas un **turno de caja abierto**. Si la caja está cerrada, haz clic en el indicador **Caja cerrada** en la esquina superior derecha para abrir tu turno con el monto inicial de efectivo. No tienes que elegir menú: lo define administración.
2. Elige productos, servicios o combos desde el catálogo o usando el buscador superior. Si necesitas aplicar notas u opciones adicionales, selecciona las variantes antes de confirmar.
3. Si corresponde a una suscripción, cliente frecuente o facturación nominativa, vincula al **cliente o socio** antes de cobrar.
4. Pulsa **Cobrar Pedido**, revisa el resumen rápido de ítems, selecciona el medio de pago (**Efectivo**, **QR** o **Tarjeta**) y emite el ticket o comprobante.

> [OFFLINE] No detengas la atención si se corta internet: toda venta cobrada se guarda de forma segura en tu equipo al instante y se sincroniza automáticamente sin duplicarse al volver la conexión.

> [TIP] Si deseas verificar o enviar pendientes manualmente en cuanto vuelva la señal, utiliza el botón **Sincronizar** en la barra superior.

??? No puedo cobrar porque el botón está desactivado
Asegúrate de tener un **turno de caja abierto** y al menos un producto o servicio agregado al carrito.

??? Se cortó internet en medio del turno
Continúa cobrando con normalidad. Todas las ventas se envían solas al recuperar la conexión.
    `.trim(),
  },
  {
    id: 'turnos-arqueo-anulaciones',
    title: 'Control de caja, gastos menores y cierre de turno',
    shortTitle: 'Caja y arqueo',
    track: 'area',
    areaId: 'pos-caja',
    category: 'Caja y Arqueos',
    summary: 'Cómo abrir tu caja, registrar retiros o ingresos de efectivo, reimprimir tickets, anular cobros y realizar el arqueo final sin descuadres.',
    readTime: '4 min',
    audience: 'Cajero / Encargado',
    icon: 'wallet-money',
    ctaLabel: 'Ir a Control de Caja',
    ctaRoute: '/cash-control',
    hasDiagram: true,
    goal: 'Mantener tu gaveta cuadrada durante todo el turno y corregir errores de cobro sin descuadres.',
    prerequisite: 'Tener permisos de caja o supervisión.',
    tags: ['caja', 'arqueo', 'gastos', 'anulacion', 'reimprimir', 'devolver', 'ticket'],
    verticals: ['ALL'],
    anyPermissions: ['finance:shifts', 'finance:shifts_supervisor', 'finance:reports'],
    markdown: `
# Control ordenado de tu caja

![Recorrido de anulación de ticket y destino de stock](/assets/wiki/diagrams/anulacion_ticket_stock.svg)

Mantén siempre cuadrada tu gaveta registrando cada movimiento de entrada y salida de dinero durante el turno.

![Control de Caja con turno abierto, ventas y gastos del día](/assets/wiki/screenshots/control_caja.webp)

## Al abrir tu turno
1. Ingresa el fondo inicial. Si cada cajero tiene su propia caja, elige tu mostrador: tus ventas descuentan de él. Si no queda ninguno libre, pide al administrador que cree otro.
2. Si vendes productos con inventario, revisa en **Mostrador** que esté lo que indica la pantalla y anota lo que encuentres distinto. No se te carga: es el punto de partida de tu turno.

## Durante el turno
- **Nueva solicitud:** Desde **Control de Caja** pides un **Gasto menor**, una **Anulación de venta** o una **Extracción de almacén** para reponer tu mostrador. Lo que pides al almacén se mueve recién cuando se autoriza.
- **Gastos de caja:** Si tu supervisor está contigo, elige **Autorizar ahora con PIN** y el gasto queda aprobado al instante. Si no, elige **Enviar solicitud** y quedará pendiente.
- **Autorizaciones:** En esta pestaña ves todas las solicitudes del turno. Pulsa **Autorizar con PIN** para que el supervisor las apruebe sin cerrar tu sesión, o **Autorizar todas** para aprobarlas con un solo PIN. Los números del teclado cambian de lugar cada vez.
- **Mis Turnos:** Consulta tus turnos ya cerrados y si quedaron cuadrados, con sobrante o con faltante. Solo ves los tuyos.
- **Reimpresión de tickets:** Desde el historial de ventas del turno o detalle de caja puedes volver a imprimir cualquier comprobante en segundos.

## Anulación de tickets cobrados
1. Ubica la venta en el historial del turno y pulsa **Anular**.
2. Según la política configurada por administración, ingresa el **PIN de supervisor** si el sistema lo solicita.
3. En productos físicos o elaborados, elige el destino del stock (**Reponer al almacén** o **Registrar como merma**).
4. Confirma la anulación para actualizar el arqueo de caja al instante.

> ATENCIÓN: Las anulaciones quedan registradas en el historial del turno para respaldo y auditoría de caja.

> [OFFLINE] Puedes anular tickets aunque se corte internet; el movimiento se sincroniza automáticamente al restablecer la señal.

> CONSEJO: Para productos elaborados, verifica siempre si los ingredientes aún están intactos antes de elegir reponer al almacén.

## Cierre de turno (Arqueo)
1. Resuelve las autorizaciones pendientes: mientras quede alguna, no podrás cerrar el turno.
2. Pulsa **Cerrar turno**. Las ventas y los movimientos se pausan mientras cuentas.
3. Cuenta todo el efectivo de la gaveta, incluido el fondo inicial, y escribe el total.
4. Si el turno cuenta mostrador, anota lo que queda de cada producto. Cuando anotes **0**, explica por qué.
5. Revisa y pulsa **Confirmar cierre**. Recién entonces verás lo esperado y las diferencias, en la caja y en el mostrador.
6. El turno queda **En revisión** hasta que un supervisor lo consolide.

> CONSEJO: ¿Te interrumpieron? Pulsa **Guardar y seguir después** y luego **Continuar cierre**. Para volver a vender, pulsa **Cancelar cierre**.

??? Mi turno aparece como Devuelto
Un supervisor pidió corregir el conteo de la caja, del mostrador o de ambos. Entra a **Mis Turnos**, pulsa **Corregir conteo**, lee el motivo y corrige solo lo que anotaste mal.

??? No puedo elegir un mostrador
Está ocupado por el turno de otra persona. Elige uno libre o pide a tu supervisor que revise los turnos abiertos.

??? El botón para cerrar el turno está bloqueado
Queda al menos una autorización pendiente. Pulsa **Revisar autorizaciones**, resuélvela con el PIN del supervisor y vuelve a cerrar.

??? No veo el botón Anular
Verifica con administración si tu usuario cuenta con permiso para anular ventas o si la política exige supervisión presencial.

??? Anulé un ticket pero mi caja muestra diferencia
Revisa el método de pago del ticket anulado (Efectivo, QR o Tarjeta); solo las anulaciones en efectivo descuentan el efectivo esperado de la gaveta.
    `.trim(),
  },
  {
    id: 'catalogo-menu-del-dia',
    title: 'Catálogo, Combos, Listas de Venta y Menús',
    shortTitle: 'Catálogo y Listas',
    track: 'starter',
    areaId: 'catalogo-listas',
    category: 'Catálogo y Ventas',
    summary: 'Cómo organizar categorías, productos directos, elaborados o servicios y armar Listas de Venta reutilizables.',
    readTime: '3 min',
    audience: 'Admin / Dueño',
    icon: 'tag',
    ctaLabel: 'Ir a Catálogo',
    ctaRoute: '/catalog',
    goal: 'Dejar listos tus productos, servicios y Listas de Venta para cobrar rápido en el mostrador.',
    prerequisite: 'Tener permisos de lectura o edición de catálogo.',
    nextArticleId: 'apertura-cobro-pos',
    tags: ['catalogo', 'productos', 'servicios', 'listas-de-venta', 'combos', 'precios', 'menu'],
    verticals: ['ALL'],
    anyPermissions: ['catalog:write', 'catalog:read', 'inventory:read'],
    markdown: `
# Organiza tu oferta comercial en Catálogo

![Catálogo comercial con servicios, productos directos y elaborados](/assets/wiki/screenshots/catalogo_listas.webp)

En **Catálogo** administras todo lo que vendes en cada sucursal y decides cómo se presenta en el Punto de Venta.

## Productos, Servicios y Categorías
- Toda empresa cuenta con la categoría base **General** y puede crear categorías propias con icono y prefijo de código.
- Todos los insumos, suplementos, empaques y mercadería física viven en un único lugar (**Inventario y Almacén**). En **Catálogo** solo decides cómo se vende cada opción:
  - **Producto Físico Directo:** Crea la ficha en almacén en un solo paso o vincula un artículo existente indicando cuántas unidades descuenta cada venta (por ejemplo, **1** para unidad individual o **6** para un six-pack).
  - **Producto Elaborado:** Arma la receta directamente con artículos del almacén, revisa en vivo el **costo base y el margen estimado**, y si falta algún insumo puedes crearlo ahí mismo sin salir del catálogo.
  - **Servicio / Intangible:** Planes, pases diarios, asesorías o atenciones que nunca descuentan almacén físico.

## Listas de Venta (y Menús en Gastronomía)
- Usa **Inclusión** para habilitar categorías completas, tipos de producto o ítems puntuales con cupo limitado o precio promocional.
- En productos de venta directa con inventario, el cupo disponible nunca supera lo que hay en el mostrador.
- Usa **Exclusión** para mantener disponible todo tu catálogo activo excepto determinadas categorías o artículos específicos, heredando siempre los precios y existencias reales sin configuraciones repetitivas.
- También puedes marcar los **días predeterminados de la semana** para que el sistema sugiera la lista correcta al abrir cada jornada.

## Combos y Reglas Automáticas de Precio
- Crea **Combos** combinando ítems fijos o dejando elegir opciones de una categoría; si dejas el precio base en cero, el total se calcula sumando los componentes fijos.
- En **Reglas Automáticas**, configura descuentos por volumen, horarios o monto mínimo que se aplican solos al momento de cobrar.
    `.trim(),
  },
  {
    id: 'jornadas-consolidacion-finanzas',
    title: 'Jornadas y revisión de turnos en Supervisión de Ventas',
    shortTitle: 'Jornadas diarias',
    track: 'area',
    areaId: 'pos-caja',
    category: 'Caja y Arqueos',
    summary: 'Cómo abrir la jornada, reponer los mostradores, revisar cada turno y cerrar el día.',
    readTime: '3 min',
    audience: 'Encargado / Admin',
    icon: 'chart-square',
    ctaLabel: 'Ir a Supervisión de Ventas',
    ctaRoute: '/finance',
    goal: 'Consolidar todos los turnos de la sucursal en un solo cierre diario limpio.',
    tags: ['jornada', 'supervision', 'finanzas', 'consolidado', 'turnos', 'arqueo', 'reposicion'],
    verticals: ['ALL'],
    anyPermissions: ['finance:shifts', 'finance:shifts_supervisor', 'finance:reports'],
    markdown: `
# Jornadas y turnos en Supervisión de Ventas

Las **Jornadas** agrupan todos los turnos de caja de una sucursal en un mismo día operativo y permiten consolidar los resultados al cierre.

## Cómo abrir una Jornada
1. Ingresa a **Supervisión de Ventas**, en la sección **Jornadas**.
2. Selecciona **Catálogo Completo** o combina una o más **Listas de Venta** compatibles para el servicio del día.
3. Si la sucursal tiene habilitada la apertura automática, cuando el primer cajero abra su turno el sistema tomará la lista sugerida para hoy o el catálogo completo sin pasos extra.

## Reponer los mostradores
Si la sucursal usa reposición automática, al abrir la jornada verás qué se trasladará de los almacenes a cada mostrador. Puedes **Confirmar**, **Ajustar en Inventario** o **Continuar sin reponer**. La cantidad diaria de cada producto se define en **Inventario**, en **Almacenes y Mostradores**.

## Revisar los turnos
- En **Turnos** aparecen primero los que están **En revisión**, con la caja y el mostrador lado a lado.
- Si algo está mal anotado, devuelve solo ese cuadre y explica por qué. El cajero lo corrige.
- Si hay diferencia, escribe una nota para consolidar. El inventario se ajusta por la diferencia.
- Si alguna venta no descontó stock, verás un aviso en el turno antes de consolidar.

## Cierre seguro y Consolidado General
- Por control financiero, el sistema impide cerrar la jornada si queda algún turno **abierto**, **en cierre** o **devuelto**.
- Una vez cerrados todos los turnos de caja, pulsa **Cerrar y Consolidar Jornada** para obtener el reporte consolidado con fondo inicial, ventas por método de pago, gastos menores, efectivo esperado, efectivo contado y diferencia neta.

> ATENCIÓN: Si no puedes cerrar la jornada, revisa primero la lista de turnos activos y pide a cada cajero cerrar su arqueo.
    `.trim(),
  },
  {
    id: 'inventario-kardex-lotes',
    title: 'Introducción a Inventario y Almacén',
    shortTitle: 'Introducción',
    track: 'area',
    areaId: 'inventario-almacen',
    category: 'Inventario y Stock',
    summary: 'Panorama inicial de cómo se organiza tu almacén en cinco secciones y cómo se conecta con tus ventas y reportes.',
    readTime: '3 min',
    audience: 'Admin / Almacén',
    icon: 'box-minimalistic',
    ctaLabel: 'Ir a Inventario',
    ctaRoute: '/inventory',
    goal: 'Entender de un vistazo el recorrido completo de tus existencias, desde el alta hasta los reportes.',
    prerequisite: 'Tener permisos de consulta en Inventario y Almacén.',
    nextArticleId: 'inventario-stock-articulos',
    tags: ['inventario', 'almacen', 'introduccion', 'resumen', 'lotes', 'vencimientos', 'conteo', 'compras', 'stock', 'reportes'],
    verticals: ['ALL'],
    permissions: ['inventory:read'],
    markdown: `
# Introducción a Inventario y Almacén

![Inventario y Almacén con stock, lotes y alerta de vencimiento](/assets/wiki/screenshots/inventario_lotes.webp)

El módulo de **Inventario y Almacén** reúne todas tus existencias en un solo lugar, dividido en **cinco secciones** que coinciden con el menú superior de la pantalla. Aquí tienes la vista general y el acceso rápido a la guía detallada de cada una:

1. **Stock y Artículos:** Crea tus categorías, registra artículos uno por uno (o con **Alta Masiva** por Excel y escáner) y elige cuáles también se venden directo en el mostrador.
2. **Compras y Lotes:** Registra ingresos rápidos o compras con factura/recibo, convierte cajas a unidades sueltas y lleva el control de lote y vencimiento.
3. **Conteo Físico:** Audita estanterías en modo normal o **Conteo Ciego**, escanea cada producto y aplica las diferencias encontradas al saldo real.
4. **Cargas y Bajas:** Consulta el historial completo de movimientos y registra consumos internos, mermas, productos vencidos o ingresos excepcionales.
5. **Almacenes y Mostradores:** Separa lo guardado de lo que está a la venta, traslada productos entre lugares y define cuánto reponer cada día en el mostrador.

## Almacén y mostrador
- El **almacén** guarda mercadería; el **mostrador** es el puesto donde se vende. Tus ventas descuentan del mostrador.
- Para surtirlo, usa **Trasladar productos**, o deja que la caja lo pida con una **Extracción de almacén**. El total de la sucursal no cambia.
- Los ingredientes de tus recetas también salen del mostrador: déjalos allí y usa **Avisar y permitir** para que ningún plato se frene.

## Reportes de Inventario en el Centro de Reportes
- **Existencias y Valorización:** Saldos por categoría y naturaleza, con opción de vista **consolidada multi-sucursal**.
- **Lotes, Vencimientos y Costos:** Compara el **costo real de cada lote** frente al **costo promedio**, con alertas claras de lotes vencidos o próximos a vencer.
- **Movimientos y Mermas:** Resumen de compras, ventas, consumo operativo, mermas/vencimientos y ajustes de conteo por rango de fechas.

> [TIP] Empieza leyendo **Stock y Alta de Artículos** para dejar ordenado tu catálogo interno antes de cargar compras o iniciar un conteo físico.
    `.trim(),
  },
  {
    id: 'inventario-stock-articulos',
    title: 'Stock y Alta de Artículos',
    shortTitle: 'Stock y artículos',
    track: 'area',
    areaId: 'inventario-almacen',
    category: 'Inventario y Stock',
    summary: 'Organiza tu árbol de categorías, da de alta artículos individuales o en lote por Excel y decide cuáles se publican para vender.',
    readTime: '4 min',
    audience: 'Admin / Almacén',
    icon: 'box-minimalistic',
    ctaLabel: 'Ir a Stock y Artículos',
    ctaRoute: '/inventory?tab=stock',
    goal: 'Mantener tu lista de artículos ordenada, con existencias claras, stock mínimo y enlace opcional hacia el Punto de Venta.',
    prerequisite: 'Tener permisos de consulta o edición de inventario.',
    nextArticleId: 'inventario-compras-lotes',
    tags: ['inventario', 'stock', 'articulos', 'alta-masiva', 'excel', 'categorias', 'codigo-barras', 'vendible'],
    verticals: ['ALL'],
    permissions: ['inventory:read'],
    markdown: `
# Stock y Alta de Artículos

En la pestaña **Stock y Artículos** administras todo lo que existe en tu almacén: mercadería para reventa, insumos de receta, envases y suministros internos.

## Indicadores superiores y árbol de categorías
- Arriba verás cuatro resúmenes rápidos: **Artículos Activos**, **Valor Total Stock**, **Stock Bajo / Agotado** y alertas de vencimiento.
- En el panel izquierdo puedes crear **categorías y subcategorías** de almacén para filtrar tu lista con un clic. Estas categorías sirven para ordenar el depósito (son independientes de las categorías que ve el cajero en el Punto de Venta).

## Crear un artículo individual
1. Pulsa **Nuevo Artículo** y completa el nombre, la **categoría de almacén**, la **naturaleza** (mercadería, insumo, envase o suministro) y la **unidad base** (unidad, litro, kilogramo, etc.).
2. Si necesitas controlar fechas de caducidad, activa el control de **lotes y vencimientos**, elige la rotación (**FEFO** para sacar primero lo próximo a vencer o **FIFO** para lo más antiguo) y define cuántos días antes quieres recibir alerta.
3. Si el producto se vende tal cual al público, activa **Publicar como Vendible Directo en POS** antes de guardar, elige la **Categoría POS** y define el **Precio de venta**.

> [TIP] Si olvidas elegir una Categoría POS al publicar un artículo nuevo desde aquí, el sistema lo ubica automáticamente en tu primera categoría disponible (normalmente **General**). Después puedes moverlo o asignarlo en cualquier momento desde **Catálogo**.

## Alta Inicial y Carga Masiva (Excel o escáner)
1. Pulsa **Alta Masiva (.xlsx)** para abrir la cuadrícula de carga rápida.
2. Puedes **descargar la Plantilla Oficial (.xlsx)**, subir un archivo **.xlsx / .csv**, **pegar filas desde Excel (Ctrl+V)** o usar el **Modo Ráfaga Escáner** para leer códigos de barras seguidos.
3. Si deseas publicar esos artículos directo en el Punto de Venta, activa **Publicar en Catálogo (POS)** en la barra superior: aparecerán las columnas **Categoría POS** y **Precio Venta** junto con la casilla **Todo** para marcar o desmarcar todas las filas en un clic.
4. Revisa las etiquetas **Listas**, **Observaciones** y **Errores** antes de confirmar.

## Sincronización masiva entre Inventario y Catálogo
- Desde **Stock y Artículos** pulsa **Sincronizar con Catálogo** (o desde **Catálogo** pulsa **Sincronizar con Inventario**) para abrir la vista comparativa en ambas direcciones.
- Puedes buscar, filtrar por naturaleza (**Mercadería** viene seleccionada por defecto), ordenar columnas, marcar **Seleccionar todos**, elegir categoría y precio en línea, y confirmar sin duplicar ningún registro.

> [OFFLINE] La carga masiva guarda un borrador automático en tu computadora mientras escribes o escaneas, para que no pierdas tu avance si se cierra la ventana o baja la señal.

> ATENCIÓN: Si marcas una fila para publicar en Catálogo, debes ingresar un **Precio Venta mayor a 0**.

??? Ya creé el artículo en almacén y ahora quiero venderlo en el Punto de Venta
Pulsa **Sincronizar con Catálogo** desde **Stock y Artículos** para publicarlo individualmente o en lote con su categoría y precio, sin volver a cargarlo.

??? ¿Qué diferencia hay entre la categoría de almacén y la categoría de Catálogo?
La categoría de almacén ordena tu depósito (por ejemplo, *Insumos secos* o *Empaques*). La categoría de Catálogo agrupa lo que el cajero ve en pantalla al cobrar (por ejemplo, *Bebidas*, *Snacks* o *Suplementos*).
    `.trim(),
  },
  {
    id: 'inventario-compras-lotes',
    title: 'Compras y Lotes',
    shortTitle: 'Compras y lotes',
    track: 'area',
    areaId: 'inventario-almacen',
    category: 'Inventario y Stock',
    summary: 'Registra compras con factura o ingresos rápidos, convierte cajas a unidades sueltas y controla fechas de vencimiento por lote.',
    readTime: '4 min',
    audience: 'Admin / Almacén',
    icon: 'receipt-list',
    ctaLabel: 'Ir a Compras y Lotes',
    ctaRoute: '/inventory?tab=batch-load',
    goal: 'Ingresar mercadería al almacén con costos correctos, empaques convertidos automáticamente y vencimientos trazables.',
    prerequisite: 'Tener los artículos previamente creados en **Stock y Artículos**.',
    nextArticleId: 'inventario-conteo-fisico',
    tags: ['inventario', 'compras', 'lotes', 'factura', 'recibo', 'empaque', 'vencimiento', 'recepcion', 'proveedor'],
    verticals: ['ALL'],
    permissions: ['inventory:read'],
    markdown: `
# Compras y Lotes

La pestaña **Compras y Lotes** sirve tanto para **ingresos rápidos sin factura** como para **recepciones formales con comprobante** desde una sola pantalla.

## Paso a paso para registrar una recepción
1. Decide si vas a documentar el ingreso:
   - **Con Comprobante / Factura activado:** elige **Factura de Compra** o **Nota / Recibo**, escribe el **N.º Documento**, el **Proveedor** y una nota opcional.
   - **Desactivado:** queda en modo **Ingreso Rápido** sobre la misma tabla, ideal para reposiciones pequeñas.
2. Agrega artículos escaneando su código de barras en la barra superior o buscándolos con **+ Buscar artículo...**. Si activas **Acumular repetidos**, escanear dos veces el mismo producto suma la cantidad en la misma fila.
3. Si recibiste cajas, packs o bolsas, selecciona el **Empaque** correspondiente: el sistema convierte automáticamente a unidades base y calcula el costo por unidad.
4. En artículos con control de caducidad, completa el **Lote** (si lo dejas vacío se genera uno automático con la fecha del día) y la **Fecha de vencimiento**.
5. Revisa el total y confirma el ingreso para actualizar tu stock y el costo promedio al instante.

## Consultar el Historial de Recepciones
- Pulsa **Historial** en la barra superior del módulo para ver todas las entradas anteriores por fecha, tipo (**Factura**, **Recibo** o **Ingreso Rápido**), número de documento, proveedor, cantidad de líneas y monto total.

> [OFFLINE] Tu recepción mantiene un borrador local en esta computadora mientras agregas filas, para evitar pérdidas si debes atender otra tarea.

> ATENCIÓN: Si un artículo exige fecha de vencimiento y la dejas vacía, el sistema te impedirá confirmar la compra hasta completarla.

> [TIP] Si un producto aún no existe mientras cargas una factura, usa el acceso rápido para crearlo sin perder el resto de las filas que ya ingresaste.

??? Compré una caja de 24 botellas, ¿debo escribir 24 o 1?
Si elegiste el empaque **Caja ×24**, escribe **1** y el sistema sumará automáticamente **24** botellas a tu stock base. Si usas la unidad base, escribe **24**.

??? ¿Cómo corrijo un error en el costo de una compra anterior?
Verifica primero si hubo ventas o salidas posteriores y consulta con administración para registrar el ajuste correspondiente en **Cargas y Bajas** dejando nota clara del documento.
    `.trim(),
  },
  {
    id: 'inventario-conteo-fisico',
    title: 'Conteo Físico',
    shortTitle: 'Conteo físico',
    track: 'area',
    areaId: 'inventario-almacen',
    category: 'Inventario y Stock',
    summary: 'Audita tu almacén por categoría o completo, oculta el saldo teórico en modo Conteo Ciego y aplica las diferencias con respaldo.',
    readTime: '4 min',
    audience: 'Admin / Almacén',
    icon: 'clipboard-list',
    ctaLabel: 'Ir a Conteo Físico',
    ctaRoute: '/inventory?tab=counts',
    goal: 'Comparar lo que realmente tienes en estantería contra lo registrado en el sistema y dejar el stock cuadrado.',
    prerequisite: 'Tener artículos activos en la sucursal seleccionada.',
    nextArticleId: 'inventario-kardex-bajas',
    tags: ['inventario', 'conteo', 'fisico', 'auditoria', 'ciego', 'diferencias', 'sobrante', 'faltante'],
    verticals: ['ALL'],
    permissions: ['inventory:read'],
    markdown: `
# Conteo Físico

Desde **Conteo Físico** puedes realizar inventarios totales o parciales para confirmar que tus existencias reales coinciden con lo registrado en pantalla.

## Cómo ejecutar una sesión de conteo
1. Define el **Alcance**: elige **Todo el almacén** o una categoría específica (ideal para conteos rápidos semanales de productos con mayor rotación).
2. Si deseas que el personal cuente sin ver cuánto marca el sistema, activa **Conteo Ciego**. En ese modo se ocultan las columnas de saldo del sistema, diferencia, costo e impacto en dinero.
3. Escanea cada producto en estantería en **Pistolear código para sumar +1...** o escribe directamente la **Cant. Contada** en la cuadrícula.
4. Usa los **filtros de diferencia** para revisar únicamente faltantes, sobrantes o artículos sin contar, y añade una **Observación** donde corresponda.
5. Cuando termines, revisa la **Variación Neta** y confirma la sesión para actualizar el stock y dejar el registro en el historial.

## Historial de Conteos Físicos
- Abre **Historial** para consultar sesiones pasadas, su estado (**Aplicado**, **Borrador** o **Cancelado**), el alcance auditado, la cantidad de ítems contados y el impacto económico total.

> [OFFLINE] Tu sesión de conteo se guarda automáticamente en esta computadora con un indicador de avance (*X de Y contados*), así puedes pausar y retomar más tarde sin perder lo ya contado.

> ATENCIÓN: Antes de aplicar un conteo, verifica que no haya ventas o entregas físicas de última hora sin registrar para evitar falsos faltantes.

> [TIP] Alterna un **conteo parcial semanal** (bebidas, suplementos o insumos críticos) en lugar de esperar a un cierre general de fin de mes.

??? Escaneé un artículo y no se movió la fila
Comprueba que el código de barras corresponda a un artículo dentro del **Alcance** elegido (si filtraste por una categoría, solo aparecen los artículos de ese grupo).

??? ¿El Conteo Ciego borra las diferencias?
No. Solo oculta los saldos mientras se realiza el conteo; al finalizar, administración revisa las diferencias antes de aplicarlas.
    `.trim(),
  },
  {
    id: 'inventario-kardex-bajas',
    title: 'Movimientos, Cargas y Bajas',
    shortTitle: 'Cargas y bajas',
    track: 'area',
    areaId: 'inventario-almacen',
    category: 'Inventario y Stock',
    summary: 'Consulta el historial completo de entradas y salidas y registra mermas, vencimientos, consumo interno o ingresos excepcionales.',
    readTime: '3 min',
    audience: 'Admin / Almacén',
    icon: 'refresh',
    ctaLabel: 'Ir a Cargas y Bajas',
    ctaRoute: '/inventory?tab=kardex',
    goal: 'Rastrear cada cambio en tu stock y registrar salidas o ingresos excepcionales con motivo claro.',
    prerequisite: 'Tener permisos de consulta en inventario (y de edición para registrar ajustes).',
    tags: ['inventario', 'kardex', 'movimientos', 'cargas', 'bajas', 'merma', 'vencido', 'consumo-interno', 'ajuste', 'bonificacion'],
    verticals: ['ALL'],
    permissions: ['inventory:read'],
    markdown: `
# Movimientos, Cargas y Bajas

En la pestaña **Kardex y Bajas** encuentras el historial detallado de todo lo que entró y salió de tu almacén, junto con el panel lateral para registrar movimientos excepcionales.

## Consultar el historial de movimientos
- Usa el buscador superior para localizar un **artículo**, **lote** o **nota**.
- Filtra rápidamente con los botones de tipo de movimiento para revisar compras, ventas, conteos, bajas o entradas excepcionales.
- Cada fila muestra fecha y hora, artículo, tipo, lote, cantidad movida, saldo resultante, valor estimado y la nota explicativa.

## Registrar una carga excepcional o una baja
1. Abre el panel **Registrar Baja o Ajuste Operativo**.
2. Elige la dirección del movimiento:
   - **Salida / Baja (-):** para **consumo interno**, **producto vencido**, **merma** o **daño**.
   - **Entrada Excepcional (+):** para **sobrante encontrado** o **bonificación sin factura** de un proveedor.
3. Selecciona el **Motivo**, elige el artículo (y el lote si corresponde), ingresa la cantidad exacta y escribe una nota clara para futuras revisiones.
4. Confirma el registro: el saldo se actualiza de inmediato y el movimiento queda asentado en el historial.

## Revisar ventas sin descontar
A veces una venta se cobra bien, pero su stock no se descuenta en ese momento. El sistema lo vuelve a intentar solo.
1. Pulsa **Ventas sin descontar**. El número rojo indica cuántas requieren atención.
2. Si dice **Reintentando**, no tienes que hacer nada. Si dice **Requiere atención**, soporte ya puede verla; si faltaba stock, registra la compra o el ajuste pendiente y avisa a soporte.
3. En **Mostrar**, elige **Cubiertas por un conteo** para ver lo que no se descontó porque un conteo posterior ya había corregido su stock.

> ATENCIÓN: Las bajas por vencimiento o daño no deben cargarse como ventas. Registrarlas aquí mantiene limpias tus ganancias y tus reportes de mermas.

> [TIP] Usa **Compras y Lotes** siempre que haya compra real o ingreso con factura/recibo; reserva **Cargas y Bajas** únicamente para excepciones y pérdidas operativas.

??? No encuentro un artículo para darlo de baja
Verifica que el artículo esté activo en la sucursal seleccionada y revisa si tiene saldo disponible en el lote elegido.

??? ¿Puedo ver un resumen de todas las mermas del mes?
Sí. Ingresa al **Centro de Reportes** y abre **Movimientos y Mermas** para filtrar por rango de fechas.
    `.trim(),
  },
  {
    id: 'impresion-termica-escpos',
    title: 'Configuración de impresoras térmicas ESC/POS',
    shortTitle: 'Impresoras térmicas',
    track: 'area',
    areaId: 'empresa-impresoras',
    category: 'Impresión de Tickets',
    summary: 'Elige cómo imprimir tus comprobantes y recibos desde el navegador, Bluetooth, cable USB o impresora de red local.',
    readTime: '3 min',
    audience: 'Admin',
    icon: 'receipt-list',
    ctaLabel: 'Ir a Reportería',
    ctaRoute: '/settings/reporting',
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
    shortTitle: 'Roles y PIN',
    track: 'area',
    areaId: 'empresa-impresoras',
    category: 'Configuración y Seguridad',
    summary: 'Asigna permisos mínimos por puesto, activa autorizaciones con PIN y ajusta tiempos de bloqueo por inactividad.',
    readTime: '3 min',
    audience: 'Admin / Dueño',
    icon: 'shield-user',
    ctaLabel: 'Ir a Empresa y Roles',
    ctaRoute: '/company',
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

> ATENCIÓN: Evita compartir usuarios entre cajeros para mantener claridad en cada cierre y movimiento registrado.
    `.trim(),
  },
  {
    id: 'gym-planes-pos',
    title: 'Gimnasio: Crear planes y activar membresías desde el POS',
    shortTitle: 'Planes y membresías',
    track: 'starter',
    areaId: 'gimnasio-membresias',
    category: 'Gimnasio y Membresías',
    summary: 'Aprende a enlazar servicios del catálogo con planes de duración o paquetes de sesiones para activar suscripciones al cobrar.',
    readTime: '4 min',
    audience: 'Recepción / Admin',
    icon: 'fitness',
    ctaLabel: 'Ir a Planes',
    ctaRoute: '/subscriptions/plans',
    hasDiagram: true,
    nextArticleId: 'gym-socios-qr',
    tags: ['gimnasio', 'planes', 'membresias', 'pos', 'servicios'],
    verticals: ['GYM'],
    anyPermissions: ['subscription_plans:read', 'pos:access'],
    markdown: `
# Planes y activación automática en el cobro

![Cómo se activa una membresía desde el cobro](/assets/wiki-diagrams/flujo_planes_pos.svg)

![Pantalla de Planes de Suscripción](/assets/wiki/screenshots/gym_planes.webp)

## Cómo configurarlo paso a paso
1. Ingresa a **Planes de Suscripción**, crea el plan eligiendo si funciona por **días calendario** o por **paquete de sesiones**, define las sucursales habilitadas, los días de la semana, el rango horario permitido, el límite de ingresos diarios y cuántos días de congelamiento admite.
2. En **Reglas de Asignación Automática**, busca y enlaza el servicio del catálogo que activa el plan al venderse, o usa **+ Crear Servicio equivalente y asociar** para crear el producto vendible en ese mismo momento sin cambiar de pantalla. También puedes añadir una regla de **Alta de Nuevo Socio** si deseas otorgar una prueba gratuita al registro.
3. Cuando registres o cobres la membresía en el **Punto de Venta**, selecciona al socio antes de confirmar el pago: su vigencia se activará de inmediato o quedará programada automáticamente para iniciar al vencer su plan actual.
4. Si el plan incluye varias disciplinas, complétalo en **Disciplinas y reparto del plan**: agrega cada una, ordénalas por prioridad y revisa que el reparto sume **100 %**. Los planes que sirven en varias sucursales solo admiten disciplinas comunes a todas. Si cambias las de un plan que ya usas, al guardar puedes **crear un plan nuevo** y desactivar el original, o cambiar el mismo plan.
5. Si necesitas pausar un cobro para atender a otra persona o recibes un alta pendiente desde **Socios** o **Recepción**, usa los botones **En espera** y **En Espera (N)** para guardar y retomar ventas locales sin perder ningún artículo.

> IMPORTANTE: Las membresías pagas no se activan sin un cobro confirmado en el Punto de Venta, salvo que cuentes con permiso especial de cortesía o con la autorización de un supervisor (por PIN presencial o solicitud remota). Si anulas una venta cuando el socio aún no registró asistencias en esa membresía, la suscripción se cancela automáticamente.
    `.trim(),
  },
  {
    id: 'gym-socios-qr',
    title: 'Gimnasio: Registro de socios, pase QR y congelamiento',
    shortTitle: 'Socios y Pase QR',
    track: 'area',
    areaId: 'gimnasio-membresias',
    category: 'Gimnasio y Membresías',
    summary: 'Alta rápida de socios, descarga y renovación del código QR personal, cambios de fecha de inicio y congelamientos.',
    readTime: '3 min',
    audience: 'Recepción',
    icon: 'qr-code',
    ctaLabel: 'Ir a Socios',
    ctaRoute: '/customers',
    hasDiagram: true,
    nextArticleId: 'gym-recepcion-kiosco',
    tags: ['socios', 'clientes', 'qr', 'congelamiento', 'vigencia'],
    verticals: ['GYM'],
    anyPermissions: ['customers:read', 'subscriptions:read'],
    markdown: `
# Ficha de socios, pase QR y vigencias

![Estados por los que pasa una membresía](/assets/wiki-diagrams/ciclo_vida_suscripcion.svg)

![Listado de socios con vigencias y Pase QR](/assets/wiki/screenshots/gym_socios_qr.webp)

## Operación diaria en recepción
1. Desde **Clientes y Miembros**, pulsa **Nuevo Socio** para completar sus datos de identificación (el número de documento agiliza el ingreso sin tarjeta) y contacto de emergencia.
2. Cada socio obtiene al instante su **código QR personal**, listo para descargar como imagen o reemitir con un clic en caso de pérdida.
3. Si una membresía aún no tiene asistencias usadas, puedes ajustar su **fecha de inicio**. Cuando un socio viaje o se ausente por motivo médico, aplica un **Congelamiento (Freeze)** desde su ficha y el sistema extenderá automáticamente la fecha de vencimiento por los días pausados.

> CONSEJO: Pide una foto nítida al momento del alta para facilitar la validación visual en horarios pico.
    `.trim(),
  },
  {
    id: 'gym-recepcion-kiosco',
    title: 'Gimnasio: Control en Recepción, Monitor en Vivo y Kiosco QR',
    shortTitle: 'Recepción y Kiosco',
    track: 'starter',
    areaId: 'gimnasio-membresias',
    category: 'Gimnasio y Membresías',
    summary: 'Valida ingresos en escritorio o modo pantalla completa desatendida con lector QR/documento y panel En Vivo.',
    readTime: '3 min',
    audience: 'Recepción',
    icon: 'id-card',
    ctaLabel: 'Ir a Recepción',
    ctaRoute: '/subscriptions/reception',
    hasDiagram: true,
    tags: ['recepcion', 'kiosco', 'qr', 'asistencia', 'acceso'],
    verticals: ['GYM'],
    anyPermissions: ['access:checkin', 'access:checkin_kiosk', 'access:live_feed'],
    markdown: `
# Control de acceso y terminal de Kiosco

![Control de ingreso en recepción, kiosco y panel en vivo](/assets/wiki-diagrams/control_acceso_recepcion_kiosco.svg)

![Recepción y control de suscripciones con bitácora en vivo](/assets/wiki/screenshots/gym_recepcion.webp)

## Recepción y pantalla de Kiosco
1. En **Recepción y Vigencias** puedes buscar socios al instante, validar su entrada, revisar el motivo si un pase está vencido o congelado y consultar el historial diario de accesos.
2. Haz clic en **En Vivo** en la barra superior para abrir el panel deslizante con cada marcación en tiempo real sin interrumpir lo que estás haciendo.
3. Al abrir **Control de Acceso (Kiosco)**, se despliega en una pestaña independiente lista para pantalla completa donde los socios escanean su QR con la cámara o digitan su documento.
4. En planes de varias disciplinas, la **Bitácora de Ingresos** muestra a cuál cuenta cada ingreso. Pulsa **Ajustar** para corregirlo, o **Horarios** en la suscripción para anotar a qué hora suele venir el socio.

> [OFFLINE] Si la conexión cae momentáneamente, el kiosco y recepción registran la entrada de respaldo y la sincronizan al reconectar.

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
  {
    id: 'horarios-y-turnos',
    title: 'Horarios y Turnos: Disciplinas, Salones, Plantillas y Coberturas',
    shortTitle: 'Horarios y Turnos',
    track: 'area',
    areaId: 'personal-horarios',
    category: 'Personal y Horarios',
    summary: 'Desde crear disciplinas y plantillas semanales hasta registrar suplencias, turnos extraordinarios y detectar solapamientos.',
    readTime: '5 min',
    audience: 'Admin / Coordinación',
    icon: 'calendar',
    ctaLabel: 'Ir a Horarios y Turnos',
    ctaRoute: '/scheduling',
    tags: ['horarios', 'turnos', 'calendario', 'disciplinas', 'salones', 'suplencias', 'solapamiento'],
    verticals: ['ALL'],
    anyPermissions: ['scheduling:read', 'scheduling:write'],
    markdown: `
# Horarios y Turnos de Operación

![Calendario de Horarios y Turnos](/assets/wiki/screenshots/horarios_turnos.webp)

Organiza los bloques horarios de tu negocio, desde una rutina sencilla de apertura y cierre hasta clases simultáneas en varios salones con suplencias e instructores dedicados.

## Configuración base (Disciplinas y Salones)
Antes de armar tu calendario semanal, define qué actividades se realizan y en qué espacios físicos:

1. Entra a **Horarios y Turnos** y abre la pestaña **Disciplinas y Salones**.
2. En **Disciplinas y Modalidades**, pulsa **Nueva disciplina**, elige un nombre y un color para distinguirlo rápido en el calendario, y selecciona su modalidad:
   - **Clase dirigida:** clases con horario específico como *Spinning*, *CrossFit*, *Pilates* o *Zumba*.
   - **Área abierta:** atención general continua en un área física, como *Musculación Abierta* o *Atención en Piso*.
3. Si activas **Disciplina de área abierta por defecto**, cualquier socio con plan de acceso libre que marque su entrada durante ese horario quedará vinculado automáticamente a ese turno al evaluar la asistencia del colaborador a cargo.
4. En **Salones y Espacios**, registra cada sala o ambiente de la sucursal (por ejemplo, *Salón Principal*, *Sala Spinning*) con una capacidad referencial de personas.
5. Si ya no usarás temporalmente una disciplina o salón, puedes **Desactivar** el registro para pausarlo sin perder su historial; solo cuando desees retirarlo de forma definitiva usa **Archivar** para enviarlo a la **Papelera** en **Empresa**.

> CONSEJO: Puedes crear una disciplina llamada **Turno Operativo** en modo **Área abierta** si tu negocio no da clases dirigidas y solo necesitas organizar turnos de apertura, tarde o cierre para caja, cocina o recepción.

## Armar tu semana recurrente (Plantillas de Turnos)
Cuando repites los mismos horarios todas las semanas, no cargues día por día:

1. Abre la pestaña **Plantillas de Turnos** y haz clic en **Nueva plantilla**.
2. En el **Paso 1**, asigna un nombre referencial (ejemplo: *Musculación Mañana*), elige la disciplina, el salón y el **colaborador titular** (puedes dejarlo sin asignar al principio y completarlo después).
3. En el **Paso 2**, marca los días de la semana (**Lun** a **Dom**), define la hora de inicio y fin, y fija desde qué fecha entra en vigencia.
4. Si un horario corresponde solo a una temporada o campaña temporal (por ejemplo, *Horario de Verano*), completa también **Vigente hasta** para que deje de proyectarse automáticamente al finalizar esa fecha.
5. Desde la tabla puedes **Pausar** una plantilla en cualquier momento si ese bloque se suspende temporalmente, sin necesidad de volver a configurarlo.

## Operación diaria en el Calendario
La pestaña **Calendario** muestra todos los turnos proyectados a partir de tus plantillas activas junto con los cambios puntuales de cada día:

- **Dos formas de verlo:** cambia arriba entre **Vista Semanal** (7 columnas por día con colores) y **Vista Cronológica** (lista tabular ordenada por fecha y hora).
- **Filtros rápidos:** filtra por **Disciplina**, **Colaborador** o **Salón** y navega entre **Semana anterior**, **Hoy** y **Semana siguiente**.
- **Registrar lo que ocurrió en un turno:** haz clic sobre cualquier turno del calendario para abrir su panel lateral y actualizar el estado de cobertura:
  - **Cubierto:** confirma que el colaborador titular atendió el turno con normalidad.
  - **Suplencia:** cambia el **Instructor suplente** por quien cubrió ese día específico sin alterar la plantilla de las semanas siguientes.
  - **Ausencia** o **Cancelado:** deja constancia de que el colaborador no asistió o que la sesión se suspendió ese día (así tampoco se contabilizará como cubierto en su evaluación).
  - **Revertir excepción:** si te equivocaste al cargar un cambio o una suplencia, este botón devuelve ese día exactamente al estado base de su plantilla.
- **Turno extraordinario:** usa el botón **Turno extraordinario** cuando necesites programar una clase especial, taller de fin de semana o refuerzo puntual fuera de tus plantillas semanales.

## Casos complejos y solapamientos
- **Actividades simultáneas en la misma franja:** si de 18:00 a 19:00 funcionan *Musculación Abierta* con un instructor y *Spinning* en otra sala con otro instructor, no hay ningún conflicto. La etiqueta **Solapamiento** aparece solo cuando dos turnos del mismo horario comparten **colaborador** o **salón**, e indica cuál. Para resolverlo, cambia la asignación o la hora de uno de los dos.
- **Socios con horario libre frente a clases simultáneas:** cuando tus socios tienen acceso libre a cualquier hora sin reserva por clase, las asistencias en esa franja se reflejarán en el turno del área abierta por defecto o aparecerán advertidas en la evaluación cuando coexistan varias disciplinas, para que coordinación tome la decisión final al revisar el detalle.

> IMPORTANTE: Ninguna modificación en una ocurrencia puntual del calendario altera las plantillas futuras. Para cambiar definitivamente el horario o el titular de todas las semanas siguientes, edita directamente la plantilla correspondiente.
    `.trim(),
  },
  {
    id: 'personal-y-compensaciones',
    title: 'Personal: Directorio, Políticas de Pago, Evaluación y Liquidaciones',
    shortTitle: 'Personal y pagos',
    track: 'area',
    areaId: 'personal-horarios',
    category: 'Personal y Horarios',
    summary: 'Administra colaboradores, crea políticas reutilizables de pago (incluyendo participación por valor de sesión), evalúa turnos y genera cortes auditables.',
    readTime: '6 min',
    audience: 'Admin / Dueño',
    icon: 'users-group',
    ctaLabel: 'Ir a Personal',
    ctaRoute: '/staff',
    tags: ['personal', 'colaboradores', 'coaches', 'politicas', 'pagos', 'liquidaciones', 'sesion', 'coberturas', 'asistencia'],
    verticals: ['ALL'],
    anyPermissions: ['staff:read', 'staff:write', 'compensation:read', 'compensation:write'],
    markdown: `
# Gestión de Personal, Políticas de Pago y Liquidaciones

![Gestión de Personal y Políticas de Pago](/assets/wiki/screenshots/personal_pagos.webp)

Administra en un solo lugar a todo tu equipo operativo —instructores, recepcionistas, cajeros, operaciones o limpieza externa— con políticas de compensación reutilizables, evaluación transparente en vivo y cortes de pago auditables.

## Directorio de Colaboradores y Asignación Directa
En la pestaña **Colaboradores** llevas el padrón real de personas que trabajan o prestan servicio en la sucursal:

1. Pulsa **Nuevo colaborador** para abrir el formulario lateral y completa nombre, documento, contacto y especialidad o área.
2. Elige su **Categoría operativa** (*Instructor / Coach*, *Recepción*, *Caja / Mostrador*, *Operaciones / Cocina*, *Limpieza / Mantenimiento* u *Otro rol operativo*) y su **Tipo de vínculo**:
   - **Personal interno:** parte de tu equipo habitual.
   - **Externo / Tercerizado:** proveedores de servicio recurrente o instructores invitados por clase (separados de compras de mercadería).
3. **Usuario del sistema opcional:** si el colaborador además opera el software (por ejemplo, un cajero o recepcionista), puedes enlazarlo en **Usuario del ERP vinculado**. Quienes no usan pantallas se registran sin cuenta de acceso.
4. **Políticas de Pago asignadas:** desde la misma ficha de alta o edición puedes seleccionar su **Política general** (aplica a todos sus turnos) y, si corresponde, añadir **Excepciones por disciplina** (por ejemplo, una política para *Musculación Abierta* y otra distinta para *Spinning*). Cada cambio conserva el historial previo sin sobrescribir acuerdos anteriores.
5. Si una persona deja de trabajar temporalmente o de forma permanente, usa **Desactivar** para pausar su perfil sin perder datos, o **Archivar** para enviarla a **Papelera** en **Empresa** (el sistema bloqueará el archivo si aún tiene cortes pendientes de pago).

## Catálogo Reutilizable en Políticas de Pago
La pestaña **Políticas de Pago** separa la **regla de cálculo** de la persona, para que configures cada esquema una sola vez y puedas asignarlo a varios colaboradores:

1. Pulsa **Nueva política de pago**, dale un nombre claro (ejemplo: *Coach 40% Sesiones Efectivas*, *Recepción Mensual Fijo* o *Clase Spinning por Turno*) y elige una de las **6 estrategias de cálculo**:
   - **Solo evidencia (decisión manual):** muestra turnos, horas y asistencias reales para que decidas e ingreses el monto manualmente al liquidar.
   - **Fijo por período:** acuerdo **Diario**, **Semanal**, **Quincenal** o **Mensual** independiente de la asistencia (ideal para recepción, caja o limpieza).
   - **Por hora trabajada:** tarifa por cada hora de turno cubierto (ideal para personal de planta por franjas horarias).
   - **Fijo por turno / clase:** monto fijo por cada clase o visita cubierta, sin importar cuántos socios asistan.
   - **Por asistente válido:** tarifa fija multiplicada por cada asistencia válida registrada en los turnos del colaborador.
   - **Participación sobre valor de sesión:** calcula automáticamente el valor referencial de cada sesión asistida según el precio real pagado por cada socio en su membresía y aplica un **porcentaje para el colaborador** (ejemplo: **40%**).
2. **Opciones de la estrategia Participación sobre valor de sesión:**
   - **Dividir entre asistencias válidas efectivas (prorrateado por período):** en planes por duración (por ejemplo, mensualidad de Bs. 200), prorratea el monto del plan correspondiente a los días cubiertos dentro del período evaluado y lo divide entre las asistencias válidas reales del socio en ese período. Si el socio asistió a distintos horarios con diferentes instructores, cada instructor recibe exactamente la parte proporcional de las sesiones atendidas en sus turnos.
   - **Dividir entre días o sesiones asignados al plan:** reparte el precio pagado entre toda la duración o sesiones del plan, haya asistido o no el socio (valor referencial estable por sesión). Opcionalmente puedes indicar un **Divisor de días hábiles** menor a la duración del plan (ejemplo: 26 días hábiles al mes en lugar de 30 días calendario).
   - **Planes por sesiones y pases de 1 día:** el valor de cada sesión corresponde al precio pagado dividido entre las sesiones incluidas del plan (en un pase de 1 día equivale al 100% del precio pagado).
   - **Pruebas gratuitas y cortesías:** las asistencias con costo cero aparecen claramente identificadas con la etiqueta **Cortesía** (valor Bs. 0.00) para que siempre quede constancia de que el colaborador atendió a esos socios, sin distorsionar el cálculo monetario.
3. Si eliges **Dividir entre días o sesiones asignados al plan**, decide también qué pasa cuando el socio entra varias veces el mismo día: **Repartir cuota diaria entre ingresos del mismo día** o **Sin tope diario**.
4. Si una política ya no se usará en nuevos acuerdos, puedes **Desactivar** el registro (sin afectar asignaciones históricas) o **Archivar** cuando ya no tenga colaboradores asignados.

## Planes con varias disciplinas: cómo se cuentan los ingresos
En la tarjeta **Cómo se cuentan los ingresos** de **Políticas de Pago** eliges la regla de la sucursal. Con la recomendada, el sistema revisa primero el ajuste del operador, luego el horario habitual del socio y al final la prioridad del plan. Lo que no encaja queda **Pendiente de revisión** y no suma a ningún coach.

![A qué disciplina cuenta cada ingreso](/assets/wiki-diagrams/como_se_cuenta_un_ingreso.svg)

> IMPORTANTE: Si cambias las disciplinas o porcentajes de un plan, los períodos aún sin liquidar se calculan con los valores nuevos. Los ingresos de un período ya pagado no se pueden ajustar.

## Auditar Coberturas y Evaluar en Vivo
- En **Coberturas y Excepciones** (con paginación para períodos largos) verificas **Programados**, **Cubiertos**, **Suplencias** (indicando quién era el titular), **Ausencias** y **Cancelados** antes de liquidar.
- En **Evaluación y Pagos**:
  1. La cabecera destacada muestra claramente al **colaborador en evaluación**, su **estrategia y política vigentes** (más cualquier excepción por disciplina) y permite cambiar de colaborador o abrir su **Historial de políticas**.
  2. Usa los filtros adaptativos (**Desde / Hasta**, **Disciplina**, **Horario / Turno** según la estrategia) o el atajo **Desde último corte** para iniciar justo el día siguiente al último pago registrado.
  3. **Cálculo en vivo sin guardar borradores:** puedes consultar y recalcular todos los días que quieras; el sistema calcula sobre datos reales sin generar registros innecesarios hasta que decidas liquidar.
  4. **Ventana anti-rebote automática:** si un socio marca dos veces seguidas en pocos minutos (ejemplo: 07:00 y 07:05), ambas entradas quedan en la bitácora, pero se cuenta **una sola asistencia válida** dentro de la ventana configurada en **Parámetros del Sistema** (por defecto, **60 minutos**).
  5. **Evidencia transparente:** cuando aplica **Participación sobre valor de sesión**, puedes alternar entre la vista **Por Turno y Plan** y **Consolidado por Plan** para revisar cuántas asistencias tuvo cada plan, el valor referencial de sesión, cortesías, alertas de **Solapamiento** y el monto asignado al colaborador.

## Liquidar Período, Bonos/Descuentos y Evidencia Histórica
1. Pulsa **Liquidar período** para abrir el panel de cierre con el monto calculado y el desglose listo para revisar.
2. Si necesitas agregar incentivos o restar adelantos, añade líneas individuales de **Bono (+)** o **Descuento (−)** con su concepto exacto; el **Total final** se actualiza al instante.
3. Elige cómo registrar el corte:
   - **Guardar Pendiente de Pago:** congela la foto y la evidencia del período en estado **Pendiente de pago**. Mientras permanezca en ese estado puedes pulsar **Editar** para ajustar bonos, descuentos o notas antes del desembolso final.
   - **Confirmar y Marcar Pagado:** solicita confirmación en una ventana crítica y cierra el corte directamente como **Pagado**.
4. Desde la tabla paginada de **Cortes de Liquidación**, pulsa **Ver evidencia** en cualquier corte histórico para consultar en detalle la política que estaba vigente en ese momento, el desglose por turno y por plan, y todos los bonos o descuentos aplicados. También puedes **Anular** un corte pendiente si corresponde rehacer el período.

> CONSEJO: Si en un período ya existe un corte activo que se cruza con las fechas elegidas, el sistema te mostrará una advertencia visible antes de liquidar para evitar pagos duplicados por error.

> IMPORTANTE: Las **Evaluaciones y Liquidaciones** de Personal funcionan de forma independiente a la caja diaria del Punto de Venta, para que puedas usar únicamente el directorio, solo el respaldo de asistencias, o todo el flujo de pagos según lo que necesite tu negocio.
    `.trim(),
  },
];
