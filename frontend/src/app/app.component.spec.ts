import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Title } from '@angular/platform-browser';
import { AppComponent } from './app.component';
import { routes } from './app.routes';
import { ThemeService } from './core/services/theme.service';
import { AuthService } from './core/services/auth.service';
import { BranchContextService } from './core/services/branch-context.service';
import { FinanceService } from './core/services/finance.service';
import { VerticalProfileService } from './core/services/vertical-profile.service';
import { TopbarContextService } from './core/services/topbar-context.service';
import { UserDto } from './core/models/auth.models';
import { BranchDto } from './core/models/company.models';

describe('AppComponent', () => {
  const mockUser: UserDto = {
    id: 'user-1',
    username: 'admin',
    email: 'admin@restaurant.com',
    role: 'ADMIN_TENANT',
    tenantId: 'tenant-1',
    branchId: 'branch-1',
  };

  const branch1: BranchDto = {
    id: 'branch-1',
    tenantId: 'tenant-1',
    name: 'Sucursal Central',
    timezone: 'America/La_Paz',
    isActive: true,
    createdAt: '2026-10-25T10:00:00Z',
  };

  const branch2: BranchDto = {
    id: 'branch-2',
    tenantId: 'tenant-1',
    name: 'Sucursal Sur',
    timezone: 'America/La_Paz',
    isActive: true,
    createdAt: '2026-10-25T10:00:00Z',
  };

  beforeEach(async () => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');

    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [
        provideRouter([
          { path: 'auth/login', component: AppComponent },
          { path: 'apps', component: AppComponent },
          { path: 'pos', component: AppComponent },
          { path: 'company', component: AppComponent },
          { path: 'settings/parameters', component: AppComponent },
          { path: '**', component: AppComponent },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
  });

  afterEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('should default title and brandInitial to Tecton and update dynamically from /api/v1/public/platform/branding', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const app = fixture.componentInstance;
    const authService = TestBed.inject(AuthService);
    const httpTesting = TestBed.inject(HttpTestingController);
    const titleService = TestBed.inject(Title);

    authService.currentUser.set(mockUser);
    expect(app.title()).toBe('Tecton');
    expect(app.brandInitial()).toBe('T');

    fixture.detectChanges();

    const brandingElBefore = fixture.nativeElement.querySelector('[data-testid="platform-brand-name"]') as HTMLElement;
    expect(brandingElBefore.textContent?.trim()).toBe('Tecton');

    const req = httpTesting.expectOne('/api/v1/public/platform/branding');
    req.flush({ brandName: 'MiMarca POS' });
    fixture.detectChanges();

    expect(app.title()).toBe('MiMarca POS');
    expect(app.brandInitial()).toBe('M');
    expect(titleService.getTitle()).toBe('MiMarca POS');
    expect(brandingElBefore.textContent?.trim()).toBe('MiMarca POS');
  });

  it('should render theme toggle button and toggle theme on click when authenticated', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const authService = TestBed.inject(AuthService);
    authService.currentUser.set(mockUser);
    fixture.detectChanges();

    const themeService = TestBed.inject(ThemeService);
    const initialMode = themeService.isDarkMode();

    const button = fixture.nativeElement.querySelector('[data-testid="theme-toggle-btn"]') as HTMLButtonElement;
    expect(button).toBeTruthy();

    button.click();
    fixture.detectChanges();
    expect(themeService.isDarkMode()).toBe(!initialMode);
  });

  it('should not display the sidebar when user is unauthenticated', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const authService = TestBed.inject(AuthService);
    authService.currentUser.set(null);
    fixture.detectChanges();

    const aside = fixture.nativeElement.querySelector('aside');
    expect(aside).toBeFalsy();
  });

  it('should call authService.logout and clear branch context when clicking logout in authenticated sidebar', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const authService = TestBed.inject(AuthService);
    const branchContext = TestBed.inject(BranchContextService);
    authService.currentUser.set(mockUser);
    const logoutSpy = vi.spyOn(authService, 'logout');
    const clearSpy = vi.spyOn(branchContext, 'clear');
    fixture.detectChanges();

    const logoutBtn = fixture.nativeElement.querySelector('[data-testid="logout-btn"]') as HTMLButtonElement;
    expect(logoutBtn).toBeTruthy();

    logoutBtn.click();
    expect(clearSpy).toHaveBeenCalled();
    expect(logoutSpy).toHaveBeenCalled();
  });

  it('debe filtrar elementos del sidebar según permisos RBAC del usuario', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const authService = TestBed.inject(AuthService);

    // Usuario Cajero: solo permiso pos:access
    const cashierUser: UserDto = {
      ...mockUser,
      role: 'CASHIER',
      permissions: ['pos:access'],
    };
    authService.currentUser.set(cashierUser);
    fixture.detectChanges();

    const posNav = fixture.nativeElement.querySelector('[data-testid="nav-pos"]');
    const cashControlNav = fixture.nativeElement.querySelector('[data-testid="nav-cash-control"]');
    const companyNav = fixture.nativeElement.querySelector('[data-testid="nav-company"]');
    const financeNav = fixture.nativeElement.querySelector('[data-testid="nav-finance"]');
    const usersNav = fixture.nativeElement.querySelector('[data-testid="nav-users"]');

    expect(posNav).toBeTruthy();
    expect(cashControlNav).toBeFalsy();
    expect(companyNav).toBeFalsy();
    expect(financeNav).toBeFalsy();
    expect(usersNav).toBeFalsy();

    // Usuario Admin: acceso a todo
    authService.currentUser.set(mockUser);
    fixture.detectChanges();

    const posNavAdmin = fixture.nativeElement.querySelector('[data-testid="nav-pos"]');
    const cashControlNavAdmin = fixture.nativeElement.querySelector('[data-testid="nav-cash-control"]');
    const companyNavAdmin = fixture.nativeElement.querySelector('[data-testid="nav-company"]');
    const financeNavAdmin = fixture.nativeElement.querySelector('[data-testid="nav-finance"]');
    const appsNavAdmin = fixture.nativeElement.querySelector('[data-testid="nav-apps"]');
    expect(appsNavAdmin).toBeTruthy();
    expect(posNavAdmin).toBeTruthy();
    expect(cashControlNavAdmin).toBeTruthy();
    expect(companyNavAdmin).toBeTruthy();
    expect(financeNavAdmin).toBeTruthy();
  });

  it('debe renderizar la sucursal fija sin dropdown cuando solo hay una sucursal autorizada', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const authService = TestBed.inject(AuthService);
    const branchContext = TestBed.inject(BranchContextService);

    authService.currentUser.set(mockUser);
    branchContext.branches.set([branch1]);
    branchContext.setActiveBranch(branch1);
    fixture.detectChanges();

    const singleBranch = fixture.nativeElement.querySelector('[data-testid="single-branch-name"]');
    const dropdownBtn = fixture.nativeElement.querySelector('[data-testid="branch-selector-btn"]');

    expect(singleBranch).toBeTruthy();
    expect(singleBranch.textContent.trim()).toBe('Sucursal Central');
    expect(dropdownBtn).toBeFalsy();
  });

  it('debe renderizar el dropdown interactivo y permitir cambiar de sucursal cuando hay múltiples sucursales', () => {
    const fixture = TestBed.createComponent(AppComponent);
    const authService = TestBed.inject(AuthService);
    const branchContext = TestBed.inject(BranchContextService);

    authService.currentUser.set(mockUser);
    branchContext.branches.set([branch1, branch2]);
    branchContext.setActiveBranch(branch1);
    fixture.detectChanges();

    const dropdownBtn = fixture.nativeElement.querySelector('[data-testid="branch-selector-btn"]') as HTMLButtonElement;
    expect(dropdownBtn).toBeTruthy();

    const activeName = fixture.nativeElement.querySelector('[data-testid="active-branch-name"]');
    expect(activeName.textContent.trim()).toBe('Sucursal Central');

    // Desplegar menú
    dropdownBtn.click();
    fixture.detectChanges();

    const menu = fixture.nativeElement.querySelector('[data-testid="branch-dropdown-menu"]');
    expect(menu).toBeTruthy();

    // Seleccionar branch 2
    const optionBranch2 = fixture.nativeElement.querySelector('[data-testid="branch-option-branch-2"]') as HTMLButtonElement;
    expect(optionBranch2).toBeTruthy();
    optionBranch2.click();
    fixture.detectChanges();

    expect(branchContext.activeBranchId()).toBe('branch-2');
    expect(fixture.nativeElement.querySelector('[data-testid="branch-dropdown-menu"]')).toBeFalsy();
  });

  describe('Sidebar Móvil y Responsivo (< 1024px) - TASK-212', () => {
    it('debe inicializarse con el sidebar cerrado en pantallas móviles', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const app = fixture.componentInstance;
      expect(app.isSidebarOpen()).toBe(false);
    });

    it('debe renderizar el botón hamburguesa y alternar la apertura/cierre del sidebar al pulsarlo', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.detectChanges();

      const toggleBtn = fixture.nativeElement.querySelector('[data-testid="sidebar-toggle-btn"]') as HTMLButtonElement;
      expect(toggleBtn).toBeTruthy();

      const sidebar = fixture.nativeElement.querySelector('[data-testid="main-sidebar"]') as HTMLElement;
      expect(sidebar).toBeTruthy();
      expect(sidebar.classList.contains('-translate-x-full')).toBe(true);

      // Clic para abrir
      toggleBtn.click();
      fixture.detectChanges();

      expect(fixture.componentInstance.isSidebarOpen()).toBe(true);
      expect(sidebar.classList.contains('translate-x-0')).toBe(true);
      expect(toggleBtn.getAttribute('aria-expanded')).toBe('true');

      // Clic para cerrar
      toggleBtn.click();
      fixture.detectChanges();

      expect(fixture.componentInstance.isSidebarOpen()).toBe(false);
      expect(sidebar.classList.contains('-translate-x-full')).toBe(true);
    });

    it('debe renderizar el backdrop únicamente cuando el sidebar está abierto y cerrarlo al hacer clic en él', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="sidebar-backdrop"]')).toBeFalsy();

      fixture.componentInstance.openSidebar();
      fixture.detectChanges();

      const backdrop = fixture.nativeElement.querySelector('[data-testid="sidebar-backdrop"]') as HTMLElement;
      expect(backdrop).toBeTruthy();

      backdrop.click();
      fixture.detectChanges();

      expect(fixture.componentInstance.isSidebarOpen()).toBe(false);
      expect(fixture.nativeElement.querySelector('[data-testid="sidebar-backdrop"]')).toBeFalsy();
    });

    it('debe cerrar el sidebar al pulsar el botón de cierre (X) en el encabezado del sidebar', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.componentInstance.openSidebar();
      fixture.detectChanges();

      const closeBtn = fixture.nativeElement.querySelector('[data-testid="sidebar-close-btn"]') as HTMLButtonElement;
      expect(closeBtn).toBeTruthy();

      closeBtn.click();
      fixture.detectChanges();

      expect(fixture.componentInstance.isSidebarOpen()).toBe(false);
    });

    it('debe cerrar el sidebar al presionar la tecla Escape', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.componentInstance.openSidebar();
      fixture.detectChanges();

      expect(fixture.componentInstance.isSidebarOpen()).toBe(true);

      window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      fixture.detectChanges();

      expect(fixture.componentInstance.isSidebarOpen()).toBe(false);
    });

    it('debe cerrar el sidebar al hacer clic en un enlace de navegación', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.componentInstance.openSidebar();
      fixture.detectChanges();

      const posLink = fixture.nativeElement.querySelector('[data-testid="nav-pos"]') as HTMLAnchorElement;
      expect(posLink).toBeTruthy();

      posLink.click();
      fixture.detectChanges();

      expect(fixture.componentInstance.isSidebarOpen()).toBe(false);
    });
  });

  describe('Sidebar Ultra-Limpio 1-Nivel y Slot "En uso ahora" (TASK-1050 / ADR-0040)', () => {
    it('muestra botón protagonista Aplicaciones y accesos fijados de 1 solo nivel sin acordeones', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="nav-apps"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="nav-pos"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="nav-catalog-toggle"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="nav-config-group"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="nav-parameters"]')).toBeFalsy();
    });

    it('muestra el slot temporal "EN USO AHORA" para un módulo no fijado y permite fijarlo in-situ', async () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      const router = TestBed.inject(Router);
      authService.currentUser.set(mockUser);

      await router.navigateByUrl('/settings/parameters');
      fixture.detectChanges();

      const tempSlot = fixture.nativeElement.querySelector('[data-testid="sidebar-temp-slot"]') as HTMLElement;
      const tempLink = fixture.nativeElement.querySelector('[data-testid="sidebar-temp-link"]') as HTMLAnchorElement;
      expect(tempSlot).toBeTruthy();
      expect(tempSlot.textContent).toContain('EN USO AHORA');
      expect(tempSlot.textContent).toContain('Parámetros');
      expect(tempLink.getAttribute('title')).toBe('Parámetros del Sistema');

      const pinBtn = fixture.nativeElement.querySelector('[data-testid="sidebar-temp-pin-btn"]') as HTMLButtonElement;
      expect(pinBtn).toBeTruthy();
      pinBtn.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="sidebar-temp-slot"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="nav-parameters"]')).toBeTruthy();
    });

    it('oculta el slot temporal cuando se visita /apps o una app ya fijada como /pos', async () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      const router = TestBed.inject(Router);
      authService.currentUser.set(mockUser);

      await router.navigateByUrl('/apps');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="sidebar-temp-slot"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="topbar-apps-back-btn"]')).toBeFalsy();

      await router.navigateByUrl('/pos');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="sidebar-temp-slot"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="topbar-apps-back-btn"]')).toBeTruthy();
    });
  });

  describe('Design System v3.1 Shell (ADR-0037)', () => {
    it('debe renderizar topbar transparente con elementos flotantes y etiquetas en Mini-Rail 76px', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      const themeService = TestBed.inject(ThemeService);
      authService.currentUser.set(mockUser);
      themeService.setSidebarCollapseMode('mini-rail');
      themeService.setDesktopSidebarCollapsed(true);
      fixture.detectChanges();

      const header = fixture.nativeElement.querySelector('[data-testid="app-topbar"]') as HTMLElement;
      expect(header).toBeTruthy();
      expect(header.className).toContain('bg-transparent');

      const sidebar = fixture.nativeElement.querySelector('[data-testid="main-sidebar"]') as HTMLElement;
      expect(sidebar.className).toContain('lg:w-[76px]');

      const miniLabels = fixture.nativeElement.querySelectorAll('[data-testid="mini-rail-label"]');
      expect(miniLabels.length).toBeGreaterThan(0);
    });

    it('debe ocultar el shell ERP cuando isFullscreenShell es true manteniendo outlet y toast portal', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.componentInstance.isFullscreenShell.set(true);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="main-sidebar"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="app-topbar"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('router-outlet')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('app-toast-portal')).toBeTruthy();
    });

    it('BUG-905: NO debe montar el shell ERP sobre /auth/login ni /onboarding cuando el usuario se autentica antes de completar la navegación', () => {
      const publicShellPaths = ['', 'auth/login', 'login', 't/:slug', 'onboarding'];
      for (const path of publicShellPaths) {
        const route = routes.find((r) => r.path === path);
        expect(route?.data?.['fullscreenShell'], `La ruta '${path}' debe declarar fullscreenShell: true`).toBe(true);
      }

      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);

      fixture.componentInstance.currentUrl.set('/onboarding');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="main-sidebar"]')).toBeFalsy();

      fixture.componentInstance.currentUrl.set('/auth/login');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="main-sidebar"]')).toBeFalsy();

      fixture.componentInstance.currentUrl.set('/pos');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="main-sidebar"]')).toBeTruthy();
    });

    it('debe mostrar topbar-shift-pill independiente en /pos y /cash-control y enlace Kiosco con target="_blank" (TASK-918)', async () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      const financeService = TestBed.inject(FinanceService);
      const verticalProfileService = TestBed.inject(VerticalProfileService);

      authService.currentUser.set({
        ...mockUser,
        permissions: ['pos:access', 'access:checkin_kiosk'],
      });
      verticalProfileService.profile.set({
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
        menuSections: [
          {
            id: 'sec-gym',
            caption: 'Gimnasio',
            items: [
              {
                id: 'kiosk-item',
                label: 'Kiosco Check-in QR',
                icon: 'qr-code',
                route: '/subscriptions/kiosk',
                testId: 'nav-gym-kiosk',
                visible: true,
                children: [],
              },
            ],
          },
        ],
      });
      financeService.currentShift.set(null);
      const router = TestBed.inject(Router);
      await router.navigateByUrl('/inventory');
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="topbar-shift-pill"]')).toBeNull();

      await router.navigateByUrl('/pos');
      fixture.detectChanges();

      const shiftPill = fixture.nativeElement.querySelector('[data-testid="topbar-shift-pill"]') as HTMLElement;
      expect(shiftPill).toBeTruthy();
      expect(shiftPill.textContent).toContain('Caja Cerrada');

      financeService.currentShift.set({
        id: 'shift-1',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        openedBy: 'user-1',
        openedAt: '2026-11-28T08:00:00Z',
        initialCash: 100,
        totalCashSales: 0,
        totalCardSales: 0,
        totalOtherSales: 0,
        totalCashExpenses: 0,
        expectedCash: 100,
        status: 'OPEN',
      });
      fixture.detectChanges();
      const openShiftPill = fixture.nativeElement.querySelector('[data-testid="topbar-shift-pill"]') as HTMLElement;
      expect(openShiftPill).toBeTruthy();
      expect(openShiftPill.textContent).toContain('Turno Abierto');

      const kioskLink = fixture.nativeElement.querySelector('[data-testid="nav-gym-kiosk"]') as HTMLAnchorElement;
      expect(kioskLink).toBeTruthy();
      expect(kioskLink.getAttribute('target')).toBe('_blank');
      expect(kioskLink.getAttribute('rel')).toContain('noopener');
      expect(kioskLink.querySelector('app-icon')).toBeTruthy();
    });

    it('debe mantener el footer global fijo fuera del contenedor scrolleable main', () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      authService.currentUser.set(mockUser);
      fixture.detectChanges();

      const main = fixture.nativeElement.querySelector('main') as HTMLElement;
      const footer = fixture.nativeElement.querySelector('[data-testid="app-global-footer"]') as HTMLElement;

      expect(main).toBeTruthy();
      expect(footer).toBeTruthy();
      expect(main.contains(footer)).toBe(false);
      expect(main.className).toContain('min-h-0');
      expect(main.className).toContain('overflow-y-auto');
      expect(footer.className).toContain('shrink-0');
    });

    it('debe marcar la aplicación temporal activa con activemenu (sin text-primary invisible en forest-light)', async () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      const themeService = TestBed.inject(ThemeService);
      const router = TestBed.inject(Router);
      themeService.setThemeById('forest-light');
      authService.currentUser.set(mockUser);

      await router.navigateByUrl('/settings/parameters');
      fixture.detectChanges();

      const tempLink = fixture.nativeElement.querySelector('[data-testid="sidebar-temp-link"]') as HTMLAnchorElement;
      expect(tempLink).toBeTruthy();
      expect(tempLink.classList.contains('activemenu')).toBe(true);
      expect(tempLink.classList.contains('text-primary')).toBe(false);
    });

    it('debe redirigir /roles a /company?tab=roles en lugar de caer en el wildcard', () => {
      const rolesAlias = routes.find((r) => r.path === 'roles');
      expect(rolesAlias).toBeTruthy();
      expect(typeof rolesAlias?.redirectTo).toBe('function');

      const router = TestBed.inject(Router);
      const urlTree = TestBed.runInInjectionContext(() =>
        (rolesAlias!.redirectTo as () => unknown)()
      );
      expect(router.serializeUrl(urlTree as never)).toBe('/company?tab=roles');
    });

    it('debe colapsar Volver a Aplicaciones a solo flecha, mostrar Accesos y ajustar densidad del Topbar con tabs contextuales', async () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      const verticalProfile = TestBed.inject(VerticalProfileService);
      const topbarContext = TestBed.inject(TopbarContextService);
      const router = TestBed.inject(Router);

      authService.currentUser.set(mockUser);
      verticalProfile.profile.set({
        ...verticalProfile.profile(),
        effectiveProgramCodes: ['ACCESS_RECEPTION'],
      });
      await router.navigateByUrl('/inventory');
      fixture.detectChanges();

      const liveBtn = fixture.nativeElement.querySelector(
        '[data-testid="live-attendance-toggle-btn"]'
      ) as HTMLButtonElement;
      expect(liveBtn).toBeTruthy();
      expect(liveBtn.textContent).toContain('Accesos');
      expect(liveBtn.textContent).not.toContain('En Vivo');

      const backBtnBefore = fixture.nativeElement.querySelector(
        '[data-testid="topbar-apps-back-btn"]'
      ) as HTMLElement;
      expect(backBtnBefore.textContent).toContain('Aplicaciones');

      const owner = Symbol('catalog-6-tabs');
      topbarContext.register(owner, {
        items: [
          { key: '1', label: 'Uno' },
          { key: '2', label: 'Dos' },
          { key: '3', label: 'Tres' },
          { key: '4', label: 'Cuatro' },
          { key: '5', label: 'Cinco' },
          { key: '6', label: 'Seis' },
        ],
        activeKey: '1',
        ariaLabel: 'Catálogo',
        activeExtension: null,
        onTabChange: () => undefined,
        onExitExtension: () => undefined,
      });
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('[data-testid="topbar-context-slot"]')).toBeTruthy();
      const backBtnAfter = fixture.nativeElement.querySelector(
        '[data-testid="topbar-apps-back-btn"]'
      ) as HTMLElement;
      expect(backBtnAfter.textContent?.trim()).toBe('');
      expect(fixture.componentInstance.topbarLabelVisibilityClass()).toBe('hidden');

      topbarContext.unregister(owner);
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="topbar-context-slot"]')).toBeNull();
    });

    it('debe ocultar el botón del Checklist en la esquina al completarse y mostrarlo al reactivarse (TASK-1111)', async () => {
      const fixture = TestBed.createComponent(AppComponent);
      const authService = TestBed.inject(AuthService);
      const router = TestBed.inject(Router);
      authService.currentUser.set(mockUser);
      await router.navigateByUrl('/apps');
      const tour = fixture.componentInstance.tourService;

      tour.resetAndRestartTour();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="restart-tour-btn"]')).toBeTruthy();

      tour.completeTour();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="restart-tour-btn"]')).toBeNull();

      tour.resetAndRestartTour();
      fixture.detectChanges();
      expect(fixture.nativeElement.querySelector('[data-testid="restart-tour-btn"]')).toBeTruthy();
    });
  });
});
