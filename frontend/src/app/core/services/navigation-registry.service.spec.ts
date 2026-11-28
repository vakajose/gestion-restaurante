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
});
