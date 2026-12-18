import { Injectable, PLATFORM_ID, computed, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { AuthService } from './auth.service';
import { VerticalProfileService } from './vertical-profile.service';
import {
  VerticalCapabilitiesDto,
  VerticalMenuChildDto,
  VerticalMenuItemDto,
  VerticalMenuSectionDto,
} from '../models/company.models';
import { SOLAR_ICON_REGISTRY, SolarIconName } from '../../shared/components/ui';

export const PINNED_NAV_STORAGE_PREFIX = 'tecton_pinned_nav_v1';

export interface AppLauncherItem {
  id: string;
  label: string;
  shortLabel?: string;
  description: string;
  icon: SolarIconName;
  route: string;
  queryParams?: Record<string, string>;
  testId: string;
  exactRoute?: boolean;
  openInNewTab?: boolean;
  sectionId: string;
  sectionCaption: string;
  programCode?: string;
  subTabs: NavChildItem[];
}

export interface AppLauncherSection {
  id: string;
  caption: string;
  items: AppLauncherItem[];
}

export interface AppSearchResult {
  kind: 'app' | 'tab';
  id: string;
  label: string;
  contextLabel: string;
  icon: SolarIconName;
  route: string;
  queryParams?: Record<string, string>;
  openInNewTab?: boolean;
  appId: string;
}

const DEFAULT_PINNED_BY_VERTICAL: Record<string, string[]> = {
  GYM: ['gym-reception', 'gym-kiosk', 'customers', 'pos', 'cash-control', 'gym-plans'],
  RESTAURANT: ['pos', 'cash-control', 'catalog', 'inventory', 'finance', 'company'],
  RETAIL: ['pos', 'cash-control', 'catalog', 'inventory', 'customers', 'finance'],
};

const APP_DESCRIPTIONS_BY_ID: Record<string, string> = {
  pos: 'Cobro ágil de servicios, platos y productos en mostrador.',
  'cash-control': 'Apertura, movimientos de efectivo y arqueo de turno.',
  'gym-reception': 'Registro de asistencias y validación de acceso en vivo.',
  'gym-kiosk': 'Terminal de autogestión QR y CI para la entrada del local.',
  customers: 'Directorio de clientes, membresías activas y estado de cuenta.',
  'gym-plans': 'Modalidades de suscripción, horarios y congelamientos.',
  staff: 'Directorio de colaboradores, coberturas y evaluación de compensaciones.',
  scheduling: 'Calendario semanal y cronológico de turnos, disciplinas y salones.',
  catalog: 'Platos, productos, categorías, combos, complementos y precios.',
  inventory: 'Control de stock, compras por lotes, materias primas y kardex.',
  finance: 'Conciliación de ingresos, egresos y flujo de caja.',
  'reports-center': 'Indicadores de ventas, asistencia y rendimiento operativo.',
  company: 'Empresa, sucursales, usuarios, roles y papelera por pestañas.',
  parameters: 'Reglas globales, moneda, impuestos y modo sin conexión.',
  reporting: 'Diseño de comprobantes, comandas y formatos de impresión.',
  'help-wiki': 'Guías rápidas, atajos de uso y soporte operativo.',
  users: 'Administración de usuarios y cuentas de acceso al sistema.',
  roles: 'Perfiles de acceso y permisos detallados del equipo.',
};

const SUBTAB_KEYWORDS: Record<string, string> = {
  dishes: 'platos productos servicios vendibles carta precios',
  menus: 'menus listas venta diarios vigencia horarios',
  combos: 'combos paquetes agrupados promociones',
  modifiers: 'complementos extras modificadores opciones',
  categories: 'categorias familias clasificacion orden',
  ingredients: 'insumos ingredientes materias primas recetas',
  rules: 'reglas precios tarifas listas descuentos',
  stock: 'stock existencias inventario actual minimo',
  'batch-load': 'cargar compra lotes ingreso mercaderia vencimiento',
  'batch-history': 'bitacora historial lotes compras vencimientos',
  kardex: 'kardex movimientos ajustes entradas salidas auditoria',
  company: 'empresa datos fiscales nit razon social slug enlace',
  branches: 'sucursales locales sedes direccion huso horario',
  users: 'usuarios cuentas acceso sistema claves equipo',
  roles: 'roles privilegios permisos seguridad rbac',
  trash: 'papelera eliminados archivados restaurar borrar',
};

const APP_KEYWORDS_BY_ID: Record<string, string> = {
  staff: 'personal colaboradores coaches instructores recepcion limpieza pagos liquidaciones cortes coberturas',
  scheduling: 'horarios turnos calendario semanal cronologico disciplinas salones suplencias clases',
};

const FALLBACK_ICON_BY_ID: Record<string, SolarIconName> = {
  parameters: 'tune',
  reporting: 'receipt-list',
  users: 'users-group',
  roles: 'shield-user',
  staff: 'users-group',
  scheduling: 'calendar',
  'help-wiki': 'book-open',
  company: 'buildings-2',
};

const LEGACY_ROUTE_ALIAS_MAP: Record<string, { targetAppId?: string; targetRoute: string }> = {
  '/users': { targetAppId: 'company', targetRoute: '/company' },
  '/users/roles': { targetAppId: 'company', targetRoute: '/company' },
  '/settings/roles': { targetAppId: 'company', targetRoute: '/company' },
  '/roles': { targetAppId: 'company', targetRoute: '/company' },
  '/gym/members': { targetRoute: '/customers' },
  '/gym/plans': { targetRoute: '/subscriptions/plans' },
  '/gym/reception': { targetRoute: '/subscriptions/reception' },
  '/gym/kiosk': { targetRoute: '/subscriptions/kiosk' },
  '/coaches': { targetAppId: 'staff', targetRoute: '/staff' },
  '/catalog/menus': { targetRoute: '/catalog' },
};

export interface NavChildItem {
  id: string;
  label: string;
  route: string;
  queryParams?: Record<string, string>;
  testId: string;
  exactRoute?: boolean;
  openInNewTab?: boolean;
  requiredCapability?: keyof VerticalCapabilitiesDto;
  programCode?: string;
  permissions?: string[];
  anyPermissions?: string[];
  roles?: string[];
}

export interface NavItem {
  id: string;
  label: string;
  shortLabel?: string;
  icon: SolarIconName;
  route?: string;
  queryParams?: Record<string, string>;
  testId: string;
  exactRoute?: boolean;
  openInNewTab?: boolean;
  defaultExpanded?: boolean;
  children?: NavChildItem[];
  requiredCapability?: keyof VerticalCapabilitiesDto;
  programCode?: string;
  permissions?: string[];
  anyPermissions?: string[];
  roles?: string[];
}

export interface ModuleTabItem {
  tabKey: string;
  label: string;
  testId: string;
  programCode?: string;
}

export interface NavSection {
  id: string;
  caption: string;
  items: NavItem[];
}

@Injectable({
  providedIn: 'root',
})
export class NavigationRegistryService {
  private readonly authService = inject(AuthService);
  private readonly verticalProfileService = inject(VerticalProfileService);
  private readonly platformId = inject(PLATFORM_ID);
  private readonly pinStorageVersion = signal<number>(0);

  readonly sections = computed<NavSection[]>(() => {
    const profile = this.verticalProfileService.profile();
    const caps = profile.capabilities;
    const effectivePrograms = profile.effectiveProgramCodes;
    const labels = profile.labels || {};

    const rawSections: NavSection[] =
      profile.menuSections && profile.menuSections.length > 0
        ? this.mapDynamicSections(profile.menuSections)
        : this.buildFallbackSections(labels);

    return rawSections
      .map((section) => ({
        ...section,
        items: section.items
          .filter((item) => this.isEntryAllowed(item, caps, effectivePrograms))
          .map((item) => {
            if (!item.children || item.children.length === 0) {
              return { ...item, children: undefined };
            }
            const visibleChildren = item.children.filter((child) =>
              this.isEntryAllowed(child, caps, effectivePrograms)
            );
            return {
              ...item,
              children: visibleChildren,
            };
          })
          .filter((item) => !item.children || item.children.length > 0 || !!item.route),
      }))
      .filter((section) => section.items.length > 0);
  });

  /**
   * Extrae las pestañas dinámicas (hijos Nivel 2 o ítems Nivel 1 promovidos) asociadas
   * a una ruta base como `/catalog` o `/inventory` manteniendo orden y títulos configurados.
   */
  getModuleTabs(baseRoute: string): ModuleTabItem[] {
    const seen = new Set<string>();
    const tabs: ModuleTabItem[] = [];
    for (const section of this.sections()) {
      for (const item of section.items) {
        if (item.route === baseRoute && item.queryParams?.['tab']) {
          const tabKey = item.queryParams['tab'];
          if (!seen.has(tabKey)) {
            seen.add(tabKey);
            tabs.push({
              tabKey,
              label: item.label,
              testId: item.testId,
              programCode: item.programCode,
            });
          }
        }
        for (const child of item.children ?? []) {
          if (child.route === baseRoute && child.queryParams?.['tab']) {
            const tabKey = child.queryParams['tab'];
            if (!seen.has(tabKey)) {
              seen.add(tabKey);
              tabs.push({
                tabKey,
                label: child.label,
                testId: child.testId,
                programCode: child.programCode,
              });
            }
          }
        }
      }
    }
    return tabs;
  }

  readonly appSections = computed<AppLauncherSection[]>(() => {
    const sections = this.sections();
    const mappedSections: AppLauncherSection[] = [];

    for (const section of sections) {
      const items: AppLauncherItem[] = [];
      const seenIds = new Set<string>();

      for (const item of section.items) {
        if (item.route) {
          if (seenIds.has(item.id)) {
            continue;
          }
          seenIds.add(item.id);
          items.push({
            id: item.id,
            label: item.label,
            shortLabel: item.shortLabel,
            description: APP_DESCRIPTIONS_BY_ID[item.id] || `Acceder a ${item.label}.`,
            icon: item.icon,
            route: item.route,
            queryParams: item.queryParams,
            testId: item.testId,
            exactRoute: item.exactRoute,
            openInNewTab: item.openInNewTab,
            sectionId: section.id,
            sectionCaption: section.caption,
            programCode: item.programCode,
            subTabs: item.children ?? [],
          });
        } else if (item.children && item.children.length > 0) {
          for (const child of item.children) {
            if (!child.route || seenIds.has(child.id)) {
              continue;
            }
            seenIds.add(child.id);
            items.push({
              id: child.id,
              label: child.label,
              description: APP_DESCRIPTIONS_BY_ID[child.id] || `${item.label} · ${child.label}.`,
              icon: FALLBACK_ICON_BY_ID[child.id] || item.icon,
              route: child.route,
              queryParams: child.queryParams,
              testId: child.testId,
              exactRoute: child.exactRoute,
              openInNewTab: child.openInNewTab,
              sectionId: section.id,
              sectionCaption: section.caption,
              programCode: child.programCode,
              subTabs: [],
            });
          }
        }
      }

      if (items.length > 0) {
        mappedSections.push({
          id: section.id,
          caption: section.caption,
          items,
        });
      }
    }

    return mappedSections;
  });

  readonly allApps = computed<AppLauncherItem[]>(() =>
    this.appSections().flatMap((section) => section.items)
  );

  readonly hasCustomPins = computed<boolean>(() => {
    this.pinStorageVersion();
    return this.readStoredPinIds(this.buildPinStorageKey()) !== null;
  });

  readonly pinnedApps = computed<AppLauncherItem[]>(() => {
    this.pinStorageVersion();
    const apps = this.allApps();
    if (apps.length === 0) {
      return [];
    }

    const appsById = new Map(apps.map((app) => [app.id, app]));
    const storedIds = this.readStoredPinIds(this.buildPinStorageKey());

    if (storedIds !== null) {
      return storedIds
        .map((id) => appsById.get(id))
        .filter((app): app is AppLauncherItem => !!app);
    }

    const profile = this.verticalProfileService.profile();
    const verticalCode = this.verticalProfileService.verticalCode() || 'RESTAURANT';
    const configuredDefaults = profile.defaultPinnedApps;
    if (Array.isArray(configuredDefaults) && configuredDefaults.length === 0) {
      return [];
    }
    const defaultIds =
      Array.isArray(configuredDefaults) && configuredDefaults.length > 0
        ? configuredDefaults
        : DEFAULT_PINNED_BY_VERTICAL[verticalCode] ?? DEFAULT_PINNED_BY_VERTICAL['RESTAURANT'];
    const matchedDefaults = defaultIds
      .map((id) => appsById.get(id))
      .filter((app): app is AppLauncherItem => !!app);

    if (matchedDefaults.length > 0) {
      return matchedDefaults;
    }

    return apps.slice(0, 6);
  });

  readonly pinnedAppIds = computed<string[]>(() => this.pinnedApps().map((app) => app.id));

  isPinned(appId: string): boolean {
    return this.pinnedAppIds().includes(appId);
  }

  togglePin(appId: string): void {
    if (!this.isBrowser()) {
      return;
    }
    const currentIds = this.pinnedApps().map((app) => app.id);
    const nextIds = currentIds.includes(appId)
      ? currentIds.filter((id) => id !== appId)
      : [...currentIds, appId];

    localStorage.setItem(this.buildPinStorageKey(), JSON.stringify(nextIds));
    this.pinStorageVersion.update((v) => v + 1);
  }

  resetPinsToDefault(): void {
    if (!this.isBrowser()) {
      return;
    }
    localStorage.removeItem(this.buildPinStorageKey());
    this.pinStorageVersion.update((v) => v + 1);
  }

  searchAppsAndTabs(query: string): AppSearchResult[] {
    const normalizedQuery = this.normalizeSearchText(query);
    if (!normalizedQuery) {
      return [];
    }

    const tokens = normalizedQuery.split(/\s+/).filter(Boolean);
    const results: AppSearchResult[] = [];
    const seen = new Set<string>();

    for (const app of this.allApps()) {
      const extraAppKeywords = APP_KEYWORDS_BY_ID[app.id] || '';
      const appHaystack = this.normalizeSearchText(
        `${app.label} ${app.shortLabel || ''} ${app.description} ${app.sectionCaption} ${extraAppKeywords}`
      );
      if (tokens.every((t) => appHaystack.includes(t))) {
        const key = `app:${app.id}`;
        if (!seen.has(key)) {
          seen.add(key);
          results.push({
            kind: 'app',
            id: app.id,
            label: app.label,
            contextLabel: app.sectionCaption,
            icon: app.icon,
            route: app.route,
            queryParams: app.queryParams,
            openInNewTab: app.openInNewTab,
            appId: app.id,
          });
        }
      }

      for (const tab of app.subTabs) {
        const tabKey = tab.queryParams?.['tab'] || tab.id;
        const extraKeywords = SUBTAB_KEYWORDS[tabKey] || '';
        const tabHaystack = this.normalizeSearchText(`${tab.label} ${app.label} ${extraKeywords}`);
        if (tokens.every((t) => tabHaystack.includes(t))) {
          const uniqueKey = `tab:${app.id}:${tabKey}`;
          if (!seen.has(uniqueKey)) {
            seen.add(uniqueKey);
            results.push({
              kind: 'tab',
              id: tab.id,
              label: tab.label,
              contextLabel: `${app.label} → Pestaña`,
              icon: app.icon,
              route: tab.route,
              queryParams: tab.queryParams,
              openInNewTab: tab.openInNewTab,
              appId: app.id,
            });
          }
        }
      }
    }

    return results;
  }

  resolveActiveAppForUrl(url: string): AppLauncherItem | null {
    const cleanPath = (url || '').split('?')[0].split('#')[0].trim() || '/';
    if (
      cleanPath === '/' ||
      cleanPath === '/apps' ||
      cleanPath.startsWith('/apps/') ||
      cleanPath === '/profile' ||
      cleanPath.startsWith('/profile/') ||
      cleanPath === '/auth' ||
      cleanPath.startsWith('/auth/') ||
      cleanPath === '/login' ||
      cleanPath === '/onboarding' ||
      cleanPath.startsWith('/t/')
    ) {
      return null;
    }

    const apps = this.allApps();
    const alias = LEGACY_ROUTE_ALIAS_MAP[cleanPath];
    if (alias) {
      const aliased = apps.find(
        (app) =>
          (alias.targetAppId && app.id === alias.targetAppId) || app.route === alias.targetRoute
      );
      if (aliased) {
        return aliased;
      }
    }

    const candidates = apps
      .filter((app) => cleanPath === app.route || cleanPath.startsWith(`${app.route}/`))
      .sort((a, b) => b.route.length - a.route.length);

    return candidates[0] ?? null;
  }

  resolvePostLoginRoute(): string {
    const operationalApps = this.allApps().filter((app) => app.id !== 'help-wiki');
    if (operationalApps.length === 1) {
      return operationalApps[0].route;
    }
    return '/apps';
  }

  private buildPinStorageKey(): string {
    const user = this.authService.currentUser();
    const tenantId = user?.tenantId || 'anon';
    const userId = user?.id || user?.username || 'anon';
    const verticalCode = this.verticalProfileService.verticalCode() || 'RESTAURANT';
    return `${PINNED_NAV_STORAGE_PREFIX}:${tenantId}:${userId}:${verticalCode}`;
  }

  private readStoredPinIds(key: string): string[] | null {
    if (!this.isBrowser()) {
      return null;
    }
    const raw = localStorage.getItem(key);
    if (raw === null) {
      return null;
    }
    try {
      const parsed: unknown = JSON.parse(raw);
      if (Array.isArray(parsed) && parsed.every((item) => typeof item === 'string')) {
        return parsed;
      }
    } catch {
      localStorage.removeItem(key);
    }
    return null;
  }

  private normalizeSearchText(value: string): string {
    return (value || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .trim();
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId);
  }

  private mapDynamicSections(dynamicSections: VerticalMenuSectionDto[]): NavSection[] {
    return dynamicSections
      .filter((section) => section.visible !== false)
      .map((section) => ({
        id: section.id,
        caption: section.caption,
        items: (section.items || [])
          .filter((item) => item.visible !== false)
          .map((item) => this.mapDynamicItem(item)),
      }));
  }

  private mapDynamicItem(item: VerticalMenuItemDto): NavItem {
    const queryParams =
      item.queryParams && Object.keys(item.queryParams).length > 0 ? item.queryParams : undefined;
    const visibleChildren = (item.children || [])
      .filter((child) => child.visible !== false)
      .map((child) => this.mapDynamicChild(child));

    return {
      id: item.id,
      label: item.label,
      shortLabel: item.shortLabel || undefined,
      icon: this.resolveSafeIcon(item.icon),
      route: item.route || undefined,
      queryParams,
      testId: item.testId || `nav-${item.id}`,
      exactRoute: !!item.exactRoute,
      openInNewTab: this.isKioskEntry(item.programCode, item.route),
      defaultExpanded: !!item.defaultExpanded,
      requiredCapability: this.toCapabilityKey(item.requiredCapability),
      programCode: item.programCode || undefined,
      permissions: item.permissions && item.permissions.length > 0 ? item.permissions : undefined,
      anyPermissions:
        item.anyPermissions && item.anyPermissions.length > 0 ? item.anyPermissions : undefined,
      roles: item.roles && item.roles.length > 0 ? item.roles : undefined,
      children: visibleChildren.length > 0 ? visibleChildren : undefined,
    };
  }

  private mapDynamicChild(child: VerticalMenuChildDto): NavChildItem {
    const queryParams =
      child.queryParams && Object.keys(child.queryParams).length > 0 ? child.queryParams : undefined;
    return {
      id: child.id,
      label: child.label,
      route: child.route,
      queryParams,
      testId: child.testId || `nav-${child.id}`,
      exactRoute: !!child.exactRoute,
      openInNewTab: this.isKioskEntry(child.programCode, child.route),
      requiredCapability: this.toCapabilityKey(child.requiredCapability),
      programCode: child.programCode || undefined,
      permissions: child.permissions && child.permissions.length > 0 ? child.permissions : undefined,
      anyPermissions:
        child.anyPermissions && child.anyPermissions.length > 0 ? child.anyPermissions : undefined,
      roles: child.roles && child.roles.length > 0 ? child.roles : undefined,
    };
  }

  private isKioskEntry(programCode?: string | null, route?: string | null): boolean {
    return (
      programCode === 'ACCESS_KIOSK' ||
      route === '/subscriptions/kiosk' ||
      route === '/gym/kiosk'
    );
  }

  private resolveSafeIcon(icon?: string | null): SolarIconName {
    if (icon && icon in SOLAR_ICON_REGISTRY) {
      return icon as SolarIconName;
    }
    return 'list';
  }

  private toCapabilityKey(cap?: string | null): keyof VerticalCapabilitiesDto | undefined {
    if (!cap || cap.trim().length === 0) {
      return undefined;
    }
    return cap.trim() as keyof VerticalCapabilitiesDto;
  }

  private buildFallbackSections(labels: Record<string, string>): NavSection[] {
    const sellablePlural = labels['sellablePlural'] || 'Platos';
    const menuPlural = labels['menuPlural'] || 'Menús del Día';
    const ingredientPlural = labels['ingredientPlural'] || 'Insumos';

    return [
      {
        id: 'daily-ops',
        caption: 'Operaciones Diarias',
        items: [
          {
            id: 'pos',
            label: 'Punto de Venta (POS)',
            shortLabel: 'POS',
            icon: 'pos-terminal',
            route: '/pos',
            testId: 'nav-pos',
            programCode: 'POS_TERMINAL',
            permissions: ['pos:access'],
          },
          {
            id: 'cash-control',
            label: 'Control de Caja',
            shortLabel: 'Caja',
            icon: 'wallet-money',
            route: '/cash-control',
            testId: 'nav-cash-control',
            programCode: 'CASH_CONTROL',
            permissions: ['finance:shifts'],
          },
          {
            id: 'customers',
            label: 'Clientes',
            shortLabel: 'Clientes',
            icon: 'id-card',
            route: '/customers',
            testId: 'nav-customers',
            requiredCapability: 'hasCustomers',
            programCode: 'CRM_CUSTOMERS',
            permissions: ['customers:read'],
          },
          {
            id: 'gym-reception',
            label: 'Recepción y Vigencias',
            shortLabel: 'Recepción',
            icon: 'how-to-reg',
            route: '/subscriptions/reception',
            testId: 'nav-gym-reception',
            requiredCapability: 'hasSubscriptions',
            programCode: 'ACCESS_RECEPTION',
            anyPermissions: ['subscriptions:read', 'access:checkin'],
          },
          {
            id: 'gym-plans',
            label: 'Planes y Triggers',
            shortLabel: 'Planes',
            icon: 'fitness',
            route: '/subscriptions/plans',
            testId: 'nav-gym-plans',
            requiredCapability: 'hasSubscriptions',
            programCode: 'SUBSCRIPTIONS_PLANS',
            permissions: ['subscription_plans:read'],
          },
          {
            id: 'gym-kiosk',
            label: 'Kiosco de Acceso',
            shortLabel: 'Kiosco',
            icon: 'qr-code',
            route: '/subscriptions/kiosk',
            testId: 'nav-gym-kiosk',
            openInNewTab: true,
            requiredCapability: 'hasAccessControl',
            programCode: 'ACCESS_KIOSK',
            permissions: ['access:checkin_kiosk'],
          },
        ],
      },
      {
        id: 'branch-mgmt',
        caption: labels['branchManagementSection'] || 'Gestión del Restaurante',
        items: [
          {
            id: 'catalog',
            label: 'Catálogo',
            shortLabel: 'Catálogo',
            icon: 'chef-hat',
            route: '/catalog',
            testId: 'nav-catalog',
            defaultExpanded: false,
            programCode: 'CATALOG_ITEMS',
            anyPermissions: ['catalog:read', 'catalog:write', 'inventory:read'],
            roles: ['ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN'],
            children: [
              {
                id: 'catalog-dishes',
                label: sellablePlural,
                route: '/catalog',
                queryParams: { tab: 'dishes' },
                testId: 'nav-catalog-dishes',
                programCode: 'CATALOG_ITEMS',
              },
              {
                id: 'catalog-menus',
                label: menuPlural,
                route: '/catalog',
                queryParams: { tab: 'menus' },
                testId: 'nav-catalog-menus',
                requiredCapability: 'hasDailyMenus',
                programCode: 'CATALOG_MENUS',
              },
              {
                id: 'catalog-combos',
                label: 'Combos',
                route: '/catalog',
                queryParams: { tab: 'combos' },
                testId: 'nav-catalog-combos',
                programCode: 'CATALOG_COMBOS',
              },
              {
                id: 'catalog-modifiers',
                label: 'Complementos',
                route: '/catalog',
                queryParams: { tab: 'modifiers' },
                testId: 'nav-catalog-modifiers',
                requiredCapability: 'hasModifiers',
                programCode: 'CATALOG_MODIFIERS',
              },
              {
                id: 'catalog-categories',
                label: 'Categorías',
                route: '/catalog',
                queryParams: { tab: 'categories' },
                testId: 'nav-catalog-categories',
                programCode: 'CATALOG_CATEGORIES',
              },
              {
                id: 'catalog-ingredients',
                label: ingredientPlural,
                route: '/catalog',
                queryParams: { tab: 'ingredients' },
                testId: 'nav-catalog-ingredients',
                requiredCapability: 'hasRecipes',
                programCode: 'CATALOG_RECIPES',
              },
              {
                id: 'catalog-rules',
                label: 'Reglas de Precios',
                route: '/catalog',
                queryParams: { tab: 'rules' },
                testId: 'nav-catalog-rules',
                programCode: 'CATALOG_RULES',
              },
            ],
          },
          {
            id: 'inventory',
            label: 'Inventario y Kardex',
            shortLabel: 'Inventario',
            icon: 'box-minimalistic',
            route: '/inventory',
            testId: 'nav-inventory',
            defaultExpanded: false,
            programCode: 'INVENTORY_STOCK',
            permissions: ['inventory:read'],
            children: [
              {
                id: 'inventory-stock',
                label: 'Stock Actual',
                route: '/inventory',
                queryParams: { tab: 'stock' },
                testId: 'nav-inventory-stock',
                programCode: 'INVENTORY_STOCK',
              },
              {
                id: 'inventory-batch-load',
                label: 'Cargar Compra / Lotes',
                route: '/inventory',
                queryParams: { tab: 'batch-load' },
                testId: 'nav-inventory-batch-load',
                programCode: 'INVENTORY_BATCH_LOAD',
              },
              {
                id: 'inventory-batch-history',
                label: 'Bitácora de Lotes',
                route: '/inventory',
                queryParams: { tab: 'batch-history' },
                testId: 'nav-inventory-batch-history',
                programCode: 'INVENTORY_BATCH_HISTORY',
              },
              {
                id: 'inventory-kardex',
                label: 'Movimientos y Kardex',
                route: '/inventory',
                queryParams: { tab: 'kardex' },
                testId: 'nav-inventory-kardex',
                programCode: 'INVENTORY_KARDEX',
              },
            ],
          },
          {
            id: 'finance',
            label: 'Finanzas y Arqueos',
            shortLabel: 'Finanzas',
            icon: 'chart-square',
            route: '/finance',
            testId: 'nav-finance',
            anyPermissions: [
              'finance:reports',
              'finance:shifts_supervisor',
              'finance:expenses_approve',
              'reports:view',
            ],
          },
          {
            id: 'reports-center',
            label: 'Centro de Reportes',
            shortLabel: 'Reportes',
            icon: 'pie-chart',
            route: '/reports',
            testId: 'nav-reports',
            programCode: 'REPORTS_CENTER',
            anyPermissions: ['reports:view', 'access:logs_read', 'compensation:read', 'inventory:read'],
          },
        ],
      },
      {
        id: 'team-scheduling',
        caption: 'Equipo y Horarios',
        items: [
          {
            id: 'staff',
            label: 'Personal',
            shortLabel: 'Personal',
            icon: 'users-group',
            route: '/staff',
            testId: 'nav-staff',
            programCode: 'STAFF_MANAGEMENT',
            anyPermissions: ['staff:read', 'staff:write', 'compensation:read'],
          },
          {
            id: 'scheduling',
            label: 'Horarios y Turnos',
            shortLabel: 'Horarios',
            icon: 'calendar',
            route: '/scheduling',
            testId: 'nav-scheduling',
            programCode: 'SCHEDULING_CALENDAR',
            anyPermissions: ['scheduling:read', 'scheduling:write'],
          },
        ],
      },
      {
        id: 'admin',
        caption: 'Administración',
        items: [
          {
            id: 'company',
            label: 'Empresa y Sucursales',
            shortLabel: 'Empresa',
            icon: 'buildings-2',
            route: '/company',
            testId: 'nav-company',
            anyPermissions: ['company:read', 'users:read', 'roles:manage', 'company:recycle_bin'],
            roles: ['ADMIN_TENANT', 'SUPERADMIN'],
            children: [
              {
                id: 'company-profile',
                label: 'Empresa',
                route: '/company',
                queryParams: { tab: 'company' },
                testId: 'nav-company-profile',
                permissions: ['company:read'],
              },
              {
                id: 'branches',
                label: 'Sucursales',
                route: '/company',
                queryParams: { tab: 'branches' },
                testId: 'nav-branches',
                permissions: ['company:read'],
              },
              {
                id: 'users',
                label: 'Usuarios',
                route: '/company',
                queryParams: { tab: 'users' },
                testId: 'nav-users',
                permissions: ['users:read'],
              },
              {
                id: 'roles',
                label: 'Roles y Privilegios',
                route: '/company',
                queryParams: { tab: 'roles' },
                testId: 'nav-roles',
                anyPermissions: ['users:read', 'roles:manage'],
                roles: ['ADMIN_TENANT', 'SUPERADMIN'],
              },
              {
                id: 'company-recycle-bin',
                label: 'Papelera',
                route: '/company',
                queryParams: { tab: 'trash' },
                testId: 'nav-company-trash',
                programCode: 'COMPANY_RECYCLE_BIN',
                permissions: ['company:recycle_bin'],
                roles: ['ADMIN_TENANT', 'SUPERADMIN'],
              },
            ],
          },
          {
            id: 'parameters',
            label: 'Parámetros del Sistema',
            shortLabel: 'Parámetros',
            icon: 'tune',
            route: '/settings/parameters',
            testId: 'nav-parameters',
            permissions: ['settings:read'],
            roles: ['ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN'],
          },
          {
            id: 'reporting',
            label: 'Plantillas y Tickets',
            shortLabel: 'Plantillas',
            icon: 'receipt-list',
            route: '/settings/reporting',
            testId: 'nav-reporting',
            permissions: ['settings:read'],
            roles: ['ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN'],
          },
          {
            id: 'help-wiki',
            label: 'Centro de Ayuda / Wiki',
            shortLabel: 'Wiki',
            icon: 'book-open',
            route: '/help/wiki',
            testId: 'nav-help-wiki',
          },
        ],
      },
    ];
  }

  private isEntryAllowed(
    entry: {
      requiredCapability?: keyof VerticalCapabilitiesDto;
      programCode?: string;
      permissions?: string[];
      anyPermissions?: string[];
      roles?: string[];
    },
    caps: VerticalCapabilitiesDto,
    effectivePrograms?: string[]
  ): boolean {
    if (effectivePrograms && effectivePrograms.length > 0) {
      if (entry.programCode && !effectivePrograms.includes(entry.programCode)) {
        return false;
      }
    } else if (entry.requiredCapability && !caps?.[entry.requiredCapability]) {
      return false;
    }

    const hasPerms = entry.permissions && entry.permissions.length > 0;
    const hasAnyPerms = entry.anyPermissions && entry.anyPermissions.length > 0;
    const hasRoles = entry.roles && entry.roles.length > 0;

    if (!hasPerms && !hasAnyPerms && !hasRoles) {
      return true;
    }

    const permFn =
      typeof this.authService.hasPermission === 'function'
        ? (p: string) => this.authService.hasPermission(p)
        : () => false;
    const privFn =
      typeof this.authService.hasPrivilege === 'function'
        ? (p: string[]) => this.authService.hasPrivilege(p)
        : () => false;
    const roleFn =
      typeof this.authService.hasRole === 'function'
        ? (r: string) => this.authService.hasRole(r)
        : () => false;

    const permMatch = hasPerms ? entry.permissions!.every(permFn) : false;
    const anyPermMatch = hasAnyPerms ? privFn(entry.anyPermissions!) : false;
    const roleMatch = hasRoles ? entry.roles!.some(roleFn) : false;

    if (hasPerms && !hasAnyPerms && !hasRoles) {
      return permMatch;
    }

    return permMatch || anyPermMatch || roleMatch;
  }
}
