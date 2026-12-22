import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { HttpErrorResponse } from '@angular/common/http';
import { LoginComponent } from './login.component';
import { AuthService } from '../../../core/services/auth.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { AppVersionService } from '../../../core/services/app-version.service';
import { ThemeService } from '../../../core/services/theme.service';
import {
  DEFAULT_RESTAURANT_VERTICAL_PROFILE,
  VerticalProfileService,
} from '../../../core/services/vertical-profile.service';
import { LoginResponse, UserDto } from '../../../core/models/auth.models';
import { BOUND_TENANT_STORAGE_KEY } from '../tenant-binding.service';

describe('LoginComponent', () => {
  let component: LoginComponent;
  let fixture: ComponentFixture<LoginComponent>;
  let authServiceSpy: {
    login: ReturnType<typeof vi.fn>;
    currentUser: ReturnType<typeof signal<UserDto | null>>;
    hasPermission: (p: string) => boolean;
    hasPrivilege: (p: string[]) => boolean;
    hasRole: (r: string) => boolean;
  };
  let branchContextServiceSpy: { loadBranches: ReturnType<typeof vi.fn> };
  let verticalProfileServiceSpy: {
    loadProfile: ReturnType<typeof vi.fn>;
    profile: ReturnType<typeof signal>;
    verticalCode: () => string;
  };
  let router: Router;
  let httpMock: HttpTestingController;
  let queryParamSubject: BehaviorSubject<ReturnType<typeof convertToParamMap>>;

  const mockAdminUser: UserDto = {
    id: 'user-uuid-1',
    username: 'admin',
    email: 'admin@restaurant.com',
    role: 'ADMIN_TENANT',
    tenantId: 'tenant-uuid-1',
    branchId: 'branch-uuid-1',
  };

  const mockCashierUser: UserDto = {
    id: 'user-uuid-2',
    username: 'cajero1',
    email: null,
    role: 'CASHIER',
    tenantId: 'tenant-uuid-1',
    branchId: 'branch-uuid-1',
    permissions: ['pos:access'],
  };

  const mockLoginResponse: LoginResponse = {
    token: 'fake-jwt-token',
    tokenType: 'Bearer',
    user: mockAdminUser,
  };

  beforeEach(async () => {
    localStorage.clear();
    queryParamSubject = new BehaviorSubject(convertToParamMap({}));
    const currentUserSignal = signal<UserDto | null>(null);
    authServiceSpy = {
      login: vi.fn(),
      currentUser: currentUserSignal,
      hasPermission: (perm: string) => {
        const u = currentUserSignal();
        if (!u) return false;
        if (u.role === 'ADMIN_TENANT' || u.role === 'SUPERADMIN') return true;
        return u.permissions?.includes(perm) ?? false;
      },
      hasPrivilege: (privs: string[]) => privs.some((p) => authServiceSpy.hasPermission(p)),
      hasRole: (role: string) => currentUserSignal()?.role === role,
    };
    branchContextServiceSpy = {
      loadBranches: vi.fn().mockReturnValue(of([])),
    };
    const profileSignal = signal(DEFAULT_RESTAURANT_VERTICAL_PROFILE);
    verticalProfileServiceSpy = {
      loadProfile: vi.fn().mockReturnValue(of(DEFAULT_RESTAURANT_VERTICAL_PROFILE)),
      profile: profileSignal,
      verticalCode: () => profileSignal().code,
    };

    await TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        ThemeService,
        {
          provide: ActivatedRoute,
          useValue: {
            queryParamMap: queryParamSubject.asObservable(),
            get snapshot() {
              return { queryParamMap: queryParamSubject.value };
            },
          },
        },
        { provide: AuthService, useValue: authServiceSpy },
        { provide: BranchContextService, useValue: branchContextServiceSpy },
        { provide: AppVersionService, useValue: { label: () => '', ensureLoaded: vi.fn() } },
        { provide: VerticalProfileService, useValue: verticalProfileServiceSpy },
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(LoginComponent);
    component = fixture.componentInstance;
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('debe crearse e inicializarse correctamente con el formulario configurado', () => {
    expect(component).toBeTruthy();
    expect(component.loginForm.valid).toBe(false);
    expect(component.loginForm.get('tenantIdentifier')?.value).toBe('demo-restaurant');
    expect(component.loginForm.get('login')?.value).toBe('');
    expect(component.loginForm.get('password')?.value).toBe('');
    expect(component.isLoading()).toBe(false);
    expect(component.errorMessage()).toBeNull();
  });

  it('debe validar que los campos login y password sean obligatorios', () => {
    const loginCtrl = component.loginForm.controls.login;
    const passCtrl = component.loginForm.controls.password;

    expect(loginCtrl.valid).toBe(false);
    expect(loginCtrl.errors?.['required']).toBe(true);

    loginCtrl.setValue('ad');
    expect(loginCtrl.valid).toBe(false);
    expect(loginCtrl.errors?.['minlength']).toBeTruthy();

    loginCtrl.setValue('admin');
    expect(loginCtrl.valid).toBe(true);

    expect(passCtrl.valid).toBe(false);
    expect(passCtrl.errors?.['required']).toBe(true);

    passCtrl.setValue('123');
    expect(passCtrl.valid).toBe(false);
    expect(passCtrl.errors?.['minlength']).toBeTruthy();

    passCtrl.setValue('admin123');
    expect(passCtrl.valid).toBe(true);

    expect(component.loginForm.valid).toBe(true);
  });

  it('debe deshabilitar el botón de submit si el formulario es inválido', () => {
    const submitBtn = fixture.nativeElement.querySelector('[data-testid="login-submit-btn"]') as HTMLButtonElement;
    expect(submitBtn.disabled).toBe(true);

    component.loginForm.setValue({
      tenantIdentifier: 'demo-restaurant',
      login: 'admin',
      password: 'admin123',
    });
    fixture.detectChanges();

    expect(submitBtn.disabled).toBe(false);
  });

  it('debe conmutar la visibilidad de la contraseña', () => {
    expect(component.showPassword()).toBe(false);
    component.togglePasswordVisibility();
    expect(component.showPassword()).toBe(true);
    component.togglePasswordVisibility();
    expect(component.showPassword()).toBe(false);
  });

  it('debe cargar credenciales al pulsar el botón Demo Admin', () => {
    const demoAdminBtn = fixture.nativeElement.querySelector('[data-testid="demo-admin-btn"]') as HTMLButtonElement;
    demoAdminBtn.click();
    fixture.detectChanges();

    expect(component.loginForm.value).toEqual({
      tenantIdentifier: 'demo-restaurant',
      login: 'admin',
      password: 'admin123',
    });
    expect(component.loginForm.valid).toBe(true);
  });

  it('debe cargar credenciales al pulsar el botón Demo Cajero', () => {
    const demoCashierBtn = fixture.nativeElement.querySelector('[data-testid="demo-cashier-btn"]') as HTMLButtonElement;
    demoCashierBtn.click();
    fixture.detectChanges();

    expect(component.loginForm.value).toEqual({
      tenantIdentifier: 'demo-restaurant',
      login: 'cajero1',
      password: 'cajero123',
    });
    expect(component.loginForm.valid).toBe(true);
  });

  it('debe cargar credenciales al pulsar los botones de Burger Station y Bella Italia', () => {
    const burgerAdminBtn = fixture.nativeElement.querySelector('[data-testid="demo-burger-admin-btn"]') as HTMLButtonElement;
    burgerAdminBtn.click();
    fixture.detectChanges();

    expect(component.loginForm.value).toEqual({
      tenantIdentifier: 'burger-station',
      login: 'admin_burger',
      password: 'burger123',
    });
    expect(component.loginForm.valid).toBe(true);

    const italiaCashierBtn = fixture.nativeElement.querySelector('[data-testid="demo-italia-cashier-btn"]') as HTMLButtonElement;
    italiaCashierBtn.click();
    fixture.detectChanges();

    expect(component.loginForm.value).toEqual({
      tenantIdentifier: 'bella-italia',
      login: 'cajero_italia',
      password: 'italia123',
    });
    expect(component.loginForm.valid).toBe(true);
  });

  it('debe invocar authService.login, cargar sucursales + perfil y redirigir a /apps si tiene múltiples aplicaciones (ADMIN_TENANT)', () => {
    authServiceSpy.currentUser.set(mockAdminUser);
    authServiceSpy.login.mockReturnValue(of(mockLoginResponse));

    component.fillDemoAdmin();
    component.onSubmit();

    expect(authServiceSpy.login).toHaveBeenCalledWith('admin', 'admin123', 'demo-restaurant');
    expect(branchContextServiceSpy.loadBranches).toHaveBeenCalled();
    expect(verticalProfileServiceSpy.loadProfile).toHaveBeenCalled();
    expect(component.isLoading()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/apps']);

    // Debe persistir el slug en localStorage tras login manual sin vinculación previa (PB-083)
    const bound = JSON.parse(localStorage.getItem(BOUND_TENANT_STORAGE_KEY) || '{}');
    expect(bound.slug).toBe('demo-restaurant');
  });

  it('debe redirigir directo a /pos si es CASHIER con una sola aplicación autorizada (pos:access)', () => {
    authServiceSpy.currentUser.set(mockCashierUser);
    authServiceSpy.login.mockReturnValue(of({
      token: 'fake-cashier-token',
      tokenType: 'Bearer',
      user: mockCashierUser,
    }));

    component.fillDemoCashier();
    component.onSubmit();

    expect(authServiceSpy.login).toHaveBeenCalledWith('cajero1', 'cajero123', 'demo-restaurant');
    expect(branchContextServiceSpy.loadBranches).toHaveBeenCalled();
    expect(verticalProfileServiceSpy.loadProfile).toHaveBeenCalled();
    expect(component.isLoading()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/pos']);
  });

  it('debe redirigir a /apps si es CASHIER con 2 o más aplicaciones (ej. POS + Control de Caja)', () => {
    const multiCashier: UserDto = {
      ...mockCashierUser,
      permissions: ['pos:access', 'finance:shifts'],
    };
    authServiceSpy.currentUser.set(multiCashier);
    authServiceSpy.login.mockReturnValue(of({
      token: 'fake-cashier-token',
      tokenType: 'Bearer',
      user: multiCashier,
    }));

    component.fillDemoCashier();
    component.onSubmit();

    expect(router.navigate).toHaveBeenCalledWith(['/apps']);
  });

  it('debe mostrar mensaje amigable cuando las credenciales son incorrectas (401)', () => {
    const errorResponse = new HttpErrorResponse({
      status: 401,
      statusText: 'Unauthorized',
      error: { message: 'Bad credentials' },
    });
    authServiceSpy.login.mockReturnValue(throwError(() => errorResponse));

    component.fillDemoAdmin();
    component.onSubmit();
    fixture.detectChanges();

    expect(component.isLoading()).toBe(false);
    expect(component.errorMessage()).toBeTruthy();

    const alert = fixture.nativeElement.querySelector('[role="alert"]');
    expect(alert).toBeTruthy();
  });

  it('debe mostrar el detalle de RFC 7807 ProblemDetail si el backend lo retorna', () => {
    const problemDetailResponse = new HttpErrorResponse({
      status: 401,
      statusText: 'Unauthorized',
      error: {
        type: 'about:blank',
        title: 'Authentication Failure',
        status: 401,
        detail: 'Credenciales inválidas para el usuario especificado',
      },
    });
    authServiceSpy.login.mockReturnValue(throwError(() => problemDetailResponse));

    component.fillDemoAdmin();
    component.onSubmit();
    fixture.detectChanges();

    expect(component.errorMessage()).toBe('Credenciales inválidas para el usuario especificado');
  });

  it('debe permitir cerrar la alerta de error con clearError', () => {
    component.errorMessage.set('Error de prueba');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeTruthy();

    component.clearError();
    fixture.detectChanges();

    expect(component.errorMessage()).toBeNull();
    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeFalsy();
  });

  it('debe alternar el tema al pulsar el botón de cambio de tema', () => {
    const themeService = TestBed.inject(ThemeService);
    const toggleSpy = vi.spyOn(themeService, 'toggleTheme');

    const themeBtn = fixture.nativeElement.querySelector('[data-testid="theme-toggle-btn"]') as HTMLButtonElement;
    expect(themeBtn).toBeTruthy();

    themeBtn.click();
    expect(toggleSpy).toHaveBeenCalled();
  });

  it('debe ocultar los atajos demo cuando showDemoShortcuts es false (entorno no-dev)', () => {
    expect(fixture.nativeElement.querySelector('[data-testid="demo-shortcuts-section"]')).toBeTruthy();

    component.showDemoShortcuts.set(false);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="demo-shortcuts-section"]')).toBeFalsy();
  });

  describe('Acceso Transparente sin tenant_slug (TASK-707 / PB-082)', () => {
    it('debe ocultar tenantIdentifier, mostrar nombre y logo si existe tecton_bound_tenant en localStorage y enviar slug en login', () => {
      localStorage.setItem(
        BOUND_TENANT_STORAGE_KEY,
        JSON.stringify({
          slug: 'pizzeria-napoli',
          commercialName: 'Pizzería Napoli',
          logoUrl: 'https://cdn.example.com/napoli.png',
        })
      );

      const boundFixture = TestBed.createComponent(LoginComponent);
      const boundComponent = boundFixture.componentInstance;
      boundFixture.detectChanges();

      expect(boundComponent.boundTenant()?.slug).toBe('pizzeria-napoli');
      expect(boundComponent.loginForm.controls.tenantIdentifier.value).toBe('pizzeria-napoli');
      expect(boundFixture.nativeElement.querySelector('#tenant-input')).toBeFalsy();

      const banner = boundFixture.nativeElement.querySelector('[data-testid="bound-tenant-banner"]');
      const nameEl = boundFixture.nativeElement.querySelector('[data-testid="bound-tenant-name"]');
      const logoEl = boundFixture.nativeElement.querySelector('[data-testid="bound-tenant-logo"]') as HTMLImageElement;
      expect(banner).toBeTruthy();
      expect(nameEl?.textContent).toContain('Pizzería Napoli');
      expect(logoEl?.getAttribute('src')).toBe('https://cdn.example.com/napoli.png');

      // Login solo ingresando usuario y contraseña (retrocompatible con slug en payload)
      authServiceSpy.login.mockReturnValue(of(mockLoginResponse));
      boundComponent.loginForm.patchValue({
        login: 'cajero1',
        password: 'password123',
      });
      boundComponent.onSubmit();

      expect(authServiceSpy.login).toHaveBeenCalledWith('cajero1', 'password123', 'pizzeria-napoli');
    });

    it('debe limpiar tecton_bound_tenant y volver a mostrar tenantIdentifier manual al hacer clic en "Cambiar de empresa"', () => {
      localStorage.setItem(
        BOUND_TENANT_STORAGE_KEY,
        JSON.stringify({
          slug: 'pizzeria-napoli',
          commercialName: 'Pizzería Napoli',
          logoUrl: null,
        })
      );

      const boundFixture = TestBed.createComponent(LoginComponent);
      const boundComponent = boundFixture.componentInstance;
      boundFixture.detectChanges();

      expect(boundFixture.nativeElement.querySelector('#tenant-input')).toBeFalsy();

      const changeBtn = boundFixture.nativeElement.querySelector('[data-testid="change-tenant-btn"]') as HTMLButtonElement;
      expect(changeBtn).toBeTruthy();
      changeBtn.click();
      boundFixture.detectChanges();

      expect(localStorage.getItem(BOUND_TENANT_STORAGE_KEY)).toBeNull();
      expect(boundComponent.boundTenant()).toBeNull();
      expect(boundComponent.loginForm.controls.tenantIdentifier.value).toBe('');
      expect(boundFixture.nativeElement.querySelector('#tenant-input')).toBeTruthy();
      expect(boundFixture.nativeElement.querySelector('[data-testid="demo-shortcuts-section"]')).toBeTruthy();

      // Verificar login manual retrocompatible ingresando NIT/slug manualmente
      authServiceSpy.login.mockReturnValue(of(mockLoginResponse));
      boundComponent.loginForm.setValue({
        tenantIdentifier: '12345678',
        login: 'admin',
        password: 'admin123',
      });
      boundComponent.onSubmit();

      expect(authServiceSpy.login).toHaveBeenCalledWith('admin', 'admin123', '12345678');
    });

    it('debe resolver y vincular empresa automáticamente mediante query param ?empresa=<slug>', () => {
      queryParamSubject.next(convertToParamMap({ empresa: 'bella-italia' }));

      const req = httpMock.expectOne('/api/v1/public/tenants/bella-italia');
      expect(req.request.method).toBe('GET');
      req.flush({
        slug: 'bella-italia',
        commercialName: 'Bella Italia Pizzería',
        logoUrl: null,
        active: true,
      });

      fixture.detectChanges();

      expect(component.boundTenant()?.slug).toBe('bella-italia');
      expect(component.loginForm.controls.tenantIdentifier.value).toBe('bella-italia');
      expect(fixture.nativeElement.querySelector('#tenant-input')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="bound-tenant-name"]')?.textContent).toContain(
        'Bella Italia Pizzería'
      );

      const stored = JSON.parse(localStorage.getItem(BOUND_TENANT_STORAGE_KEY) || '{}');
      expect(stored.slug).toBe('bella-italia');
      expect(stored.commercialName).toBe('Bella Italia Pizzería');
    });
  });
});
