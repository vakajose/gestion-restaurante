import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { ResetPasswordComponent } from './reset-password.component';
import { AuthService } from '../../../core/services/auth.service';
import { ThemeService } from '../../../core/services/theme.service';

describe('ResetPasswordComponent', () => {
  let component: ResetPasswordComponent;
  let fixture: ComponentFixture<ResetPasswordComponent>;
  let authServiceSpy: {
    confirmPasswordReset: ReturnType<typeof vi.fn>;
  };
  let queryParamSubject: BehaviorSubject<ReturnType<typeof convertToParamMap>>;

  beforeEach(async () => {
    queryParamSubject = new BehaviorSubject(convertToParamMap({ token: 'valid-reset-token-123' }));
    authServiceSpy = {
      confirmPasswordReset: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [ResetPasswordComponent],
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

    fixture = TestBed.createComponent(ResetPasswordComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe mostrar estado de enlace inválido cuando falta query param token', () => {
    queryParamSubject.next(convertToParamMap({}));
    fixture.detectChanges();

    expect(component.token()).toBe('');
    const missingEl = fixture.nativeElement.querySelector('[data-testid="missing-token-state"]');
    expect(missingEl).toBeTruthy();
  });

  it('debe exigir coincidencia exacta entre newPassword y confirmPassword y mínimo 8 caracteres', () => {
    component.form.patchValue({
      newPassword: 'short',
      confirmPassword: 'short',
    });
    expect(component.form.controls.newPassword.hasError('minlength')).toBe(true);

    component.form.patchValue({
      newPassword: 'ValidPassword1!',
      confirmPassword: 'DifferentPassword1!',
    });
    expect(component.form.hasError('passwordMismatch')).toBe(true);

    component.onSubmit();
    expect(authServiceSpy.confirmPasswordReset).not.toHaveBeenCalled();
  });

  it('debe confirmar restablecimiento exitoso y exponer acceso a login con tenantSlug', () => {
    authServiceSpy.confirmPasswordReset.mockReturnValue(
      of({
        message: 'Tu contraseña ha sido actualizada exitosamente.',
        tenantSlug: 'bistro-central',
      })
    );

    component.form.patchValue({
      newPassword: 'NewSecurePassword2026!',
      confirmPassword: 'NewSecurePassword2026!',
    });
    component.onSubmit();
    fixture.detectChanges();

    expect(authServiceSpy.confirmPasswordReset).toHaveBeenCalledWith(
      'valid-reset-token-123',
      'NewSecurePassword2026!'
    );
    expect(component.completed()).toBe(true);
    expect(component.tenantSlug()).toBe('bistro-central');
    expect(
      fixture.nativeElement.querySelector('[data-testid="reset-success-state"]')
    ).toBeTruthy();
  });

  it('debe mostrar error y opción para solicitar nuevo enlace cuando el token expiró o ya fue usado', () => {
    authServiceSpy.confirmPasswordReset.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: { detail: 'El enlace de recuperación es inválido o ha expirado.' },
          })
      )
    );

    component.form.patchValue({
      newPassword: 'NewSecurePassword2026!',
      confirmPassword: 'NewSecurePassword2026!',
    });
    component.onSubmit();
    fixture.detectChanges();

    expect(component.completed()).toBe(false);
    expect(component.errorMessage()).toBe('El enlace de recuperación es inválido o ha expirado.');
    expect(
      fixture.nativeElement.querySelector('[data-testid="request-new-link"]')
    ).toBeTruthy();
  });
});
