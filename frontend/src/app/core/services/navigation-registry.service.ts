import { Injectable, computed, inject } from '@angular/core';
import { AuthService } from './auth.service';
import { VerticalProfileService } from './vertical-profile.service';
import {
  VerticalCapabilitiesDto,
  VerticalMenuChildDto,
  VerticalMenuItemDto,
  VerticalMenuSectionDto,
} from '../models/company.models';
import { SOLAR_ICON_REGISTRY, SolarIconName } from '../../shared/components/ui';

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
            id: 'gym-coaches',
            label: 'Coaches y Comisiones',
            shortLabel: 'Coaches',
            icon: 'users-group',
            route: '/coaches',
            testId: 'nav-gym-coaches',
            requiredCapability: 'hasSubscriptions',
            programCode: 'COACHES_MANAGEMENT',
            anyPermissions: ['coaches:read', 'coaches:write'],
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
            anyPermissions: ['reports:view', 'access:logs_read', 'coaches:read', 'inventory:read'],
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
            permissions: ['company:read'],
          },
          {
            id: 'team-security',
            label: 'Equipo y Seguridad',
            shortLabel: 'Equipo',
            icon: 'users-group',
            testId: 'nav-team-group',
            defaultExpanded: true,
            anyPermissions: ['users:read', 'roles:manage'],
            roles: ['ADMIN_TENANT', 'SUPERADMIN'],
            children: [
              {
                id: 'users',
                label: 'Gestión de Personal',
                route: '/users',
                exactRoute: true,
                testId: 'nav-users',
                permissions: ['users:read'],
              },
              {
                id: 'roles',
                label: 'Roles y Privilegios',
                route: '/users/roles',
                testId: 'nav-roles',
                anyPermissions: ['users:read', 'roles:manage'],
                roles: ['ADMIN_TENANT', 'SUPERADMIN'],
              },
            ],
          },
          {
            id: 'system-config',
            label: 'Configuración',
            shortLabel: 'Config.',
            icon: 'settings',
            testId: 'nav-config-group',
            defaultExpanded: true,
            permissions: ['settings:read'],
            roles: ['ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN'],
            children: [
              {
                id: 'parameters',
                label: 'Parámetros del Sistema',
                route: '/settings/parameters',
                testId: 'nav-parameters',
              },
              {
                id: 'reporting',
                label: 'Reportería y Comprobantes',
                route: '/settings/reporting',
                testId: 'nav-reporting',
              },
            ],
          },
        ],
      },
      {
        id: 'help-support',
        caption: 'Ayuda y Documentación',
        items: [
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
