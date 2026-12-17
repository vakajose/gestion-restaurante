import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { NavigationRegistryService } from './navigation-registry.service';
import { VerticalProfileService } from './vertical-profile.service';
import { AuthService } from './auth.service';
import { VerticalProfileDto } from '../models/company.models';

describe('NavigationRegistryService (Menú Dinámico por Rubro)', () => {
  let service: NavigationRegistryService;
  let verticalProfileService: VerticalProfileService;
  let authService: AuthService;

  const baseProfile: VerticalProfileDto = {
    code: 'GYM',
    displayName: 'Gimnasio / Fitness',
    description: 'Gym',
    enabled: true,
    comingSoon: false,
    capabilities: {
      hasRecipes: false,
      hasDailyMenus: false,
      hasModifiers: false,
      hasServiceModalities: false,
      hasKitchenComanda: false,
      hasDirectInventory: true,
      hasCustomers: true,
      hasSubscriptions: true,
      hasAccessControl: true,
    },
    labels: {},
    defaultCancellationPolicy: 'NO_PHYSICAL_IMPACT',
    availableTemplates: [],
  };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(NavigationRegistryService);
    verticalProfileService = TestBed.inject(VerticalProfileService);
    authService = TestBed.inject(AuthService);
    authService.currentUser.set({
      id: 'u-1',
      tenantId: 't-1',
      branchId: 'b-1',
      username: 'admin',
      fullName: 'Admin',
      role: 'ADMIN_TENANT',
      permissions: ['pos:access', 'customers:read', 'access:checkin_kiosk'],
    } as never);
  });

  it('debe construir el menú exactamente en el orden, jerarquía de 2 niveles y títulos provistos en menuSections', () => {
    verticalProfileService.profile.set({
      ...baseProfile,
      menuSections: [
        {
          id: 'sec-club',
          caption: 'Operación del Club',
          visible: true,
          items: [
            {
              id: 'grp-members',
              label: 'Membresías y Socios',
              shortLabel: 'Socios',
              icon: 'fitness',
              defaultExpanded: true,
              visible: true,
              requiredCapability: 'hasSubscriptions',
              children: [
                {
                  id: 'gym-kiosk',
                  label: 'Torniquete QR',
                  route: '/gym/kiosk',
                  testId: 'nav-gym-kiosk',
                  visible: true,
                  requiredCapability: 'hasAccessControl',
                  permissions: ['access:checkin_kiosk'],
                },
                {
                  id: 'hidden-child',
                  label: 'Oculto',
                  route: '/gym/plans',
                  visible: false,
                },
              ],
            },
          ],
        },
        {
          id: 'sec-hidden',
          caption: 'Sección Oculta',
          visible: false,
          items: [
            {
              id: 'pos',
              label: 'POS',
              icon: 'pos-terminal',
              route: '/pos',
              visible: true,
            },
          ],
        },
      ],
    });

    const sections = service.sections();
    expect(sections.length).toBe(1);
    expect(sections[0].caption).toBe('Operación del Club');
    expect(sections[0].items.length).toBe(1);
    expect(sections[0].items[0].label).toBe('Membresías y Socios');
    expect(sections[0].items[0].defaultExpanded).toBe(true);
    expect(sections[0].items[0].children?.map((c) => c.label)).toEqual(['Torniquete QR']);
  });

  it('debe resolver icono seguro si el backend envía un nombre de icono desconocido', () => {
    verticalProfileService.profile.set({
      ...baseProfile,
      menuSections: [
        {
          id: 'sec-1',
          caption: 'General',
          items: [
            {
              id: 'custom-link',
              label: 'Inicio',
              icon: 'icono-inexistente',
              route: '/pos',
              visible: true,
            },
          ],
        },
      ],
    });

    const sections = service.sections();
    expect(sections[0].items[0].icon).toBe('list');
  });

  it('filtra entradas por effectiveProgramCodes y deriva getModuleTabs en orden y títulos exactos', () => {
    verticalProfileService.profile.set({
      ...baseProfile,
      effectiveProgramCodes: ['CATALOG_ITEMS', 'CATALOG_CATEGORIES', 'CATALOG_RULES'],
      menuSections: [
        {
          id: 'branch-mgmt',
          caption: 'Gestión',
          items: [
            {
              id: 'catalog',
              label: 'Catálogo',
              icon: 'chef-hat',
              route: '/catalog',
              visible: true,
              programCode: 'CATALOG_ITEMS',
              children: [
                {
                  id: 'catalog-categories',
                  label: 'Familias Top',
                  route: '/catalog',
                  queryParams: { tab: 'categories' },
                  visible: true,
                  programCode: 'CATALOG_CATEGORIES',
                },
                {
                  id: 'catalog-recipes-tab',
                  label: 'Insumos (Revocado)',
                  route: '/catalog',
                  queryParams: { tab: 'ingredients' },
                  visible: true,
                  programCode: 'CATALOG_RECIPES',
                },
                {
                  id: 'catalog-dishes',
                  label: 'Productos / Servicios',
                  route: '/catalog',
                  queryParams: { tab: 'dishes' },
                  visible: true,
                  programCode: 'CATALOG_ITEMS',
                },
              ],
            },
          ],
        },
      ],
    });

    const tabs = service.getModuleTabs('/catalog');
    expect(tabs.map((t) => t.tabKey)).toEqual(['categories', 'dishes']);
    expect(tabs.map((t) => t.label)).toEqual(['Familias Top', 'Productos / Servicios']);
  });

  it('marca el kiosco de accesos con openInNewTab=true tanto en menuSections como en fallback (TASK-918)', () => {
    verticalProfileService.profile.set({
      ...baseProfile,
      menuSections: [
        {
          id: 'sec-access',
          caption: 'Accesos',
          items: [
            {
              id: 'kiosk-entry',
              label: 'Kiosco Check-in QR',
              icon: 'qr-code',
              route: '/subscriptions/kiosk',
              visible: true,
              programCode: 'ACCESS_KIOSK',
              children: [],
            },
          ],
        },
      ],
    });

    const groups = service.sections();
    const kioskItem = groups.flatMap((g) => g.items).find((i) => i.route === '/subscriptions/kiosk');
    expect(kioskItem).toBeTruthy();
    expect(kioskItem?.openInNewTab).toBe(true);
  });

  describe('Hub de Aplicaciones, Anclaje Personalizado y Post-Login Inteligente (TASK-1050 / ADR-0040)', () => {
    afterEach(() => {
      localStorage.clear();
    });

    it('aplana grupos legacy sin route en appSections/allApps y conserva subTabs en apps con route', () => {
      verticalProfileService.profile.set({
        ...baseProfile,
        menuSections: [
          {
            id: 'admin',
            caption: 'Administración',
            items: [
              {
                id: 'company',
                label: 'Empresa y Sucursales',
                icon: 'buildings-2',
                route: '/company',
                visible: true,
                children: [
                  { id: 'company-profile', label: 'Empresa', route: '/company', queryParams: { tab: 'company' }, visible: true },
                  { id: 'roles', label: 'Roles y Privilegios', route: '/company', queryParams: { tab: 'roles' }, visible: true },
                ],
              },
              {
                id: 'system-config',
                label: 'Configuración',
                icon: 'settings',
                visible: true,
                children: [
                  { id: 'parameters', label: 'Parámetros', route: '/settings/parameters', visible: true },
                  { id: 'reporting', label: 'Plantillas', route: '/settings/reporting', visible: true },
                ],
              },
            ],
          },
        ],
      });

      const allApps = service.allApps();
      expect(allApps.map((a) => a.id)).toEqual(['company', 'parameters', 'reporting']);
      const companyApp = allApps.find((a) => a.id === 'company');
      expect(companyApp?.subTabs.map((t) => t.queryParams?.['tab'])).toEqual(['company', 'roles']);
      expect(service.appSections()[0].items.map((a) => a.id)).toEqual(['company', 'parameters', 'reporting']);
    });

    it('selecciona pinnedApps predeterminados por rubro (GYM/RESTAURANT/RETAIL) y hace fallback a 6 si ninguno coincide', () => {
      verticalProfileService.profile.set({
        code: 'GYM',
        displayName: 'Gimnasio',
        description: 'Gym',
        enabled: true,
        comingSoon: false,
        capabilities: {
          hasRecipes: false,
          hasDailyMenus: false,
          hasModifiers: false,
          hasServiceModalities: false,
          hasKitchenComanda: false,
          hasDirectInventory: true,
          hasCustomers: true,
          hasSubscriptions: true,
          hasAccessControl: true,
        },
        labels: {},
        defaultCancellationPolicy: 'NO_PHYSICAL_IMPACT',
        availableTemplates: [],
      });
      authService.currentUser.set({
        id: 'u-1',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'admin',
        role: 'ADMIN_TENANT',
        permissions: ['*'],
      } as never);

      expect(service.pinnedApps().map((a) => a.id)).toEqual([
        'gym-reception',
        'gym-kiosk',
        'customers',
        'pos',
        'cash-control',
        'gym-plans',
      ]);

      verticalProfileService.profile.set({
        ...baseProfile,
        code: 'CUSTOM_VERTICAL' as never,
        menuSections: [
          {
            id: 'custom',
            caption: 'Custom',
            items: Array.from({ length: 8 }, (_, idx) => ({
              id: `custom-${idx + 1}`,
              label: `App ${idx + 1}`,
              icon: 'grid',
              route: `/custom-${idx + 1}`,
              visible: true,
            })),
          },
        ],
      });

      expect(service.pinnedApps().map((a) => a.id)).toEqual([
        'custom-1',
        'custom-2',
        'custom-3',
        'custom-4',
        'custom-5',
        'custom-6',
      ]);
    });

    it('persiste anclajes en localStorage aislados por tenant/usuario/rubro, permite vaciarlos y restaurar predeterminados', () => {
      authService.currentUser.set({
        id: 'u-1',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'admin',
        role: 'ADMIN_TENANT',
        permissions: ['*'],
      } as never);
      verticalProfileService.profile.set({ ...baseProfile, code: 'RESTAURANT', menuSections: undefined });

      expect(service.isPinned('pos')).toBe(true);
      expect(service.hasCustomPins()).toBe(false);

      service.togglePin('pos');
      expect(service.isPinned('pos')).toBe(false);
      expect(service.hasCustomPins()).toBe(true);
      const storageKey = 'tecton_pinned_nav_v1:t-1:u-1:RESTAURANT';
      expect(localStorage.getItem(storageKey)).toBeTruthy();

      for (const app of [...service.pinnedApps()]) {
        service.togglePin(app.id);
      }
      expect(service.pinnedApps()).toEqual([]);

      // Otro usuario/rubro conserva sus predeterminados
      authService.currentUser.set({
        id: 'u-2',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'gerente',
        role: 'ADMIN_TENANT',
        permissions: ['*'],
      } as never);
      expect(service.isPinned('pos')).toBe(true);

      // Volver a u-1 y restaurar barra predeterminada
      authService.currentUser.set({
        id: 'u-1',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'admin',
        role: 'ADMIN_TENANT',
        permissions: ['*'],
      } as never);
      expect(service.pinnedApps()).toEqual([]);
      service.resetPinsToDefault();
      expect(localStorage.getItem(storageKey)).toBeNull();
      expect(service.hasCustomPins()).toBe(false);
      expect(service.isPinned('pos')).toBe(true);
    });

    it('indexa sub-pestañas y palabras clave sin distinguir acentos en searchAppsAndTabs', () => {
      verticalProfileService.profile.set({ ...baseProfile, code: 'RESTAURANT', menuSections: undefined });

      const trashResults = service.searchAppsAndTabs('papelera');
      expect(trashResults.some((r) => r.route === '/company' && r.queryParams?.['tab'] === 'trash')).toBe(true);

      const rolesResults = service.searchAppsAndTabs('Roles');
      expect(rolesResults.some((r) => r.route === '/company' && r.queryParams?.['tab'] === 'roles')).toBe(true);

      const kardexResults = service.searchAppsAndTabs('kardex');
      expect(kardexResults.some((r) => r.route === '/inventory' && r.queryParams?.['tab'] === 'kardex')).toBe(true);
    });

    it('resuelve la app activa correcta en resolveActiveAppForUrl y excluye /apps, /profile y /auth/login', () => {
      verticalProfileService.profile.set({ ...baseProfile, code: 'RESTAURANT', menuSections: undefined });

      expect(service.resolveActiveAppForUrl('/apps')).toBeNull();
      expect(service.resolveActiveAppForUrl('/profile')).toBeNull();
      expect(service.resolveActiveAppForUrl('/auth/login')).toBeNull();
      expect(service.resolveActiveAppForUrl('/settings/parameters')?.id).toBe('parameters');
      expect(service.resolveActiveAppForUrl('/company?tab=roles')?.id).toBe('company');
      expect(service.resolveActiveAppForUrl('/users')?.id).toBe('company');
      expect(service.resolveActiveAppForUrl('/users/roles')?.id).toBe('company');
    });

    it('calcula ruta post-login inteligente excluyendo help-wiki del conteo operativo', () => {
      verticalProfileService.profile.set({ ...baseProfile, code: 'GYM', menuSections: undefined });

      authService.currentUser.set({
        id: 'u-cashier',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'cajero',
        role: 'CASHIER',
        permissions: ['pos:access'],
      } as never);
      expect(service.resolvePostLoginRoute()).toBe('/pos');

      authService.currentUser.set({
        id: 'u-kiosk',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'kiosco',
        role: 'CASHIER',
        permissions: ['access:checkin_kiosk'],
      } as never);
      expect(service.resolvePostLoginRoute()).toBe('/subscriptions/kiosk');

      authService.currentUser.set({
        id: 'u-multi',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'supervisor',
        role: 'CASHIER',
        permissions: ['pos:access', 'finance:shifts'],
      } as never);
      expect(service.resolvePostLoginRoute()).toBe('/apps');

      authService.currentUser.set({
        id: 'u-empty',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'guest',
        role: 'CASHIER',
        permissions: [],
      } as never);
      expect(service.resolvePostLoginRoute()).toBe('/apps');
    });

    it('prioriza defaultPinnedApps del perfil dinámico cuando no hay pines locales del usuario', () => {
      verticalProfileService.profile.set({
        ...baseProfile,
        code: 'GYM',
        capabilities: {
          ...baseProfile.capabilities,
          hasRecipes: true,
          hasDailyMenus: true,
          hasModifiers: true,
        },
        menuSections: undefined,
        defaultPinnedApps: ['customers', 'pos', 'catalog'],
      });
      authService.currentUser.set({
        id: 'u-admin',
        tenantId: 't-1',
        branchId: 'b-1',
        username: 'admin',
        role: 'ADMIN_TENANT',
        permissions: ['pos:access', 'customers:read', 'catalog:read'],
      } as never);

      expect(service.pinnedAppIds()).toEqual(['customers', 'pos', 'catalog']);
    });
  });
});
