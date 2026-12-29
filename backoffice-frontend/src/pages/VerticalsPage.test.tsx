import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { AuthContext } from '../context/authContext';
import { programsApi, verticalsApi } from '../services/backofficeApi';
import type { SystemProgramDto, VerticalProfileDto } from '../types/api';
import { VerticalsPage } from './VerticalsPage';

const SAMPLE_VERTICALS: VerticalProfileDto[] = [
  {
    code: 'RESTAURANT',
    displayName: 'Restaurante y Gastronomía',
    description: 'Carta, menús del día y comandas.',
    enabled: true,
    comingSoon: false,
    capabilities: {
      hasRecipes: true,
      hasDailyMenus: true,
      hasModifiers: true,
      hasServiceModalities: true,
      hasKitchenComanda: true,
      hasDirectInventory: true,
      hasCustomers: true,
      hasSubscriptions: false,
      hasAccessControl: false,
    },
    labels: {
      sellablePlural: 'Platos',
      branchManagementSection: 'Gestión del Restaurante',
    },
    defaultCancellationPolicy: 'KITCHEN_PREP_CHECK',
    availableTemplates: [],
    effectiveProgramCodes: ['POS_TERMINAL', 'CATALOG_ITEMS'],
    menuSections: [
      {
        id: 'daily-ops',
        caption: 'Operaciones Diarias',
        visible: true,
        items: [
          {
            id: 'pos',
            label: 'Punto de Venta (POS)',
            shortLabel: 'POS',
            icon: 'pos-terminal',
            route: '/pos',
            testId: 'nav-pos',
            visible: true,
            children: [],
          },
          {
            id: 'cash-control',
            label: 'Control de Caja',
            shortLabel: 'Caja',
            icon: 'wallet-money',
            route: '/cash-control',
            testId: 'nav-cash-control',
            visible: true,
            children: [],
          },
        ],
      },
      {
        id: 'branch-mgmt',
        caption: 'Gestión del Restaurante',
        visible: true,
        items: [
          {
            id: 'catalog',
            label: 'Catálogo',
            shortLabel: 'Catálogo',
            icon: 'chef-hat',
            route: '/catalog',
            testId: 'nav-catalog',
            defaultExpanded: false,
            visible: true,
            children: [
              {
                id: 'catalog-dishes',
                label: 'Platos',
                route: '/catalog',
                queryParams: { tab: 'dishes' },
                testId: 'nav-catalog-dishes',
                visible: true,
              },
              {
                id: 'catalog-menus',
                label: 'Menús del Día',
                route: '/catalog',
                queryParams: { tab: 'menus' },
                testId: 'nav-catalog-menus',
                visible: true,
              },
            ],
          },
        ],
      },
    ],
  },
  {
    code: 'GYM',
    displayName: 'Gimnasio / Fitness',
    description: 'Planes y socios QR.',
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
    menuSections: [
      {
        id: 'daily-ops',
        caption: 'Operaciones Diarias',
        visible: true,
        items: [
          {
            id: 'gym-members',
            label: 'Socios y QR',
            shortLabel: 'Socios',
            icon: 'id-card',
            route: '/gym/members',
            testId: 'nav-gym-members',
            visible: true,
            children: [],
          },
        ],
      },
    ],
  },
];

function renderVerticalsPage(isSuperAdmin = true) {
  return render(
    <AuthContext.Provider
      value={{
        admin: {
          adminId: 'a-1',
          username: isSuperAdmin ? 'superadmin' : 'operador',
          email: null,
          fullName: 'Admin',
          role: isSuperAdmin ? 'SUPERADMIN' : 'PLATFORM_OPERATOR',
          mustChangePassword: false,
        },
        isAuthenticated: true,
        isSuperAdmin,
        isBootstrapping: false,
        login: vi.fn(),
        logout: vi.fn(),
        refreshProfile: vi.fn(),
        applyUpdatedPrincipal: vi.fn(),
      }}
    >
      <VerticalsPage />
    </AuthContext.Provider>,
  );
}

describe('VerticalsPage - Gestión de Rubros y Menú Dinámico de 2 Niveles', () => {
  const SAMPLE_PROGRAMS: SystemProgramDto[] = [
    {
      code: 'POS_TERMINAL',
      parentCode: null,
      routePath: '/pos',
      queryParams: {},
      defaultLabel: 'Punto de Venta (POS)',
      defaultShortLabel: 'POS',
      defaultIcon: 'pos-terminal',
      testId: 'nav-pos',
      exactRoute: false,
      module: 'POS',
      sortOrder: 10,
      active: true,
      permissions: ['pos:access'],
    },
    {
      code: 'CATALOG_ITEMS',
      parentCode: null,
      routePath: '/catalog',
      queryParams: { tab: 'dishes' },
      defaultLabel: 'Productos / Servicios',
      defaultShortLabel: 'Catálogo',
      defaultIcon: 'chef-hat',
      testId: 'nav-catalog-dishes',
      exactRoute: false,
      module: 'CATALOG',
      sortOrder: 60,
      active: true,
      permissions: ['catalog:read'],
    },
    {
      code: 'INVENTORY_COUNTS',
      parentCode: 'INVENTORY_STOCK',
      routePath: '/inventory',
      queryParams: { tab: 'counts' },
      defaultLabel: 'Conteo Físico',
      defaultShortLabel: 'Conteo',
      defaultIcon: 'clipboard-list',
      testId: 'nav-inventory-counts',
      exactRoute: false,
      module: 'INVENTORY',
      sortOrder: 72,
      active: true,
      permissions: ['inventory:read', 'inventory:adjust'],
    },
    {
      code: 'CATALOG_RECIPES',
      parentCode: 'CATALOG_ITEMS',
      routePath: '/catalog',
      queryParams: { tab: 'dishes' },
      defaultLabel: 'Recetas y Composición (BOM)',
      defaultShortLabel: 'Recetas BOM',
      defaultIcon: 'box-minimalistic',
      testId: 'nav-catalog-recipes',
      exactRoute: false,
      module: 'CATALOG',
      sortOrder: 65,
      active: true,
      permissions: ['catalog:write'],
    },
  ];

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('permite cambiar títulos en ambos niveles, elegir icono SVG visual, alternar programas y guardar cambios', async () => {
    vi.spyOn(verticalsApi, 'listAll').mockResolvedValue(SAMPLE_VERTICALS);
    vi.spyOn(programsApi, 'listAll').mockResolvedValue(SAMPLE_PROGRAMS);
    const updateProgramsSpy = vi
      .spyOn(verticalsApi, 'updatePrograms')
      .mockResolvedValue(['POS_TERMINAL', 'CATALOG_ITEMS', 'CATALOG_RECIPES']);
    const updateSpy = vi
      .spyOn(verticalsApi, 'update')
      .mockImplementation(async (code, payload) => ({
        ...SAMPLE_VERTICALS[0],
        code,
        displayName: payload.displayName,
        description: payload.description,
        enabled: payload.enabled,
        comingSoon: payload.comingSoon,
        defaultCancellationPolicy: payload.defaultCancellationPolicy,
        capabilities: payload.capabilities,
        labels: payload.labels,
        menuSections: payload.menuSections,
      }));

    renderVerticalsPage(true);

    const catalogInput = await screen.findByLabelText('Título de grupo catalog');
    const user = userEvent.setup();

    // Ingresar nombre de icono SVG para Nivel 1
    const iconInput = screen.getByLabelText('Icono de catalog');
    await user.clear(iconInput);
    await user.type(iconInput, 'store');

    // Nivel 2 no tiene selector de icono
    expect(screen.queryByLabelText('Icono de catalog-dishes')).not.toBeInTheDocument();

    // Activar programa CATALOG_RECIPES en la plantilla
    await user.click(screen.getByLabelText('Programa CATALOG_RECIPES'));

    await user.clear(catalogInput);
    await user.type(catalogInput, 'Carta y Productos');

    const dishesInput = screen.getByLabelText('Título sub-ítem catalog-dishes');
    await user.clear(dishesInput);
    await user.type(dishesInput, 'Especialidades');

    // Reordenar sección "branch-mgmt" hacia arriba
    const branchSection = screen.getByTestId('menu-section-branch-mgmt');
    await user.click(within(branchSection).getByLabelText(/Subir sección/i));

    // Bajar primer sub-ítem dentro de Catálogo
    await user.click(screen.getByLabelText('Bajar sub-ítem Especialidades'));

    await user.click(screen.getByRole('button', { name: /Guardar Cambios/i }));

    await waitFor(() => {
      expect(updateSpy).toHaveBeenCalledTimes(1);
    });

    expect(updateProgramsSpy).toHaveBeenCalledWith('RESTAURANT', [
      'POS_TERMINAL',
      'CATALOG_ITEMS',
      'CATALOG_RECIPES',
    ]);
    const [savedCode, savedPayload] = updateSpy.mock.calls[0];
    expect(savedCode).toBe('RESTAURANT');
    expect(savedPayload.menuSections[0].id).toBe('branch-mgmt');
    expect(savedPayload.menuSections[0].items[0].icon).toBe('store');
    expect(savedPayload.menuSections[0].items[0].label).toBe('Carta y Productos');
    expect(savedPayload.menuSections[0].items[0].children?.map((c) => c.label)).toEqual([
      'Menús del Día',
      'Especialidades',
    ]);
  });

  it('permite promover un sub-ítem de Nivel 2 a Nivel 1 y restaurar menú por defecto', async () => {
    vi.spyOn(verticalsApi, 'listAll').mockResolvedValue(SAMPLE_VERTICALS);
    vi.spyOn(programsApi, 'listAll').mockResolvedValue(SAMPLE_PROGRAMS);
    const resetSpy = vi.spyOn(verticalsApi, 'resetMenu').mockResolvedValue(SAMPLE_VERTICALS[0]);

    renderVerticalsPage(true);
    await screen.findByLabelText('Título de grupo catalog');

    const user = userEvent.setup();
    await user.click(screen.getByLabelText('Promover Menús del Día a Nivel 1'));

    const branchSection = screen.getByTestId('menu-section-branch-mgmt');
    expect(within(branchSection).getByTestId('menu-item-catalog-menus')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Restaurar Menú por Defecto/i }));
    await waitFor(() => {
      expect(resetSpy).toHaveBeenCalledWith('RESTAURANT');
    });
  });

  it('muestra la vista en modo solo lectura para PLATFORM_OPERATOR', async () => {
    vi.spyOn(verticalsApi, 'listAll').mockResolvedValue(SAMPLE_VERTICALS);
    vi.spyOn(programsApi, 'listAll').mockResolvedValue(SAMPLE_PROGRAMS);
    renderVerticalsPage(false);

    await screen.findByText(/Modo solo lectura/i);
    expect(screen.queryByRole('button', { name: /Guardar Cambios/i })).not.toBeInTheDocument();
  });

  it('filtra secciones e ítems desde el buscador del menú sin perder la edición', async () => {
    vi.spyOn(verticalsApi, 'listAll').mockResolvedValue(SAMPLE_VERTICALS);
    vi.spyOn(programsApi, 'listAll').mockResolvedValue(SAMPLE_PROGRAMS);
    renderVerticalsPage(true);

    const searchInput = await screen.findByLabelText(/Buscar en el menú del rubro/i);
    const user = userEvent.setup();
    await user.type(searchInput, 'Menús');

    expect(screen.getByTestId('menu-section-branch-mgmt')).toBeInTheDocument();
    expect(screen.queryByTestId('menu-section-daily-ops')).not.toBeInTheDocument();
  });

  it('oculta controles obsoletos de acordeón, previsualiza Hub /apps + Sidebar y guarda defaultPinnedApps', async () => {
    vi.spyOn(verticalsApi, 'listAll').mockResolvedValue([
      {
        ...SAMPLE_VERTICALS[0],
        defaultPinnedApps: ['pos'],
      },
      SAMPLE_VERTICALS[1],
    ]);
    vi.spyOn(programsApi, 'listAll').mockResolvedValue(SAMPLE_PROGRAMS);
    vi.spyOn(verticalsApi, 'updatePrograms').mockResolvedValue(['POS_TERMINAL', 'CATALOG_ITEMS']);
    const updateSpy = vi
      .spyOn(verticalsApi, 'update')
      .mockImplementation(async (code, payload) => ({
        ...SAMPLE_VERTICALS[0],
        code,
        ...payload,
      }));

    renderVerticalsPage(true);
    await screen.findByLabelText('Título de grupo catalog');

    expect(screen.queryByText(/Expandido por defecto/i)).not.toBeInTheDocument();
    expect(screen.getByText(/Sidebar Fijado/i)).toBeInTheDocument();
    expect(screen.getByText('Hub Aplicaciones (/apps)')).toBeInTheDocument();

    const user = userEvent.setup();
    await user.click(screen.getByRole('button', { name: /Fijar catalog/i }));
    await user.click(screen.getByRole('button', { name: /Guardar Cambios/i }));

    await waitFor(() => {
      expect(updateSpy).toHaveBeenCalledTimes(1);
    });
    expect(updateSpy.mock.calls[0][1].defaultPinnedApps).toEqual(['pos', 'catalog']);
  });
});
