import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { AppsLauncherComponent } from './apps-launcher.component';
import { AuthService } from '../../core/services/auth.service';
import { NavigationRegistryService } from '../../core/services/navigation-registry.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { VerticalProfileDto } from '../../core/models/company.models';

describe('AppsLauncherComponent (/apps Hub)', () => {
  let fixture: ComponentFixture<AppsLauncherComponent>;
  let authService: AuthService;
  let navigationRegistry: NavigationRegistryService;
  let verticalProfileService: VerticalProfileService;

  const gymProfile: VerticalProfileDto = {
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
    labels: {
      sellableSingular: 'Plan / Servicio',
      sellablePlural: 'Servicios y Productos',
      branchManagementSection: 'Catálogo e Inventario',
    },
    defaultCancellationPolicy: 'NO_PHYSICAL_IMPACT',
    availableTemplates: [],
  };

  beforeEach(async () => {
    localStorage.clear();

    await TestBed.configureTestingModule({
      imports: [AppsLauncherComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    authService = TestBed.inject(AuthService);
    navigationRegistry = TestBed.inject(NavigationRegistryService);
    verticalProfileService = TestBed.inject(VerticalProfileService);

    authService.currentUser.set({
      id: 'user-1',
      tenantId: 'tenant-1',
      branchId: 'branch-1',
      username: 'belen',
      fullName: 'Belén Vargas',
      role: 'ADMIN_TENANT',
      permissions: ['*'],
    } as never);
    verticalProfileService.profile.set(gymProfile);

    fixture = TestBed.createComponent(AppsLauncherComponent);
    fixture.detectChanges();
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('renderiza saludo personalizado, categorías y tarjetas independientes de aplicaciones', () => {
    const heading = fixture.nativeElement.querySelector('[data-testid="apps-greeting-heading"]') as HTMLElement;
    expect(heading?.textContent).toContain('Hola, Belén');

    expect(fixture.nativeElement.querySelector('[data-testid="app-card-pos"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="app-card-company"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="app-card-parameters"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="app-card-reporting"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="apps-customize-btn"]')).toBeNull();
  });

  it('filtra resultados de apps y sub-pestañas en tiempo real mediante el buscador', () => {
    const searchInput = fixture.nativeElement.querySelector('[data-testid="apps-search-input"]') as HTMLInputElement;
    expect(searchInput).toBeTruthy();

    searchInput.value = 'roles';
    searchInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const rolesResult = fixture.nativeElement.querySelector('[data-testid="search-result-tab-roles"]') as HTMLAnchorElement;
    expect(rolesResult).toBeTruthy();
    expect(rolesResult.getAttribute('href')).toContain('/company');
    expect(rolesResult.getAttribute('href')).toContain('tab=roles');

    searchInput.value = 'sin-resultados-xyz';
    searchInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const emptyState = fixture.nativeElement.querySelector('[data-testid="apps-search-empty"]') as HTMLElement;
    expect(emptyState).toBeTruthy();

    const clearBtn = fixture.nativeElement.querySelector('[data-testid="apps-search-clear-btn"]') as HTMLButtonElement;
    clearBtn.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="app-card-pos"]')).toBeTruthy();
  });

  it('alterna el anclaje de una tarjeta con aria-pressed sin navegar y restaura predeterminados', () => {
    const pinParamsBtn = fixture.nativeElement.querySelector('[data-testid="app-pin-btn-parameters"]') as HTMLButtonElement;
    expect(pinParamsBtn).toBeTruthy();
    expect(pinParamsBtn.getAttribute('aria-pressed')).toBe('false');
    expect(navigationRegistry.isPinned('parameters')).toBe(false);

    pinParamsBtn.click();
    fixture.detectChanges();

    expect(pinParamsBtn.getAttribute('aria-pressed')).toBe('true');
    expect(navigationRegistry.isPinned('parameters')).toBe(true);

    const resetBtn = fixture.nativeElement.querySelector('[data-testid="apps-reset-pins-btn"]') as HTMLButtonElement;
    expect(resetBtn).toBeTruthy();
    resetBtn.click();
    fixture.detectChanges();

    expect(navigationRegistry.isPinned('parameters')).toBe(false);
    expect(pinParamsBtn.getAttribute('aria-pressed')).toBe('false');
  });

  it('distingue visualmente las tarjetas fijadas y el botón de pin con acento de marca', () => {
    const posCard = fixture.nativeElement.querySelector('[data-testid="app-card-pos"]') as HTMLElement;
    const posPinBtn = fixture.nativeElement.querySelector('[data-testid="app-pin-btn-pos"]') as HTMLButtonElement;
    const posBadge = fixture.nativeElement.querySelector('[data-testid="app-pinned-badge-pos"]') as HTMLElement;
    const paramsCard = fixture.nativeElement.querySelector('[data-testid="app-card-parameters"]') as HTMLElement;
    const paramsPinBtn = fixture.nativeElement.querySelector('[data-testid="app-pin-btn-parameters"]') as HTMLButtonElement;

    expect(posPinBtn.getAttribute('aria-pressed')).toBe('true');
    expect(posCard.classList.contains('border-primary/50')).toBe(true);
    expect(posPinBtn.classList.contains('bg-primary')).toBe(true);
    expect(posPinBtn.classList.contains('text-white')).toBe(true);
    expect(posBadge).toBeTruthy();
    expect(posBadge.textContent).toContain('Fijada');

    expect(paramsPinBtn.getAttribute('aria-pressed')).toBe('false');
    expect(paramsCard.classList.contains('border-primary/50')).toBe(false);
    expect(paramsPinBtn.classList.contains('bg-primary')).toBe(false);
    expect(fixture.nativeElement.querySelector('[data-testid="app-pinned-badge-parameters"]')).toBeNull();
  });

  it('renderiza la tarjeta de Kiosco con target="_blank" y rel="noopener noreferrer"', () => {
    const kioskCard = fixture.nativeElement.querySelector('[data-testid="app-card-gym-kiosk"]') as HTMLAnchorElement;
    expect(kioskCard).toBeTruthy();
    expect(kioskCard.getAttribute('target')).toBe('_blank');
    expect(kioskCard.getAttribute('rel')).toContain('noopener');
  });
});
