import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of, throwError } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { OnboardingComponent } from './onboarding.component';
import { OnboardingService } from '../../core/services/onboarding.service';
import { AuthService } from '../../core/services/auth.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { OnboardingTourService } from '../../core/services/onboarding-tour.service';
import { ThemeService } from '../../core/services/theme.service';
import { DEFAULT_RESTAURANT_VERTICAL_PROFILE, VerticalProfileService } from '../../core/services/vertical-profile.service';
import { OnboardingResultDto } from '../../core/models/company.models';
import { BOUND_TENANT_STORAGE_KEY } from '../auth/tenant-binding.service';

describe('OnboardingComponent (PB-083 Split-Screen 3 Pasos)', () => {
  let component: OnboardingComponent;
  let fixture: ComponentFixture<OnboardingComponent>;
  let onboardingServiceSpy: {
    listPublicVerticals: ReturnType<typeof vi.fn>;
    checkSlugAvailability: ReturnType<typeof vi.fn>;
    checkAvailability: ReturnType<typeof vi.fn>;
    registerOnboarding: ReturnType<typeof vi.fn>;
  };
  let authServiceSpy: {
    establishSessionFromOnboarding: ReturnType<typeof vi.fn>;
  };
  let branchContextSpy: {
    loadBranches: ReturnType<typeof vi.fn>;
  };
  let verticalProfileSpy: {
    loadProfile: ReturnType<typeof vi.fn>;
  };
  let tourService: OnboardingTourService;
  let router: Router;

  const mockOnboardingResult: OnboardingResultDto = {
    tenantId: 'tenant-new-1',
    branchId: 'branch-new-1',
    adminUserId: 'admin-new-1',
    slug: 'bella-napoli',
    accessToken: 'jwt-new-token',
    token: 'jwt-new-token',
    user: {
      id: 'admin-new-1',
      username: 'carlos',
      email: null,
      role: 'ADMIN_TENANT',
      tenantId: 'tenant-new-1',
      branchId: 'branch-new-1',
      tenantSlug: 'bella-napoli',
    },
  };

  beforeEach(async () => {
    localStorage.clear();

    onboardingServiceSpy = {
      listPublicVerticals: vi.fn().mockReturnValue(of([
        {
          ...DEFAULT_RESTAURANT_VERTICAL_PROFILE,
          availableTemplates: [
            {
              code: 'FAST_FOOD',
              title: 'Comida Rápida / Pizzería',
              subtitle: 'Flujo ágil',
              sampleItems: ['Hamburguesa Clásica'],
              emptyTemplate: false,
            },
            {
              code: 'TRADITIONAL',
              title: 'Restaurante a la Carta',
              subtitle: 'Atención tradicional',
              sampleItems: ['Sopa de Maní'],
              emptyTemplate: false,
            },
            {
              code: 'EMPTY',
              title: 'Empezar en Blanco (Vacía)',
              subtitle: 'Sin catálogo de ejemplo',
              sampleItems: [],
              emptyTemplate: true,
            },
          ],
        },
        {
          ...DEFAULT_RESTAURANT_VERTICAL_PROFILE,
          code: 'RETAIL',
          displayName: 'Tienda / Retail',
          enabled: false,
          comingSoon: true,
          availableTemplates: [],
        },
        {
          ...DEFAULT_RESTAURANT_VERTICAL_PROFILE,
          code: 'GYM',
          displayName: 'Gimnasio / Fitness',
          enabled: false,
          comingSoon: true,
          availableTemplates: [],
        },
      ])),
      checkSlugAvailability: vi.fn().mockReturnValue(of({ available: true })),
      checkAvailability: vi.fn().mockReturnValue(of({ available: true })),
      registerOnboarding: vi.fn().mockReturnValue(of(mockOnboardingResult)),
    };

    authServiceSpy = {
      establishSessionFromOnboarding: vi.fn(),
    };

    branchContextSpy = {
      loadBranches: vi.fn().mockReturnValue(of([])),
    };

    verticalProfileSpy = {
      loadProfile: vi.fn().mockReturnValue(of(DEFAULT_RESTAURANT_VERTICAL_PROFILE)),
    };

    await TestBed.configureTestingModule({
      imports: [OnboardingComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        ThemeService,
        OnboardingTourService,
        { provide: OnboardingService, useValue: onboardingServiceSpy },
        { provide: AuthService, useValue: authServiceSpy },
        { provide: BranchContextService, useValue: branchContextSpy },
        { provide: VerticalProfileService, useValue: verticalProfileSpy },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(OnboardingComponent);
    component = fixture.componentInstance;
    tourService = TestBed.inject(OnboardingTourService);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fixture.detectChanges();
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('debe inicializarse en el Paso 1 con slug no editable por defecto y ayuda "¿Qué es esto?"', () => {
    expect(component).toBeTruthy();
    expect(component.currentStep()).toBe(1);
    expect(component.isEditingSlug()).toBe(false);
    expect(component.selectedVerticalCode()).toBe('RESTAURANT');
    expect(component.selectedTemplate()).toBe('FAST_FOOD');

    expect(fixture.nativeElement.querySelector('[data-testid="slug-display-label"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="slug-input"]')).toBeFalsy();

    // Toggle "¿Qué es esto?"
    const helpBtn = fixture.nativeElement.querySelector('[data-testid="slug-help-toggle-btn"]') as HTMLButtonElement;
    helpBtn.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="slug-tooltip-content"]')?.textContent).toContain('Empresa y Sucursales');

    // Toggle "Modificar" slug
    const editBtn = fixture.nativeElement.querySelector('[data-testid="toggle-slug-edit-btn"]') as HTMLButtonElement;
    editBtn.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="slug-input"]')).toBeTruthy();
  });

  it('debe inferir automáticamente el slug desde legalName y permitir aplicar sugerido si está ocupado', () => {
    component.step1Form.controls.legalName.setValue('Pizzería Bella Nápoli');
    expect(component.step1Form.controls.slug.value).toBe('pizzeria-bella-napoli');

    component.slugAvailable.set(false);
    component.suggestedSlug.set('bella-napoli-2');
    fixture.detectChanges();

    const applyBtn = fixture.nativeElement.querySelector('[data-testid="apply-suggested-slug-btn"]') as HTMLButtonElement;
    expect(applyBtn).toBeTruthy();
    applyBtn.click();
    fixture.detectChanges();

    expect(component.step1Form.controls.slug.value).toBe('bella-napoli-2');
    expect(component.slugAvailable()).toBe(true);
    expect(component.suggestedSlug()).toBeNull();
  });

  it('debe desplegar confirmación inline de contraseña y rechazar si no coinciden', () => {
    component.step1Form.setValue({
      legalName: 'Pizzería Bella Napoli',
      slug: 'bella-napoli',
      username: 'carlos',
      password: 'password123',
    });
    component.slugAvailable.set(true);

    component.requestStep1Advance();
    fixture.detectChanges();

    expect(component.isConfirmingPasswordInline()).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="confirm-password-inline-section"].is-open')).toBeTruthy();

    component.confirmPasswordControl.setValue('otraClave');
    component.confirmPasswordAndAdvance();
    fixture.detectChanges();

    expect(component.passwordMismatchError()).toBe(true);
    expect(component.currentStep()).toBe(1);
    expect(fixture.nativeElement.querySelector('[data-testid="password-mismatch-error"]')?.textContent).toContain('Las contraseñas no coinciden.');
  });

  it('debe completar los 3 pasos (rubro, plantilla sin checkbox redundante, resumen inline, carga y bienvenida -> /pos)', () => {
    component.step1Form.setValue({
      legalName: 'Pizzería Bella Napoli',
      slug: 'bella-napoli',
      username: 'carlos',
      password: 'password123',
    });
    component.slugAvailable.set(true);

    // Paso 1 -> Confirmación inline contraseña -> Paso 2
    component.requestStep1Advance();
    component.confirmPasswordControl.setValue('password123');
    component.requestStep1Advance();
    fixture.detectChanges();
    expect(component.currentStep()).toBe(2);

    // Paso 2: verificar tarjetas RETAIL y GYM deshabilitadas (Próximamente)
    const retailCard = fixture.nativeElement.querySelector('[data-testid="vertical-card-RETAIL"]') as HTMLButtonElement;
    const gymCard = fixture.nativeElement.querySelector('[data-testid="vertical-card-GYM"]') as HTMLButtonElement;
    expect(retailCard.disabled).toBe(true);
    expect(gymCard.disabled).toBe(true);

    component.nextStep();
    fixture.detectChanges();
    expect(component.currentStep()).toBe(3);

    // Paso 3: elegir TRADITIONAL y abrir confirmación inline (sin paso 4 ni modal flotante)
    component.selectTemplate('TRADITIONAL');
    component.openSummaryInline();
    fixture.detectChanges();
    expect(component.isConfirmingSummaryInline()).toBe(true);
    expect(fixture.nativeElement.querySelector('[data-testid="onboarding-summary-inline"]')).toBeTruthy();

    // Confirmar alta
    const tourSpy = vi.spyOn(tourService, 'startTour');
    component.confirmAndSubmitOnboarding();
    fixture.detectChanges();

    expect(onboardingServiceSpy.registerOnboarding).toHaveBeenCalledWith(
      expect.objectContaining({
        company: {
          legalName: 'Pizzería Bella Napoli',
          slug: 'bella-napoli',
        },
        businessVertical: 'RESTAURANT',
        businessTemplate: 'TRADITIONAL',
        includeDemoCatalog: true,
        adminUser: {
          username: 'carlos',
          password: 'password123',
        },
      })
    );

    expect(authServiceSpy.establishSessionFromOnboarding).toHaveBeenCalledWith(mockOnboardingResult);
    expect(branchContextSpy.loadBranches).toHaveBeenCalledWith('branch-new-1');
    expect(verticalProfileSpy.loadProfile).toHaveBeenCalled();

    const boundRaw = localStorage.getItem(BOUND_TENANT_STORAGE_KEY);
    expect(JSON.parse(boundRaw!)).toEqual({
      slug: 'bella-napoli',
      commercialName: 'Pizzería Bella Napoli',
      logoUrl: null,
    });

    // Pantalla de bienvenida
    expect(component.provisioningStage()).toBe('welcome');
    expect(fixture.nativeElement.querySelector('[data-testid="onboarding-welcome-screen"]')).toBeTruthy();

    const continueBtn = fixture.nativeElement.querySelector('[data-testid="onboarding-continue-pos-btn"]') as HTMLButtonElement;
    continueBtn.click();
    expect(tourSpy).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/pos']);
  });

  it('debe enviar includeDemoCatalog=false cuando se selecciona plantilla EMPTY', () => {
    component.step1Form.setValue({
      legalName: 'Restaurante Blanco',
      slug: 'restaurante-blanco',
      username: 'carlos',
      password: 'password123',
    });
    component.selectTemplate('EMPTY');
    component.confirmAndSubmitOnboarding();

    expect(onboardingServiceSpy.registerOnboarding).toHaveBeenCalledWith(
      expect.objectContaining({
        businessTemplate: 'EMPTY',
        includeDemoCatalog: false,
      })
    );
  });

  it('debe mostrar alerta de error RFC 7807 si falla registerOnboarding', () => {
    const errorResponse = new HttpErrorResponse({
      status: 409,
      statusText: 'Conflict',
      error: {
        title: 'Slug Conflict',
        detail: 'El identificador bella-napoli ya se encuentra registrado.',
      },
    });
    onboardingServiceSpy.registerOnboarding.mockReturnValue(throwError(() => errorResponse));

    component.step1Form.setValue({
      legalName: 'Pizzería Bella Napoli',
      slug: 'bella-napoli',
      username: 'carlos',
      password: 'password123',
    });

    component.confirmAndSubmitOnboarding();
    fixture.detectChanges();

    expect(component.isSubmitting()).toBe(false);
    expect(component.provisioningStage()).toBe('idle');
    expect(component.errorMessage()).toBe('El identificador bella-napoli ya se encuentra registrado.');
  });

  it('debe permitir elegir paleta y modo en vivo en Paso 3, mostrar Tema Visual y marca de agua en Paso 4 y enviar defaultTheme', () => {
    component.step1Form.setValue({
      legalName: 'Estudio Azul',
      slug: 'estudio-azul',
      username: 'admin',
      password: 'password123',
    });
    component.currentStep.set(3);
    fixture.detectChanges();

    const oceanBtn = fixture.nativeElement.querySelector('[data-testid="onboarding-palette-ocean"]') as HTMLButtonElement;
    const darkBtn = fixture.nativeElement.querySelector('[data-testid="onboarding-mode-dark"]') as HTMLButtonElement;
    expect(oceanBtn).toBeTruthy();
    expect(darkBtn).toBeTruthy();

    oceanBtn.click();
    darkBtn.click();
    fixture.detectChanges();

    expect(component.themeService.activeThemeId()).toBe('ocean-dark');

    component.openSummaryInline();
    fixture.detectChanges();

    const summaryTheme = fixture.nativeElement.querySelector('[data-testid="summary-theme"]') as HTMLElement;
    const watermark = fixture.nativeElement.querySelector('[data-testid="confirm-bg-illustration"]') as HTMLElement;
    expect(summaryTheme.textContent?.trim()).toBe('Océano Oscuro');
    expect(watermark).toBeTruthy();

    component.confirmAndSubmitOnboarding();
    expect(onboardingServiceSpy.registerOnboarding).toHaveBeenCalledWith(
      expect.objectContaining({
        defaultTheme: 'ocean-dark',
      })
    );
  });

  it('BUG-906: AuthShell debe referenciar auth-hero-bg.jpg con query de versión para invalidar caché de navegador', () => {
    const html = fixture.nativeElement.innerHTML as string;
    expect(html).toContain('/assets/auth-hero-bg.jpg?v=2');
  });
});
