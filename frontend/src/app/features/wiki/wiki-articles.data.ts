export interface WikiArticle {
  id: string;
  title: string;
  category:
    | 'Primeros Pasos'
    | 'Punto de Venta'
    | 'Caja y Arqueos'
    | 'Catálogo y Menú'
    | 'Inventario y Kardex'
    | 'Impresión Térmica'
    | 'Configuración y Seguridad';
  summary: string;
  tags: string[];
  verticals: ('ALL' | 'RESTAURANT')[];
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
    title: 'Catálogo, combos, recetas y Menú del Día',
    category: 'Catálogo y Menú',
    summary: 'Organiza categorías, cartas activas, recetas BOM e ítems del menú ejecutivo diario.',
    tags: ['catalogo', 'platos', 'recetas', 'menu', 'combos'],
    verticals: ['RESTAURANT'],
    anyPermissions: ['catalog:write', 'inventory:read'],
    markdown: `
# Administración de tu carta gastronómica

Desde **Catálogo** gestionas la oferta visible en el POS de cada sucursal.

## Componentes del módulo
- **Platos y Productos:** Define precio base, categoría, imagen o disponibilidad inmediata.
- **Recetas (BOM):** Asocia porciones exactas de insumos del inventario para descuento automático en Kardex.
- **Combos Dinámicos:** Agrupa categorías seleccionables con suplementos opcionales.
- **Menús del Día y Jornadas:** Habilita cartas especiales por turno o día de la semana cuando la sucursal opera por jornada.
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
];
