import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { ForgotPasswordComponent } from './forgot-password.component';
import { AuthService } from '../../../core/services/auth.service';
import { ThemeService } from '../../../core/services/theme.service';
import { BOUND_TENANT_STORAGE_KEY } from '../tenant-binding.service';

describe('ForgotPasswordComponent', () => {
  let component: ForgotPasswordComponent;
  let fixture: ComponentFixture<ForgotPasswordComponent>;
  let authServiceSpy: {
    requestPasswordReset: ReturnType<typeof vi.fn>;
  };
  let queryParamSubject: BehaviorSubject<ReturnType<typeof convertToParamMap>>;

  beforeEach(async () => {
    localStorage.clear();
    queryParamSubject = new BehaviorSubject(convertToParamMap({}));
    authServiceSpy = {
      requestPasswordReset: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [ForgotPasswordComponent],
      providers: [
        provideRouter([]),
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
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ForgotPasswordComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('debe prellenar tenantIdentifier desde query param empresa o localStorage', () => {
    queryParamSubject.next(convertToParamMap({ empresa: 'bistro-central' }));
    fixture.detectChanges();
    expect(component.form.controls.tenantIdentifier.value).toBe('bistro-central');

    queryParamSubject.next(convertToParamMap({}));
    localStorage.setItem(
      BOUND_TENANT_STORAGE_KEY,
      JSON.stringify({ slug: 'cafe-sur', commercialName: 'Café Sur' })
    );
    const secondFixture = TestBed.createComponent(ForgotPasswordComponent);
    secondFixture.detectChanges();
    expect(secondFixture.componentInstance.form.controls.tenantIdentifier.value).toBe('cafe-sur');
  });

  it('debe validar correo electrónico requerido y formato válido antes de enviar', () => {
    component.form.patchValue({ email: 'correo-invalido' });
    component.onSubmit();

    expect(component.form.invalid).toBe(true);
    expect(authServiceSpy.requestPasswordReset).not.toHaveBeenCalled();
  });

  it('debe enviar solicitud y mostrar confirmación genérica con estado submitted=true', () => {
    authServiceSpy.requestPasswordReset.mockReturnValue(
      of({
        message: 'Si el correo ingresado está asociado a una cuenta activa, recibirás instrucciones.',
      })
    );

    component.form.patchValue({
      email: 'ana@tecton.work',
      tenantIdentifier: 'bistro-central',
    });
    component.onSubmit();
    fixture.detectChanges();

    expect(authServiceSpy.requestPasswordReset).toHaveBeenCalledWith(
      'ana@tecton.work',
      'bistro-central'
    );
    expect(component.submitted()).toBe(true);
    expect(component.submittedMessage()).toContain('recibirás instrucciones');
    const successEl = fixture.nativeElement.querySelector('[data-testid="forgot-success-state"]');
    expect(successEl).toBeTruthy();
  });

  it('debe mostrar mensaje amigable cuando ocurre error HTTP 429 o error del servidor', () => {
    authServiceSpy.requestPasswordReset.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 429,
            error: { detail: 'Demasiados intentos. Espera unos minutos.' },
          })
      )
    );

    component.form.patchValue({ email: 'ana@tecton.work' });
    component.onSubmit();
    fixture.detectChanges();

    expect(component.submitted()).toBe(false);
    expect(component.errorMessage()).toBe('Demasiados intentos. Espera unos minutos.');
  });
});
