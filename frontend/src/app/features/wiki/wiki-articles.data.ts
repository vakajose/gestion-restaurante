export interface WikiArticle {
  id: string;
  title: string;
  category:
    | 'Primeros Pasos'
    | 'Punto de Venta'
    | 'Caja y Arqueos'
    | 'Catálogo y Menú'
    | 'Inventario y Kardex'
    | 'Gimnasio y Membresías'
    | 'Impresión Térmica'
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
    title: 'Enlace directo /t/:slug y acceso rápido',
    category: 'Primeros Pasos',
    summary: 'Cómo ingresar directo a tu empresa sin memorizar el identificador y anclar la app como PWA.',
    tags: ['slug', 'login', 'onboarding', 'pwa', 'atajo'],
    verticals: ['ALL'],
    markdown: `
# Tu enlace único de empresa

Cada negocio registrado cuenta con una URL exclusiva con formato \`/t/tu-empresa\`.

## Beneficios principales
- Recuerda automáticamente tu empresa en este navegador mediante **vinculación local**.
- Evita que cajeros o mozos tengan que escribir el slug manualmente en cada turno.
- Permite anclar el terminal POS como **aplicación de escritorio o tablet (PWA)**.

1. Abre la **Guía Inicial** y copia tu enlace en el **Paso 0**.
2. Guárdalo en tus marcadores (\`Ctrl+D\`) o selecciona **Instalar App** en Chrome/Edge.
3. Si cambias de dispositivo o empresa, usa el botón **Cambiar** en la pantalla de Login.
    `.trim(),
  },
  {
    id: 'apertura-cobro-pos',
    title: 'Operación del POS y modo Offline-First',
    category: 'Punto de Venta',
    summary: 'Flujo completo para cobrar comandas en mesa, para llevar o delivery con respaldo en IndexedDB.',
    tags: ['pos', 'offline', 'dexie', 'cobro', 'modalidad'],
    verticals: ['ALL'],
    markdown: `
# Venta rápida en el Terminal POS

El punto de venta está optimizado para operar sin interrupciones incluso si se cae la conexión a internet.

## Pasos para registrar una venta
1. Asegúrate de tener un **turno de caja abierto** en la sucursal activa.
2. Elige la modalidad en la barra superior (**Sala**, **Llevar**, **Recoger** o **Delivery**).
3. Selecciona los ítems del catálogo y ajusta notas o descuentos autorizados.
4. Pulsa **Cobrar Pedido** y confirma el método de pago (**Efectivo**, **QR** o **Tarjeta**).

> Toda venta se guarda primero en la cola local **Dexie (IndexedDB)** con un identificador idempotente antes de sincronizarse al servidor.

## Indicadores de sincronización
- Si ves pedidos \`PENDING\`, el sistema los enviará automáticamente apenas detecte red.
- También puedes forzar el envío con el botón **Sincronizar** en la barra superior del POS.
    `.trim(),
  },
  {
    id: 'turnos-arqueo-anulaciones',
    title: 'Control de caja, arqueos y anulaciones multi-rubro',
    category: 'Caja y Arqueos',
    summary: 'Apertura, ingresos/egresos de caja menor, arqueo ciego y políticas de anulación de tickets.',
    tags: ['caja', 'arqueo', 'anulacion', 'gastos', 'pin'],
    verticals: ['ALL'],
    anyPermissions: ['finance:shifts', 'finance:shifts_supervisor', 'finance:reports'],
    markdown: `
# Gestión de turnos y control de caja

Mantén cuadre exacto entre el efectivo físico en gaveta y los movimientos digitales registrados.

## Cierre de turno (Arqueo)
- Declara el efectivo contado al finalizar la jornada en **Control de Caja**.
- El sistema contrasta **Efectivo Esperado vs. Declarado** respetando el huso horario oficial de la sucursal.

## Políticas de anulación de comandas
- Si necesitas anular un pedido ya cobrado, ingresa el **PIN de supervisor** cuando el parámetro de seguridad esté activo.
- En el rubro **Restaurante**, puedes indicar si el producto ya fue preparado en cocina o puede devolverse a buffer/stock sin generar mermas falsas.

> IMPORTANTE: Las anulaciones quedan auditadas con fecha, usuario, motivo y efecto exacto en Kardex.
    `.trim(),
  },
  {
    id: 'catalogo-menu-del-dia',
    title: 'Catálogo, Categoría General, Combos, Menús y Reglas de Precios',
    category: 'Catálogo y Menú',
    summary: 'Categoría base General, creador de combos en 2 columnas con autocálculo, menús multi-día y Reglas de Precios.',
    tags: ['catalogo', 'general', 'platos', 'recetas', 'menu', 'combos', 'reglas', 'precios'],
    verticals: ['RESTAURANT'],
    anyPermissions: ['catalog:write', 'inventory:read'],
    markdown: `
# Administración de tu carta gastronómica

Desde **Catálogo** gestionas toda tu oferta comercial por sucursal.

## Categoría Base "General" y Platos
- Toda empresa incluye una categoría base **General** y el sistema protege la última categoría activa para que tu catálogo nunca quede huérfano.
- Asocia **Recetas (BOM)** con selector buscable por nombre para descontar insumos en Kardex (opcional según la estrategia de inventario de cada plato).

## Combos en 2 Columnas y Auto-Cálculo
- El editor de **Combos** organiza a la izquierda los datos y el **Precio Base** destacado, y a la derecha los bloques fijos o dinámicos por categoría.
- Si dejas el **Precio Base en 0** (o sin edición manual), se calcula automáticamente sumando los platos fijos incluidos; si ingresas un precio promocional manualmente, se respeta sin sobrescribirse.

## Menús Reutilizables y Días Predeterminados
- Crea menús filtrando platos por su **Categoría real** y ajusta opcionalmente su **Precio en Menú** (\`overridePrice\`) o su **Cupo diario**.
- Agrega **Combos** con selector buscable (conservando su precio base de catálogo).
- Puedes marcar **varios días predeterminados** por menú; los días ya asignados a otro menú se distinguen en ámbar para reasignarlos con claridad (máximo 1 menú predeterminado por día).

## Reglas de Precios en Catálogo
- La pestaña **Catálogo → Reglas** (\`/catalog?tab=rules\`) centraliza la creación, edición, activación y eliminación de descuentos por monto mínimo, volumen o combinación de platos, que el POS evalúa automáticamente en vivo.
    `.trim(),
  },
  {
    id: 'jornadas-consolidacion-finanzas',
    title: 'Jornadas de Sucursal (N-Menús) y Consolidado en Finanzas',
    category: 'Caja y Arqueos',
    summary: 'Cómo abrir Jornadas combinando menús compatibles, controlar turnos en curso y cerrar el consolidado general.',
    tags: ['jornada', 'finanzas', 'consolidado', 'turnos', 'multi-menu', 'arqueo'],
    verticals: ['ALL'],
    anyPermissions: ['finance:shifts', 'finance:shifts_supervisor', 'finance:reports'],
    markdown: `
# Jornadas Operativas en Finanzas (/finance?tab=sessions)

Las **Jornadas de Servicio** se administran de forma centralizada en **Finanzas → Jornadas**.

## Apertura con Carta Completa o N Menús Compatibles
1. Haz clic en **Abrir Jornada de Servicio**.
2. Elige **Carta Completa** o selecciona uno o más **Menús del Día**.
3. El sistema pre-sugiere el menú predeterminado de hoy (sin alterar tu calendario semanal) y bloquea en tiempo real menús incompatibles que repitan el mismo plato o combo.

> Si el parámetro \`finance.auto_open_full_catalog_session\` está activo, cuando un cajero abre turno sin jornada previa el sistema usa automáticamente el menú predeterminado de hoy o, en su defecto, **Carta Completa**. Si está desactivado, exige que administración abra primero la Jornada en Finanzas.

## Cierre Seguro y Arqueo Consolidado
- El cierre de Jornada queda bloqueado mientras exista al menos un **turno de caja abierto (\`OPEN\`)** para evitar descuadres.
- Cuando todos los cajeros han cerrado sus turnos, **Cerrar y Consolidar Jornada** genera automáticamente el **Consolidado General** con totales de efectivo inicial, ventas por medio de pago, egresos de gaveta, efectivo esperado, real contado y diferencia neta.
    `.trim(),
  },
  {
    id: 'inventario-kardex-lotes',
    title: 'Inventario físico, cargas múltiples y Kardex',
    category: 'Inventario y Kardex',
    summary: 'Registra compras por lote, costos unitarios y audita cada entrada o salida en el Kardex.',
    tags: ['inventario', 'kardex', 'lotes', 'insumos', 'stock'],
    verticals: ['ALL'],
    permissions: ['inventory:read'],
    markdown: `
# Control de existencias y libro Kardex

El almacén centraliza existencias de materia prima, productos pre-elaborados y mercadería terminada de forma desacoplada del catálogo de ventas.

## Flujos clave
1. **Maestro de Ítems:** Crea insumos o revisa aquellos generados por sincronización automática.
2. **Carga Múltiple (Lotes):** Registra facturas de compra indicando cantidad ingresada y costo total de adquisición.
3. **Kardex Valorizado:** Inspecciona cada movimiento automático por venta, ajuste físico o reversa de anulación.
    `.trim(),
  },
  {
    id: 'impresion-termica-escpos',
    title: 'Configuración de impresoras térmicas ESC/POS',
    category: 'Impresión Térmica',
    summary: 'Elige entre Iframe del navegador, Bluetooth BLE, USB Serial o red local LAN/TCP 9100.',
    tags: ['impresora', 'termica', 'escpos', 'bluetooth', 'usb', 'tcp', 'ticket'],
    verticals: ['ALL'],
    permissions: ['settings:read'],
    markdown: `
# Estación de impresión térmica ESC/POS

Dirígete a **Configuración → Reportería y Comprobantes** para configurar el canal de salida de tus tickets en este terminal.

## Canales disponibles
- **Navegador / Sistema (Iframe HTML):** Universal con cualquier impresora instalada en Windows/Linux/macOS.
- **Bluetooth BLE Directo:** Conecta impresoras térmicas portátiles compatibles desde navegador Chromium.
- **USB / Serial Directo (Web Serial):** Envía bytes ESC/POS de alta velocidad (58mm u 80mm) con pulso opcional para gaveta de dinero.
- **Red Local TCP/WiFi (9100):** Envía tickets directo al IP privada \`192.168.x.x\` cuando la sucursal opera en LAN compartida con el backend y el parámetro \`reporting.tcp_printing_enabled\` está activado.

> IMPORTANTE: Por seguridad anti-SSRF, el canal TCP/LAN solo acepta direcciones IP privadas locales y puertos estándar \`9100-9109\`.
    `.trim(),
  },
  {
    id: 'seguridad-roles-parametros',
    title: 'Roles RBAC, PIN operativo y parámetros dinámicos',
    category: 'Configuración y Seguridad',
    summary: 'Reglas de control de acceso, tiempos de inactividad y políticas de sucursal o empresa.',
    tags: ['rbac', 'roles', 'parametros', 'seguridad', 'pin'],
    verticals: ['ALL'],
    permissions: ['settings:read'],
    markdown: `
# Seguridad y parametrización del sistema

Personaliza el comportamiento operativo sin requerir cambios de código desde **Parámetros del Sistema** y **Roles y Permisos**.

## Recomendaciones de endurecimiento
- Activa **Exigir PIN de Supervisor** para anular tickets pagados o superar límites de gasto menor.
- Configura el **Tiempo de Inactividad de Sesión** adecuado para bloquear mostradores desatendidos.
- Usa roles con privilegio mínimo: asigna \`pos:access\` a cajeros y reserva \`settings:read\` o \`users:read\` a administración.
    `.trim(),
  },
  {
    id: 'gym-planes-pos',
    title: 'Gimnasio: Planes, Triggers N:M y activación desde el POS',
    category: 'Gimnasio y Membresías',
    summary: 'Enlaza servicios SERVICE del catálogo con planes de duración o sesiones para activar membresías al cobrar.',
    tags: ['gimnasio', 'planes', 'triggers', 'pos', 'service'],
    verticals: ['GYM'],
    anyPermissions: ['subscription_plans:read', 'pos:access'],
    markdown: `
# Planes y activación automática en POS

![Flujo de Planes y Activación desde POS](/assets/wiki-diagrams/flujo_planes_pos.svg)

## Paso a paso
1. Crea tu ítem vendible en **Catálogo** como tipo **Servicio** (\`SERVICE\`), lo que bloquea automáticamente descuentos de inventario físico.
2. En **Planes y Triggers** (\`/gym/plans\`), configura la modalidad (\`DURATION\` o \`SESSION_PACK\`), sucursales habilitadas y límites de congelamiento.
3. Añade un disparador \`CATALOG_ITEM\` enlazado al servicio del POS (y opcionalmente \`CUSTOMER_ONBOARDING\` para días de prueba).
4. En **POS** (\`/pos\`), vincula al socio registrado antes de confirmar el pago: \`OrderPaidEvent\` activará o encadenará la vigencia al instante.

> IMPORTANTE: Si anulas la orden POS cuando la membresía aún tiene \`0\` asistencias consumidas, el sistema cancelará la suscripción vinculada de forma auditable.
    `.trim(),
  },
  {
    id: 'gym-socios-qr',
    title: 'Gimnasio: Alta de Socios, Pase QR y Freeze',
    category: 'Gimnasio y Membresías',
    summary: 'Registro de ficha fitness, descarga de QR en PNG y reglas de congelamiento o cambio de fecha inicial.',
    tags: ['socios', 'qr', 'freeze', 'vigencia', 'gimnasio'],
    verticals: ['GYM'],
    anyPermissions: ['customers:read', 'subscriptions:read'],
    markdown: `
# Registro de socios, QR digital y ciclo de vida

![Ciclo de Vida de la Suscripción y Freeze](/assets/wiki-diagrams/ciclo_vida_suscripcion.svg)

## Operación recomendada
1. En **Socios y QR** (\`/gym/members\`), registra nombre completo, CI para check-in rápido y contacto de emergencia médica.
2. Al guardar se genera automáticamente su código QR digital descargable en **PNG** o rotable si el socio lo extravía.
3. Un plan en estado \`SCHEDULED\` o \`ACTIVE\` sin usos (\`usedCount == 0\`) permite ajustar su fecha de inicio; aplicar **Freeze** extiende \`endDate\` automáticamente.
    `.trim(),
  },
  {
    id: 'gym-recepcion-kiosco',
    title: 'Gimnasio: Recepción en Vivo, Kiosco QR/CI y Offline',
    category: 'Gimnasio y Membresías',
    summary: 'Validación multi-plan, panel SSE Ingresos en Vivo y terminal Kiosco con contingencia Dexie y botón de cierre.',
    tags: ['recepcion', 'kiosco', 'sse', 'checkin', 'offline'],
    verticals: ['GYM'],
    anyPermissions: ['access:checkin', 'access:checkin_kiosk', 'access:live_feed'],
    markdown: `
# Control de acceso en Recepción y Kiosco autónomo

![Validación Multi-Plan, Kiosco QR/CI y Stream en Vivo](/assets/wiki-diagrams/control_acceso_recepcion_kiosco.svg)

## Recepción y terminal Kiosco
1. Abre **En Vivo** en la barra superior para monitorear ingresos en tiempo real vía SSE sin recargar pantalla.
2. Desde **Kiosco de Acceso** (\`/gym/kiosk\`), los socios escanean su QR o digitan su CI con reinicio automático tras cada resultado.
3. Si falla internet, las marcaciones se encolan en **Dexie** como \`OFFLINE_OPTIMISTIC\` y se concilian al reconectar; al finalizar jornada usa el botón discreto **Salir de sesión**.
    `.trim(),
  },
];
