import { Injectable, computed, inject } from '@angular/core';
import { AuthService } from './auth.service';
import { VerticalProfileService } from './vertical-profile.service';
import { VerticalCapabilitiesDto } from '../models/company.models';
import { SolarIconName } from '../../shared/components/ui';

export interface NavChildItem {
  id: string;
  label: string;
  route: string;
  queryParams?: Record<string, string>;
  testId: string;
  exactRoute?: boolean;
  requiredCapability?: keyof VerticalCapabilitiesDto;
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
  defaultExpanded?: boolean;
  children?: NavChildItem[];
  requiredCapability?: keyof VerticalCapabilitiesDto;
  permissions?: string[];
  anyPermissions?: string[];
  roles?: string[];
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
    const labels = profile.labels || {};

    const sellablePlural = labels['sellablePlural'] || 'Platos';
    const menuPlural = labels['menuPlural'] || 'Menús del Día';
    const ingredientPlural = labels['ingredientPlural'] || 'Insumos';

    const rawSections: NavSection[] = [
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
            permissions: ['pos:access'],
          },
          {
            id: 'cash-control',
            label: 'Control de Caja',
            shortLabel: 'Caja',
            icon: 'wallet-money',
            route: '/cash-control',
            testId: 'nav-cash-control',
            permissions: ['finance:shifts'],
          },
          {
            id: 'gym-reception',
            label: 'Recepción y Vigencias',
            shortLabel: 'Recepción',
            icon: 'how-to-reg',
            route: '/gym/reception',
            testId: 'nav-gym-reception',
            requiredCapability: 'hasSubscriptions',
            anyPermissions: ['subscriptions:read', 'access:checkin'],
          },
          {
            id: 'gym-members',
            label: 'Socios y QR',
            shortLabel: 'Socios',
            icon: 'id-card',
            route: '/gym/members',
            testId: 'nav-gym-members',
            requiredCapability: 'hasSubscriptions',
            permissions: ['customers:read'],
          },
          {
            id: 'gym-plans',
            label: 'Planes y Triggers',
            shortLabel: 'Planes',
            icon: 'fitness',
            route: '/gym/plans',
            testId: 'nav-gym-plans',
            requiredCapability: 'hasSubscriptions',
            permissions: ['subscription_plans:read'],
          },
          {
            id: 'gym-kiosk',
            label: 'Kiosco de Acceso',
            shortLabel: 'Kiosco',
            icon: 'qr-code',
            route: '/gym/kiosk',
            testId: 'nav-gym-kiosk',
            requiredCapability: 'hasAccessControl',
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
            anyPermissions: ['catalog:write', 'inventory:read'],
            roles: ['ADMIN_TENANT', 'BRANCH_MANAGER', 'SUPERADMIN'],
            children: [
              {
                id: 'catalog-dishes',
                label: sellablePlural,
                route: '/catalog',
                queryParams: { tab: 'dishes' },
                testId: 'nav-catalog-dishes',
              },
              {
                id: 'catalog-menus',
                label: menuPlural,
                route: '/catalog',
                queryParams: { tab: 'menus' },
                testId: 'nav-catalog-menus',
                requiredCapability: 'hasDailyMenus',
              },
              {
                id: 'catalog-combos',
                label: 'Combos',
                route: '/catalog',
                queryParams: { tab: 'combos' },
                testId: 'nav-catalog-combos',
              },
              {
                id: 'catalog-modifiers',
                label: 'Complementos',
                route: '/catalog',
                queryParams: { tab: 'modifiers' },
                testId: 'nav-catalog-modifiers',
                requiredCapability: 'hasModifiers',
              },
              {
                id: 'catalog-categories',
                label: 'Categorías',
                route: '/catalog',
                queryParams: { tab: 'categories' },
                testId: 'nav-catalog-categories',
              },
              {
                id: 'catalog-ingredients',
                label: ingredientPlural,
                route: '/catalog',
                queryParams: { tab: 'ingredients' },
                testId: 'nav-catalog-ingredients',
                requiredCapability: 'hasRecipes',
              },
              {
                id: 'catalog-rules',
                label: 'Reglas de Precios',
                route: '/catalog',
                queryParams: { tab: 'rules' },
                testId: 'nav-catalog-rules',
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
            permissions: ['inventory:read'],
            children: [
              {
                id: 'inventory-stock',
                label: 'Stock Actual',
                route: '/inventory',
                queryParams: { tab: 'stock' },
                testId: 'nav-inventory-stock',
              },
              {
                id: 'inventory-batch-load',
                label: 'Cargar Compra / Lotes',
                route: '/inventory',
                queryParams: { tab: 'batch-load' },
                testId: 'nav-inventory-batch-load',
              },
              {
                id: 'inventory-batch-history',
                label: 'Bitácora de Lotes',
                route: '/inventory',
                queryParams: { tab: 'batch-history' },
                testId: 'nav-inventory-batch-history',
              },
              {
                id: 'inventory-kardex',
                label: 'Movimientos y Kardex',
                route: '/inventory',
                queryParams: { tab: 'kardex' },
                testId: 'nav-inventory-kardex',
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

    return rawSections
      .map((section) => ({
        ...section,
        items: section.items
          .filter((item) => this.isEntryAllowed(item, caps))
          .map((item) => {
            if (!item.children) {
              return item;
            }
            const visibleChildren = item.children.filter((child) =>
              this.isEntryAllowed(child, caps)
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

  private isEntryAllowed(
    entry: {
      requiredCapability?: keyof VerticalCapabilitiesDto;
      permissions?: string[];
      anyPermissions?: string[];
      roles?: string[];
    },
    caps: VerticalCapabilitiesDto
  ): boolean {
    if (entry.requiredCapability && !caps[entry.requiredCapability]) {
      return false;
    }

    const hasPerms = entry.permissions && entry.permissions.length > 0;
    const hasAnyPerms = entry.anyPermissions && entry.anyPermissions.length > 0;
    const hasRoles = entry.roles && entry.roles.length > 0;

    if (!hasPerms && !hasAnyPerms && !hasRoles) {
      return true;
    }

    const permMatch = hasPerms
      ? entry.permissions!.every((p) => this.authService.hasPermission(p))
      : false;
    const anyPermMatch = hasAnyPerms
      ? this.authService.hasPrivilege(entry.anyPermissions!)
      : false;
    const roleMatch = hasRoles
      ? entry.roles!.some((r) => this.authService.hasRole(r))
      : false;

    if (hasPerms && !hasAnyPerms && !hasRoles) {
      return permMatch;
    }

    return permMatch || anyPermMatch || roleMatch;
  }
}
