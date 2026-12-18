import type {
  VerticalMenuChildDto,
  VerticalMenuItemDto,
  VerticalMenuSectionDto,
} from '../types/api';

export interface SolarIconOption {
  value: string;
  label: string;
}

export const MENU_ICON_OPTIONS: SolarIconOption[] = [
  { value: 'pos-terminal', label: 'Terminal POS' },
  { value: 'wallet-money', label: 'Caja / Billetera' },
  { value: 'how-to-reg', label: 'Recepción / Check-in' },
  { value: 'id-card', label: 'Credencial / Socios' },
  { value: 'fitness', label: 'Gimnasio / Planes' },
  { value: 'qr-code', label: 'Kiosco / Código QR' },
  { value: 'chef-hat', label: 'Catálogo / Productos' },
  { value: 'store', label: 'Tienda / Comercio' },
  { value: 'tag', label: 'Etiqueta / Precios' },
  { value: 'box-minimalistic', label: 'Inventario / Stock' },
  { value: 'chart-square', label: 'Finanzas / Reportes' },
  { value: 'pie-chart', label: 'Centro de Reportes / Gráficos' },
  { value: 'buildings-2', label: 'Empresa / Sucursales' },
  { value: 'users-group', label: 'Equipo / Usuarios' },
  { value: 'shield-user', label: 'Seguridad / Roles' },
  { value: 'settings', label: 'Configuración' },
  { value: 'tune', label: 'Parámetros / Ajustes' },
  { value: 'bolt', label: 'Reglas / Motor' },
  { value: 'trash-bin', label: 'Papelera / Archivado' },
  { value: 'utensils', label: 'Restaurante / Menú' },
  { value: 'shopping-bag', label: 'Comercio / Tienda' },
  { value: 'receipt-list', label: 'Comprobantes / Listado' },
  { value: 'book-open', label: 'Ayuda / Wiki' },
  { value: 'calendar', label: 'Calendario / Agenda' },
  { value: 'grid', label: 'Módulos / Grilla' },
  { value: 'list', label: 'Lista General' },
];

export interface ErpScreenPreset {
  id: string;
  label: string;
  shortLabel: string;
  icon: string;
  route: string;
  queryParams?: Record<string, string>;
  testId: string;
  exactRoute?: boolean;
  requiredCapability?: string;
  permissions?: string[];
  anyPermissions?: string[];
  roles?: string[];
  programCode?: string;
}

export const ERP_SCREEN_PRESETS: ErpScreenPreset[] = [
  { id: 'pos', label: 'Punto de Venta (POS)', shortLabel: 'POS', icon: 'pos-terminal', route: '/pos', testId: 'nav-pos', permissions: ['pos:access'], programCode: 'POS_TERMINAL' },
  { id: 'cash-control', label: 'Control de Caja', shortLabel: 'Caja', icon: 'wallet-money', route: '/cash-control', testId: 'nav-cash-control', permissions: ['finance:shifts'], programCode: 'CASH_CONTROL' },
  { id: 'customers', label: 'Clientes', shortLabel: 'Clientes', icon: 'id-card', route: '/customers', testId: 'nav-customers', requiredCapability: 'hasCustomers', permissions: ['customers:read'], programCode: 'CRM_CUSTOMERS' },
  { id: 'gym-reception', label: 'Recepción y Vigencias', shortLabel: 'Recepción', icon: 'how-to-reg', route: '/subscriptions/reception', testId: 'nav-gym-reception', requiredCapability: 'hasSubscriptions', anyPermissions: ['subscriptions:read', 'access:checkin'], programCode: 'ACCESS_RECEPTION' },
  { id: 'gym-plans', label: 'Planes y Triggers', shortLabel: 'Planes', icon: 'fitness', route: '/subscriptions/plans', testId: 'nav-gym-plans', requiredCapability: 'hasSubscriptions', permissions: ['subscription_plans:read'], programCode: 'SUBSCRIPTIONS_PLANS' },
  { id: 'gym-kiosk', label: 'Kiosco de Acceso', shortLabel: 'Kiosco', icon: 'qr-code', route: '/subscriptions/kiosk', testId: 'nav-gym-kiosk', requiredCapability: 'hasAccessControl', permissions: ['access:checkin_kiosk'], programCode: 'ACCESS_KIOSK' },
  { id: 'staff', label: 'Personal', shortLabel: 'Personal', icon: 'users-group', route: '/staff', testId: 'nav-staff', anyPermissions: ['staff:read', 'staff:write', 'compensation:read'], programCode: 'STAFF_MANAGEMENT' },
  { id: 'scheduling', label: 'Horarios y Turnos', shortLabel: 'Horarios', icon: 'calendar', route: '/scheduling', testId: 'nav-scheduling', anyPermissions: ['scheduling:read', 'scheduling:write'], programCode: 'SCHEDULING_CALENDAR' },
  { id: 'catalog-dishes', label: 'Productos / Servicios', shortLabel: 'Catálogo', icon: 'chef-hat', route: '/catalog', queryParams: { tab: 'dishes' }, testId: 'nav-catalog-dishes', programCode: 'CATALOG_ITEMS' },
  { id: 'catalog-menus', label: 'Menús / Listas de Venta', shortLabel: 'Menús', icon: 'calendar', route: '/catalog', queryParams: { tab: 'menus' }, testId: 'nav-catalog-menus', requiredCapability: 'hasDailyMenus', programCode: 'CATALOG_MENUS' },
  { id: 'catalog-combos', label: 'Combos / Packs', shortLabel: 'Combos', icon: 'grid', route: '/catalog', queryParams: { tab: 'combos' }, testId: 'nav-catalog-combos', programCode: 'CATALOG_COMBOS' },
  { id: 'catalog-modifiers', label: 'Complementos', shortLabel: 'Compl.', icon: 'tune', route: '/catalog', queryParams: { tab: 'modifiers' }, testId: 'nav-catalog-modifiers', requiredCapability: 'hasModifiers', programCode: 'CATALOG_MODIFIERS' },
  { id: 'catalog-categories', label: 'Categorías', shortLabel: 'Categ.', icon: 'tag', route: '/catalog', queryParams: { tab: 'categories' }, testId: 'nav-catalog-categories', programCode: 'CATALOG_CATEGORIES' },
  { id: 'catalog-ingredients', label: 'Insumos / Materias Primas', shortLabel: 'Insumos', icon: 'box-minimalistic', route: '/catalog', queryParams: { tab: 'ingredients' }, testId: 'nav-catalog-ingredients', requiredCapability: 'hasRecipes', programCode: 'CATALOG_RECIPES' },
  { id: 'catalog-rules', label: 'Reglas de Precios', shortLabel: 'Reglas', icon: 'bolt', route: '/catalog', queryParams: { tab: 'rules' }, testId: 'nav-catalog-rules', programCode: 'CATALOG_RULES' },
  { id: 'inventory-stock', label: 'Stock Actual', shortLabel: 'Stock', icon: 'box-minimalistic', route: '/inventory', queryParams: { tab: 'stock' }, testId: 'nav-inventory-stock', permissions: ['inventory:read'], programCode: 'INVENTORY_STOCK' },
  { id: 'inventory-batch-load', label: 'Cargar Compra / Lotes', shortLabel: 'Compras', icon: 'box-minimalistic', route: '/inventory', queryParams: { tab: 'batch-load' }, testId: 'nav-inventory-batch-load', permissions: ['inventory:read'], programCode: 'INVENTORY_BATCH_LOAD' },
  { id: 'inventory-batch-history', label: 'Bitácora de Lotes', shortLabel: 'Lotes', icon: 'receipt-list', route: '/inventory', queryParams: { tab: 'batch-history' }, testId: 'nav-inventory-batch-history', permissions: ['inventory:read'], programCode: 'INVENTORY_BATCH_HISTORY' },
  { id: 'inventory-kardex', label: 'Movimientos y Kardex', shortLabel: 'Kardex', icon: 'list', route: '/inventory', queryParams: { tab: 'kardex' }, testId: 'nav-inventory-kardex', permissions: ['inventory:read'], programCode: 'INVENTORY_KARDEX' },
  { id: 'finance', label: 'Finanzas y Arqueos', shortLabel: 'Finanzas', icon: 'chart-square', route: '/finance', testId: 'nav-finance', anyPermissions: ['finance:reports', 'finance:shifts_supervisor', 'finance:expenses_approve', 'reports:view'], programCode: 'FINANCE_REPORTS' },
  { id: 'reports-center', label: 'Centro de Reportes', shortLabel: 'Reportes', icon: 'pie-chart', route: '/reports', testId: 'nav-reports', anyPermissions: ['reports:view', 'access:logs_read', 'compensation:read', 'inventory:read'], programCode: 'REPORTS_CENTER' },
  { id: 'company', label: 'Empresa y Sucursales', shortLabel: 'Empresa', icon: 'buildings-2', route: '/company', queryParams: { tab: 'company' }, testId: 'nav-company', permissions: ['company:read'], programCode: 'COMPANY_BRANCHES' },
  { id: 'company-branches', label: 'Sucursales', shortLabel: 'Sucursales', icon: 'buildings-2', route: '/company', queryParams: { tab: 'branches' }, testId: 'nav-company-branches', permissions: ['branches:read'], programCode: 'COMPANY_BRANCHES' },
  { id: 'users', label: 'Gestión de Usuarios', shortLabel: 'Usuarios', icon: 'users-group', route: '/company', queryParams: { tab: 'users' }, testId: 'nav-users', permissions: ['users:read'], programCode: 'USERS_MANAGEMENT' },
  { id: 'roles', label: 'Roles y Privilegios', shortLabel: 'Roles', icon: 'shield-user', route: '/company', queryParams: { tab: 'roles' }, testId: 'nav-roles', anyPermissions: ['users:read', 'roles:manage'], roles: ['ADMIN_TENANT', 'SUPERADMIN'], programCode: 'ROLES_PRIVILEGES' },
  { id: 'company-trash', label: 'Papelera', shortLabel: 'Papelera', icon: 'trash-bin', route: '/company', queryParams: { tab: 'trash' }, testId: 'nav-company-trash', permissions: ['company:recycle_bin'], roles: ['ADMIN_TENANT', 'SUPERADMIN'], programCode: 'COMPANY_RECYCLE_BIN' },
  { id: 'parameters', label: 'Parámetros del Sistema', shortLabel: 'Parám.', icon: 'tune', route: '/settings/parameters', testId: 'nav-parameters', permissions: ['settings:read'], programCode: 'SETTINGS_PARAMETERS' },
  { id: 'reporting', label: 'Reportería y Comprobantes', shortLabel: 'Tickets', icon: 'receipt-list', route: '/settings/reporting', testId: 'nav-reporting', permissions: ['settings:read'], programCode: 'SETTINGS_REPORTING' },
  { id: 'help-wiki', label: 'Centro de Ayuda / Wiki', shortLabel: 'Wiki', icon: 'book-open', route: '/help/wiki', testId: 'nav-help-wiki', programCode: 'HELP_WIKI' },
];

export function swapArrayItems<T>(list: readonly T[], index: number, delta: -1 | 1): T[] {
  const target = index + delta;
  if (target < 0 || target >= list.length) {
    return [...list];
  }
  const copy = [...list];
  const [moved] = copy.splice(index, 1);
  copy.splice(target, 0, moved);
  return copy;
}

export function generateUniqueMenuId(prefix: string, existingIds: Set<string>): string {
  let idx = 1;
  while (existingIds.has(`${prefix}-${idx}`)) {
    idx += 1;
  }
  return `${prefix}-${idx}`;
}

export function collectAllMenuIds(sections: readonly VerticalMenuSectionDto[]): Set<string> {
  const ids = new Set<string>();
  for (const s of sections) {
    ids.add(s.id);
    for (const item of s.items) {
      ids.add(item.id);
      for (const child of item.children ?? []) {
        ids.add(child.id);
      }
    }
  }
  return ids;
}

export function moveSectionInMenu(
  sections: readonly VerticalMenuSectionDto[],
  sectionIndex: number,
  delta: -1 | 1,
): VerticalMenuSectionDto[] {
  return swapArrayItems(sections, sectionIndex, delta);
}

export function moveItemWithinSection(
  sections: readonly VerticalMenuSectionDto[],
  sectionIndex: number,
  itemIndex: number,
  delta: -1 | 1,
): VerticalMenuSectionDto[] {
  return sections.map((sec, sIdx) =>
    sIdx === sectionIndex ? { ...sec, items: swapArrayItems(sec.items, itemIndex, delta) } : sec,
  );
}

export function moveItemToAnotherSection(
  sections: readonly VerticalMenuSectionDto[],
  fromSectionIndex: number,
  itemIndex: number,
  toSectionIndex: number,
): VerticalMenuSectionDto[] {
  if (fromSectionIndex === toSectionIndex) {
    return [...sections];
  }
  const sourceSection = sections[fromSectionIndex];
  const item = sourceSection?.items[itemIndex];
  if (!sourceSection || !item || !sections[toSectionIndex]) {
    return [...sections];
  }
  return sections.map((sec, idx) => {
    if (idx === fromSectionIndex) {
      return { ...sec, items: sec.items.filter((_, iIdx) => iIdx !== itemIndex) };
    }
    if (idx === toSectionIndex) {
      return { ...sec, items: [...sec.items, item] };
    }
    return sec;
  });
}

export function moveChildWithinGroup(
  sections: readonly VerticalMenuSectionDto[],
  sectionIndex: number,
  itemIndex: number,
  childIndex: number,
  delta: -1 | 1,
): VerticalMenuSectionDto[] {
  return sections.map((sec, sIdx) => {
    if (sIdx !== sectionIndex) return sec;
    return {
      ...sec,
      items: sec.items.map((item, iIdx) => {
        if (iIdx !== itemIndex) return item;
        return { ...item, children: swapArrayItems(item.children ?? [], childIndex, delta) };
      }),
    };
  });
}

export function promoteChildToLevel1(
  sections: readonly VerticalMenuSectionDto[],
  sectionIndex: number,
  itemIndex: number,
  childIndex: number,
): VerticalMenuSectionDto[] {
  const sec = sections[sectionIndex];
  const parentItem = sec?.items[itemIndex];
  const child = parentItem?.children?.[childIndex];
  if (!sec || !parentItem || !child) {
    return [...sections];
  }

  const promoted: VerticalMenuItemDto = {
    id: child.id,
    label: child.label,
    shortLabel: child.label.split(/\s+/)[0].slice(0, 14),
    icon: parentItem.icon || 'list',
    route: child.route,
    queryParams: child.queryParams,
    testId: child.testId || `nav-${child.id}`,
    exactRoute: child.exactRoute,
    defaultExpanded: false,
    visible: child.visible ?? true,
    requiredCapability: child.requiredCapability,
    permissions: child.permissions,
    anyPermissions: child.anyPermissions,
    roles: child.roles,
    programCode: child.programCode ?? null,
    children: [],
  };

  return sections.map((s, sIdx) => {
    if (sIdx !== sectionIndex) return s;
    const nextItems: VerticalMenuItemDto[] = [];
    s.items.forEach((it, iIdx) => {
      if (iIdx === itemIndex) {
        nextItems.push({
          ...it,
          children: (it.children ?? []).filter((_, cIdx) => cIdx !== childIndex),
        });
        nextItems.push(promoted);
      } else {
        nextItems.push(it);
      }
    });
    return { ...s, items: nextItems };
  });
}

export function demoteItemToGroup(
  sections: readonly VerticalMenuSectionDto[],
  fromSectionIndex: number,
  fromItemIndex: number,
  targetSectionIndex: number,
  targetItemIndex: number,
): VerticalMenuSectionDto[] {
  const sourceItem = sections[fromSectionIndex]?.items[fromItemIndex];
  const targetGroup = sections[targetSectionIndex]?.items[targetItemIndex];
  if (
    !sourceItem ||
    !targetGroup ||
    !sourceItem.route ||
    (sourceItem.children && sourceItem.children.length > 0) ||
    (fromSectionIndex === targetSectionIndex && fromItemIndex === targetItemIndex)
  ) {
    return [...sections];
  }

  const newChild: VerticalMenuChildDto = {
    id: sourceItem.id,
    label: sourceItem.label,
    route: sourceItem.route,
    queryParams: sourceItem.queryParams,
    testId: sourceItem.testId || `nav-${sourceItem.id}`,
    exactRoute: sourceItem.exactRoute,
    visible: sourceItem.visible ?? true,
    requiredCapability: sourceItem.requiredCapability,
    permissions: sourceItem.permissions,
    anyPermissions: sourceItem.anyPermissions,
    roles: sourceItem.roles,
    programCode: sourceItem.programCode ?? null,
  };

  return sections.map((sec, sIdx) => {
    let items = sec.items;
    if (sIdx === targetSectionIndex) {
      items = items.map((it, iIdx) =>
        iIdx === targetItemIndex
          ? { ...it, children: [...(it.children ?? []), newChild] }
          : it,
      );
    }
    if (sIdx === fromSectionIndex) {
      items = items.filter((_, iIdx) => iIdx !== fromItemIndex);
    }
    return { ...sec, items };
  });
}

export function moveChildToAnotherGroup(
  sections: readonly VerticalMenuSectionDto[],
  fromSectionIndex: number,
  fromItemIndex: number,
  childIndex: number,
  targetSectionIndex: number,
  targetItemIndex: number,
): VerticalMenuSectionDto[] {
  if (fromSectionIndex === targetSectionIndex && fromItemIndex === targetItemIndex) {
    return [...sections];
  }
  const child = sections[fromSectionIndex]?.items[fromItemIndex]?.children?.[childIndex];
  const targetGroup = sections[targetSectionIndex]?.items[targetItemIndex];
  if (!child || !targetGroup) {
    return [...sections];
  }

  return sections.map((sec, sIdx) => ({
    ...sec,
    items: sec.items.map((it, iIdx) => {
      let children = it.children ?? [];
      if (sIdx === fromSectionIndex && iIdx === fromItemIndex) {
        children = children.filter((_, cIdx) => cIdx !== childIndex);
      }
      if (sIdx === targetSectionIndex && iIdx === targetItemIndex) {
        children = [...children, child];
      }
      return { ...it, children };
    }),
  }));
}

export const TAB_MODULE_ROUTES = ['/catalog', '/inventory', '/company'] as const;

export function isTabModuleRoute(route?: string | null): boolean {
  if (!route) return false;
  return TAB_MODULE_ROUTES.includes(route as (typeof TAB_MODULE_ROUTES)[number]);
}

export function togglePinnedAppId(
  pinnedIds: readonly string[],
  appId: string,
  maxPins = 12,
): string[] {
  if (pinnedIds.includes(appId)) {
    return pinnedIds.filter((id) => id !== appId);
  }
  if (pinnedIds.length >= maxPins) {
    return [...pinnedIds];
  }
  return [...pinnedIds, appId];
}

export function movePinnedAppId(
  pinnedIds: readonly string[],
  index: number,
  delta: -1 | 1,
): string[] {
  return swapArrayItems(pinnedIds, index, delta);
}

export interface HubPreviewApp {
  id: string;
  label: string;
  shortLabel: string;
  icon: string;
  route: string;
  tabsCount: number;
  isPinned: boolean;
}

export interface HubPreviewSection {
  id: string;
  caption: string;
  items: HubPreviewApp[];
}

export interface HubPreviewModel {
  pinnedApps: HubPreviewApp[];
  hubSections: HubPreviewSection[];
}

export function deriveHubPreviewModel(
  sections: readonly VerticalMenuSectionDto[],
  defaultPinnedApps?: readonly string[],
): HubPreviewModel {
  const pinnedSet = new Set(defaultPinnedApps ?? []);
  const hubSections: HubPreviewSection[] = [];
  const appsById = new Map<string, HubPreviewApp>();

  for (const sec of sections) {
    if (sec.visible === false) continue;
    const apps: HubPreviewApp[] = [];
    for (const it of sec.items) {
      if (it.visible === false) continue;
      if (it.route) {
        const visibleTabs = (it.children ?? []).filter((ch) => ch.visible !== false);
        const app: HubPreviewApp = {
          id: it.id,
          label: it.label,
          shortLabel: it.shortLabel || it.label,
          icon: it.icon || 'list',
          route: it.route,
          tabsCount: visibleTabs.length,
          isPinned: pinnedSet.has(it.id),
        };
        apps.push(app);
        appsById.set(app.id, app);
      } else {
        for (const ch of it.children ?? []) {
          if (ch.visible === false || !ch.route) continue;
          const app: HubPreviewApp = {
            id: ch.id,
            label: ch.label,
            shortLabel: ch.label,
            icon: it.icon || 'list',
            route: ch.route,
            tabsCount: 0,
            isPinned: pinnedSet.has(ch.id),
          };
          apps.push(app);
          appsById.set(app.id, app);
        }
      }
    }
    if (apps.length > 0) {
      hubSections.push({
        id: sec.id,
        caption: sec.caption,
        items: apps,
      });
    }
  }

  const pinnedApps = (defaultPinnedApps ?? [])
    .map((id) => appsById.get(id))
    .filter((app): app is HubPreviewApp => Boolean(app));

  return { pinnedApps, hubSections };
}
