package com.restaurant.app.core.security;

import com.restaurant.app.core.security.api.RolePublicApi.PermissionCatalogItemDto;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Catálogo maestro de permisos granulares por recurso del sistema (recurso:acción).
 * Permite diseñar roles personalizados a nivel de empresa con asignación precisa de accesos.
 */
public final class SystemPermissions {

    private SystemPermissions() {}

    // 1. Empresa y Sucursales
    public static final String COMPANY_READ = "company:read";
    public static final String COMPANY_WRITE = "company:write";
    public static final String BRANCHES_READ = "branches:read";
    public static final String BRANCHES_WRITE = "branches:write";
    public static final String COMPANY_RECYCLE_BIN = "company:recycle_bin";
    public static final String SETTINGS_READ = "settings:read";
    public static final String SETTINGS_WRITE = "settings:write";

    // 2. Usuarios y Roles
    public static final String USERS_READ = "users:read";
    public static final String USERS_WRITE = "users:write";
    public static final String ROLES_MANAGE = "roles:manage";

    // 3. Catálogo y Composición (BOM)
    public static final String CATALOG_READ = "catalog:read";
    public static final String CATALOG_WRITE = "catalog:write";
    public static final String CATALOG_DELETE = "catalog:delete";
    public static final String PRICING_DELETE = "pricing:delete";

    // 4. Punto de Venta (POS)
    public static final String POS_ACCESS = "pos:access";
    public static final String POS_ORDER_CREATE = "pos:order_create";
    public static final String POS_DISCOUNT_APPLY = "pos:discount_apply";
    public static final String POS_VOID_ITEM = "pos:void_item";
    public static final String POS_KDS = "pos:kds";
    public static final String POS_PRICE_OVERRIDE = "pos:price_override";

    // 5. Inventario y Kardex
    public static final String INVENTORY_READ = "inventory:read";
    public static final String INVENTORY_STOCK_INITIAL = "inventory:stock_initial";
    public static final String INVENTORY_PURCHASE = "inventory:purchase";
    public static final String INVENTORY_ADJUST = "inventory:adjust";
    public static final String INVENTORY_DELETE = "inventory:delete";
    public static final String INVENTORY_TRANSFER = "inventory:transfer";
    public static final String INVENTORY_WAREHOUSES_MANAGE = "inventory:warehouses_manage";
    public static final String INVENTORY_COUNTER_COUNT = "inventory:counter_count";
    public static final String INVENTORY_EXTRACTION_REQUEST = "inventory:extraction_request";

    // 2. Usuarios y Roles (eliminación granular)
    public static final String USERS_DELETE = "users:delete";
    public static final String ROLES_DELETE = "roles:delete";
    public static final String REPORTING_DELETE = "reporting:delete";

    // 6. Finanzas y Turnos
    public static final String FINANCE_SHIFTS = "finance:shifts";
    public static final String FINANCE_SHIFTS_SUPERVISOR = "finance:shifts_supervisor";
    public static final String FINANCE_EXPENSES_CREATE = "finance:expenses_create";
    public static final String FINANCE_EXPENSES_APPROVE = "finance:expenses_approve";
    public static final String FINANCE_REPORTS = "finance:reports";
    public static final String REPORTS_VIEW = "reports:view";

    // 7. Clientes, Suscripciones y Control de Acceso (Gym / Multi-Vertical)
    public static final String CUSTOMERS_READ = "customers:read";
    public static final String CUSTOMERS_WRITE = "customers:write";
    public static final String CUSTOMERS_DELETE = "customers:delete";
    public static final String SUBSCRIPTION_PLANS_READ = "subscription_plans:read";
    public static final String SUBSCRIPTION_PLANS_WRITE = "subscription_plans:write";
    public static final String SUBSCRIPTIONS_READ = "subscriptions:read";
    public static final String SUBSCRIPTIONS_MANAGE = "subscriptions:manage";
    public static final String SUBSCRIPTIONS_FREEZE = "subscriptions:freeze";
    public static final String SUBSCRIPTIONS_CANCEL_USED = "subscriptions:cancel_used";
    public static final String SUBSCRIPTIONS_ASSIGN_WITHOUT_PAYMENT = "subscriptions:assign_without_payment";
    public static final String SUBSCRIPTIONS_DELETE = "subscriptions:delete";
    public static final String ACCESS_CHECKIN = "access:checkin";
    public static final String ACCESS_CHECKIN_KIOSK = "access:checkin_kiosk";
    public static final String ACCESS_LIVE_FEED = "access:live_feed";
    public static final String ACCESS_LOGS_READ = "access:logs_read";

    // 9. Personal Multi-Vertical, Horarios y Compensación (PB-109 / PB-110 / ADR-0041)
    public static final String STAFF_READ = "staff:read";
    public static final String STAFF_WRITE = "staff:write";
    public static final String STAFF_DELETE = "staff:delete";
    public static final String SCHEDULING_READ = "scheduling:read";
    public static final String SCHEDULING_WRITE = "scheduling:write";
    public static final String SCHEDULING_DELETE = "scheduling:delete";
    public static final String COMPENSATION_READ = "compensation:read";
    public static final String COMPENSATION_WRITE = "compensation:write";
    public static final String COMPENSATION_APPROVE = "compensation:approve";
    public static final String COMPENSATION_OVERRIDE_ATTENDANCE = "compensation:override_attendance";

    public static final Set<String> ALL_PERMISSIONS = Collections.unmodifiableSet(new LinkedHashSet<>(Set.of(
        COMPANY_READ, COMPANY_WRITE,
        BRANCHES_READ, BRANCHES_WRITE,
        COMPANY_RECYCLE_BIN,
        SETTINGS_READ, SETTINGS_WRITE, REPORTING_DELETE,
        USERS_READ, USERS_WRITE, USERS_DELETE, ROLES_MANAGE, ROLES_DELETE,
        CATALOG_READ, CATALOG_WRITE, CATALOG_DELETE, PRICING_DELETE,
        POS_ACCESS, POS_ORDER_CREATE, POS_DISCOUNT_APPLY, POS_VOID_ITEM, POS_KDS, POS_PRICE_OVERRIDE,
        INVENTORY_READ, INVENTORY_STOCK_INITIAL, INVENTORY_PURCHASE, INVENTORY_ADJUST, INVENTORY_DELETE,
        INVENTORY_TRANSFER, INVENTORY_WAREHOUSES_MANAGE, INVENTORY_COUNTER_COUNT,
        INVENTORY_EXTRACTION_REQUEST,
        FINANCE_SHIFTS, FINANCE_SHIFTS_SUPERVISOR, FINANCE_EXPENSES_CREATE, FINANCE_EXPENSES_APPROVE, FINANCE_REPORTS, REPORTS_VIEW,
        CUSTOMERS_READ, CUSTOMERS_WRITE, CUSTOMERS_DELETE,
        SUBSCRIPTION_PLANS_READ, SUBSCRIPTION_PLANS_WRITE,
        SUBSCRIPTIONS_READ, SUBSCRIPTIONS_MANAGE, SUBSCRIPTIONS_FREEZE, SUBSCRIPTIONS_CANCEL_USED, SUBSCRIPTIONS_ASSIGN_WITHOUT_PAYMENT, SUBSCRIPTIONS_DELETE,
        ACCESS_CHECKIN, ACCESS_CHECKIN_KIOSK, ACCESS_LIVE_FEED, ACCESS_LOGS_READ,
        STAFF_READ, STAFF_WRITE, STAFF_DELETE,
        SCHEDULING_READ, SCHEDULING_WRITE, SCHEDULING_DELETE,
        COMPENSATION_READ, COMPENSATION_WRITE, COMPENSATION_APPROVE, COMPENSATION_OVERRIDE_ATTENDANCE
    )));

    private static final List<PermissionCatalogItemDto> CATALOG_ITEMS = List.of(
        // POS
        new PermissionCatalogItemDto(POS_ACCESS, "Acceso a Terminal POS", "Permite ingresar a la pantalla de Punto de Venta", "POS"),
        new PermissionCatalogItemDto(POS_ORDER_CREATE, "Crear y Cobrar Ventas", "Permite registrar nuevos pedidos y procesar cobros", "POS"),
        new PermissionCatalogItemDto(POS_DISCOUNT_APPLY, "Aplicar Descuentos y Cortesías", "Autoriza aplicar descuentos manuales o promociones sobre pedidos", "POS"),
        new PermissionCatalogItemDto(POS_VOID_ITEM, "Anular Ítems o Tickets", "Permite anular ítems o tickets ya registrados", "POS"),
        new PermissionCatalogItemDto(POS_KDS, "Monitor de Preparación (KDS)", "Permite ver y despachar pedidos en el monitor de preparación", "POS"),
        new PermissionCatalogItemDto(POS_PRICE_OVERRIDE, "Sobrescribir Precios Manualmente (Precio Libre)", "Permite modificar el precio unitario final de ítems en POS", "POS"),

        // INVENTORY
        new PermissionCatalogItemDto(INVENTORY_READ, "Consultar Existencias y Kardex", "Permite visualizar el inventario actual y el historial del Kardex", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_STOCK_INITIAL, "Cargar Inventario Inicial", "Permite registrar saldos iniciales de artículos de inventario en almacén", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_PURCHASE, "Registrar Compras a Proveedores", "Permite ingresar facturas de compra y recepción de lotes", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_ADJUST, "Ajustes y Mermas de Almacén", "Permite registrar bajas por merma o conteos físicos", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_DELETE, "Archivar Ítems de Inventario", "Permite enviar artículos de inventario a la Papelera tras evaluar impacto", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_TRANSFER, "Trasladar Stock entre Almacenes", "Permite mover productos entre almacenes y mostradores de una sucursal", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_WAREHOUSES_MANAGE, "Administrar Almacenes y Mostradores", "Permite crear, renombrar y desactivar almacenes y mostradores", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_COUNTER_COUNT, "Contar el Mostrador", "Permite ver, verificar y contar el mostrador del turno, sin costos", "INVENTORY"),
        new PermissionCatalogItemDto(INVENTORY_EXTRACTION_REQUEST, "Pedir Extracciones de Almacén", "Permite pedir que se pasen productos del almacén al mostrador", "INVENTORY"),

        // FINANCE
        new PermissionCatalogItemDto(FINANCE_SHIFTS, "Apertura y Cierre de Caja", "Permite abrir turno, realizar arqueo y cerrar caja chica", "FINANCE"),
        new PermissionCatalogItemDto(FINANCE_SHIFTS_SUPERVISOR, "Supervisión y Apertura de Turnos", "Permite aperturar turnos bajo política estricta de supervisión", "FINANCE"),
        new PermissionCatalogItemDto(FINANCE_EXPENSES_CREATE, "Registrar Gastos Menores", "Permite registrar salidas de efectivo de gaveta o gastos operativos", "FINANCE"),
        new PermissionCatalogItemDto(FINANCE_EXPENSES_APPROVE, "Aprobar Gastos de Caja Chica", "Permite autorizar o rechazar gastos registrados por cajeros", "FINANCE"),
        new PermissionCatalogItemDto(FINANCE_REPORTS, "Reportes Financieros y Márgenes", "Permite consultar estados de resultados y rentabilidad", "FINANCE"),
        new PermissionCatalogItemDto(REPORTS_VIEW, "Analítica Operativa", "Permite visualizar tableros e indicadores de ventas", "REPORTS"),

        // CATALOG
        new PermissionCatalogItemDto(CATALOG_READ, "Ver Catálogo", "Permite consultar categorías, productos, servicios, combos y complementos", "CATALOG"),
        new PermissionCatalogItemDto(CATALOG_WRITE, "Administrar Catálogo y Precios", "Permite crear o editar productos, servicios, composiciones (BOM), complementos y precios", "CATALOG"),
        new PermissionCatalogItemDto(CATALOG_DELETE, "Archivar Elementos de Catálogo", "Permite enviar vendibles, combos, categorías, complementos o listas a la Papelera", "CATALOG"),
        new PermissionCatalogItemDto(PRICING_DELETE, "Archivar Reglas y Promociones", "Permite enviar reglas de precios y promociones comerciales a la Papelera", "CATALOG"),

        // ADMIN / USERS / COMPANY / CONFIG
        new PermissionCatalogItemDto(COMPANY_READ, "Ver Datos de Empresa", "Permite visualizar información fiscal y corporativa", "ADMIN"),
        new PermissionCatalogItemDto(COMPANY_WRITE, "Editar Datos de Empresa", "Permite modificar razón social, NIT, slug y logotipo", "ADMIN"),
        new PermissionCatalogItemDto(BRANCHES_READ, "Ver Sucursales", "Permite listar sucursales de la empresa", "ADMIN"),
        new PermissionCatalogItemDto(BRANCHES_WRITE, "Administrar Sucursales", "Permite crear, editar o activar/desactivar sucursales", "ADMIN"),
        new PermissionCatalogItemDto(COMPANY_RECYCLE_BIN, "Acceder a la Papelera y Restaurar", "Permite consultar registros archivados y restaurarlos desde Empresa", "ADMIN"),
        new PermissionCatalogItemDto(USERS_READ, "Ver Personal y Colaboradores", "Permite consultar el listado de usuarios de la empresa", "ADMIN"),
        new PermissionCatalogItemDto(USERS_WRITE, "Administrar Personal y Contraseñas", "Permite crear usuarios, asignar sucursales y resetear claves", "ADMIN"),
        new PermissionCatalogItemDto(USERS_DELETE, "Archivar Personal y Colaboradores", "Permite enviar usuarios de la empresa a la Papelera", "ADMIN"),
        new PermissionCatalogItemDto(ROLES_MANAGE, "Administrar Roles y Permisos", "Permite crear y configurar roles personalizados RBAC", "ADMIN"),
        new PermissionCatalogItemDto(ROLES_DELETE, "Archivar Roles Personalizados", "Permite enviar roles personalizados a la Papelera tras reasignar usuarios", "ADMIN"),
        new PermissionCatalogItemDto(SETTINGS_READ, "Consultar Parámetros Operativos", "Permite ver la configuración de empresa y sucursal", "CONFIG"),
        new PermissionCatalogItemDto(SETTINGS_WRITE, "Modificar Parámetros Operativos", "Permite cambiar reglas operativas de POS, inventario y seguridad", "CONFIG"),
        new PermissionCatalogItemDto(REPORTING_DELETE, "Archivar Plantillas de Impresión", "Permite enviar plantillas personalizadas de impresión a la Papelera", "CONFIG"),

        // CUSTOMERS / GYM / SUBSCRIPTIONS / ACCESS
        new PermissionCatalogItemDto(CUSTOMERS_READ, "Ver Socios y Clientes", "Permite consultar el directorio maestro de clientes y socios", "CUSTOMERS"),
        new PermissionCatalogItemDto(CUSTOMERS_WRITE, "Administrar Socios y Clientes", "Permite registrar, editar, activar/inactivar socios y subir fotografías", "CUSTOMERS"),
        new PermissionCatalogItemDto(CUSTOMERS_DELETE, "Archivar Socios y Clientes", "Permite archivar socios/clientes cancelando suscripciones vigentes y liberando credenciales RFID", "CUSTOMERS"),
        new PermissionCatalogItemDto(SUBSCRIPTION_PLANS_READ, "Ver Planes de Suscripción", "Permite consultar planes configurados y sus activadores de catálogo", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(SUBSCRIPTION_PLANS_WRITE, "Administrar Planes de Suscripción", "Permite crear o editar planes de membresía, reglas y triggers POS", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(SUBSCRIPTIONS_DELETE, "Archivar Planes de Membresía", "Permite enviar planes de suscripción sin membresías vigentes a la Papelera", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(SUBSCRIPTIONS_READ, "Ver Suscripciones de Socios", "Permite consultar vigencias, días y sesiones restantes de socios", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(SUBSCRIPTIONS_MANAGE, "Gestionar Suscripciones", "Permite alta manual, modificación de inicio sin consumo y renovación", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(SUBSCRIPTIONS_FREEZE, "Congelar y Descongelar Planes", "Permite pausar suscripciones activas extendiendo su vigencia", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(SUBSCRIPTIONS_CANCEL_USED, "Anular Suscripciones Consumidas", "Autoriza cancelar suscripciones que ya tienen ingresos registrados", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(SUBSCRIPTIONS_ASSIGN_WITHOUT_PAYMENT, "Asignar Suscripciones sin Pago en POS", "Permite activar suscripciones pagas manualmente sin registrar una venta ni solicitar autorización de supervisor", "SUBSCRIPTIONS"),
        new PermissionCatalogItemDto(ACCESS_CHECKIN, "Registrar Asistencia en Recepción", "Permite validar accesos por QR/CI desde la recepción", "ACCESS"),
        new PermissionCatalogItemDto(ACCESS_CHECKIN_KIOSK, "Operar Kiosco de Auto-Check-In", "Autoriza el modo pantalla dedicada /gym/kiosk exento de timeout", "ACCESS"),
        new PermissionCatalogItemDto(ACCESS_LIVE_FEED, "Ver Feed de Ingresos en Vivo", "Permite abrir la barra lateral SSE de ingresos en tiempo real", "ACCESS"),
        new PermissionCatalogItemDto(ACCESS_LOGS_READ, "Consultar Bitácora de Asistencias", "Permite consultar el historial y motivos de acceso concedido o denegado", "ACCESS"),

        // STAFF / SCHEDULING / COMPENSATION (PB-109 / PB-110 / ADR-0041)
        new PermissionCatalogItemDto(STAFF_READ, "Ver Personal y Colaboradores", "Permite consultar el directorio de personal, categorías y coberturas", "STAFF"),
        new PermissionCatalogItemDto(STAFF_WRITE, "Administrar Personal y Colaboradores", "Permite registrar, editar y activar o inactivar colaboradores", "STAFF"),
        new PermissionCatalogItemDto(STAFF_DELETE, "Archivar Personal y Colaboradores", "Permite enviar colaboradores sin bloqueos operativos a la Papelera", "STAFF"),
        new PermissionCatalogItemDto(SCHEDULING_READ, "Ver Horarios, Turnos y Disciplinas", "Permite consultar el calendario semanal, cronológico, plantillas, disciplinas y salones", "SCHEDULING"),
        new PermissionCatalogItemDto(SCHEDULING_WRITE, "Administrar Horarios, Turnos y Suplencias", "Permite configurar disciplinas, salones, plantillas y registrar suplencias o cancelaciones", "SCHEDULING"),
        new PermissionCatalogItemDto(SCHEDULING_DELETE, "Archivar Turnos, Disciplinas y Salones", "Permite enviar plantillas, disciplinas o salones sin dependencias a la Papelera", "SCHEDULING"),
        new PermissionCatalogItemDto(COMPENSATION_READ, "Ver Evaluación de Turnos y Cortes de Pago", "Permite consultar cruces Turnos × Asistencias, políticas y cortes operativos", "COMPENSATION"),
        new PermissionCatalogItemDto(COMPENSATION_WRITE, "Gestionar Políticas y Borradores de Pago", "Permite configurar políticas y generar o editar borradores de liquidación", "COMPENSATION"),
        new PermissionCatalogItemDto(COMPENSATION_APPROVE, "Aprobar, Pagar o Anular Cortes de Pago", "Autoriza aprobar, marcar como pagado o anular cortes de compensación de personal", "COMPENSATION"),
        new PermissionCatalogItemDto(COMPENSATION_OVERRIDE_ATTENDANCE, "Ajustar Disciplina de un Ingreso", "Permite corregir a qué disciplina cuenta el ingreso de un socio", "COMPENSATION")
    );

    public static List<PermissionCatalogItemDto> getPermissionsCatalog() {
        return CATALOG_ITEMS;
    }

    public static Set<String> getDefaultPermissionsForRole(String roleCode) {
        if (roleCode == null) {
            return Collections.emptySet();
        }

        return switch (roleCode.toUpperCase()) {
            case "SUPERADMIN", "ADMIN_TENANT" -> ALL_PERMISSIONS;
            case "BRANCH_MANAGER" -> Set.of(
                BRANCHES_READ, USERS_READ, USERS_WRITE,
                SETTINGS_READ,
                CATALOG_READ,
                POS_ACCESS, POS_ORDER_CREATE, POS_DISCOUNT_APPLY, POS_VOID_ITEM, POS_KDS, POS_PRICE_OVERRIDE,
                INVENTORY_READ, INVENTORY_STOCK_INITIAL, INVENTORY_PURCHASE, INVENTORY_ADJUST, INVENTORY_TRANSFER,
                INVENTORY_COUNTER_COUNT, INVENTORY_EXTRACTION_REQUEST,
                FINANCE_SHIFTS, FINANCE_SHIFTS_SUPERVISOR, FINANCE_EXPENSES_CREATE, FINANCE_EXPENSES_APPROVE, REPORTS_VIEW,
                CUSTOMERS_READ, CUSTOMERS_WRITE,
                SUBSCRIPTION_PLANS_READ, SUBSCRIPTION_PLANS_WRITE,
                SUBSCRIPTIONS_READ, SUBSCRIPTIONS_MANAGE, SUBSCRIPTIONS_FREEZE,
                ACCESS_CHECKIN, ACCESS_LIVE_FEED, ACCESS_LOGS_READ,
                STAFF_READ, STAFF_WRITE,
                SCHEDULING_READ, SCHEDULING_WRITE,
                COMPENSATION_READ, COMPENSATION_WRITE
            );
            case "CASHIER" -> Set.of(
                BRANCHES_READ,
                CATALOG_READ,
                POS_ACCESS, POS_ORDER_CREATE,
                FINANCE_SHIFTS, FINANCE_EXPENSES_CREATE,
                INVENTORY_COUNTER_COUNT, INVENTORY_EXTRACTION_REQUEST,
                CUSTOMERS_READ, CUSTOMERS_WRITE,
                SUBSCRIPTIONS_READ, SUBSCRIPTIONS_MANAGE,
                ACCESS_CHECKIN, ACCESS_LIVE_FEED
            );
            case "KITCHEN" -> Set.of(
                BRANCHES_READ,
                CATALOG_READ,
                POS_ACCESS, POS_KDS
            );
            default -> Collections.emptySet();
        };
    }
}
