import { Injectable, Injector, signal, computed, inject, PLATFORM_ID, OnDestroy } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import {
  ActiveSessionDto,
  ConfirmPasswordResetRequest,
  ConfirmPasswordResetResponse,
  ForgotPasswordRequest,
  ForgotPasswordResponse,
  LoginRequest,
  LoginResponse,
  RefreshResponse,
  UserDto,
} from '../models/auth.models';
import { OnboardingResultDto } from '../models/company.models';
import { appDb } from '../db/app.database';
import { ConfigurationService } from './configuration.service';
import { IdleTimerService } from './idle-timer.service';

export const AUTH_TOKEN_KEY = 'auth_token';
export const AUTH_REFRESH_TOKEN_KEY = 'auth_refresh_token';
export const AUTH_USER_KEY = 'auth_user';
export const AUTH_OFFLINE_SESSION_KEY = 'auth_offline_session';

const DEFAULT_KEEPALIVE_INTERVAL_MS = 675_000; // ~75% de 900s (15 min)
const MIN_KEEPALIVE_INTERVAL_MS = 60_000;

@Injectable({
  providedIn: 'root',
})
export class AuthService implements OnDestroy {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router, { optional: true });
  private readonly platformId = inject(PLATFORM_ID);
  private readonly injector = inject(Injector);

  /**
   * Access Token almacenado exclusivamente en memoria RAM (TASK-903 / PB-087).
   * Refresh Token gestionado vía cookie HttpOnly por el backend.
   */
  readonly token = signal<string | null>(null);
  readonly refreshTokenValue = signal<string | null>(null);
  readonly currentUser = signal<UserDto | null>(null);
  readonly isAuthenticated = computed(() => !!this.currentUser());
  readonly kioskKeepAliveActive = signal<boolean>(false);

  private kioskKeepAliveTimerId: ReturnType<typeof setInterval> | null = null;
  private readonly boundOnlineHandler = (): void => this.attemptSilentRecoveryOnOnline();
  private onlineListenerRegistered = false;

  constructor() {
    this.restoreSession();
    this.registerOnlineRecoveryListener();
  }

  /**
   * Autenticación adaptativa y calificada por tenant:
   * envía petición POST a /api/v1/auth/login con cookie HttpOnly de Refresh Token.
   */
  login(login: string, password: string, tenantIdentifier?: string): Observable<LoginResponse> {
    const request: LoginRequest = {
      login,
      password,
    };
    if (tenantIdentifier && tenantIdentifier.trim().length > 0) {
      request.tenantIdentifier = tenantIdentifier.trim();
    }
    return this.http
      .post<LoginResponse>('/api/v1/auth/login', request, {
        withCredentials: true,
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
      })
      .pipe(
        tap((response) => {
          this.setSession(response);
        })
      );
  }

  /**
   * Establece la sesión inmediatamente tras completar el asistente de onboarding
   */
  establishSessionFromOnboarding(result: OnboardingResultDto): void {
    const tokenValue = result.accessToken || result.token;
    this.setSession({
      token: tokenValue,
      refreshToken: null,
      tokenType: 'Bearer',
      user: result.user,
    });
  }

  /**
   * Renovación silenciosa de tokens usando cookie HttpOnly (TASK-903 / ADR-0011)
   */
  refreshToken(): Observable<RefreshResponse> {
    return this.http
      .post<RefreshResponse>(
        '/api/v1/auth/refresh',
        {},
        {
          withCredentials: true,
          headers: { 'X-Requested-With': 'XMLHttpRequest' },
        }
      )
      .pipe(
        tap((response) => {
          const newAccess = response.accessToken || response.token;
          if (newAccess) {
            this.token.set(newAccess);
          }
          if (this.isBrowser()) {
            this.purgeLegacyTokenStorage();
          }
          if (this.kioskKeepAliveActive()) {
            this.scheduleKioskKeepAlive(response.expiresInSeconds);
          }
        })
      );
  }

  /**
   * Obtiene las sesiones activas del usuario actual
   */
  getActiveSessions(): Observable<ActiveSessionDto[]> {
    return this.http.get<ActiveSessionDto[]>('/api/v1/auth/sessions', {
      withCredentials: true,
    });
  }

  /**
   * Revoca una sesión activa específica del usuario actual
   */
  revokeSession(sessionId: string): Observable<void> {
    return this.http.delete<void>(`/api/v1/auth/sessions/${sessionId}`, {
      withCredentials: true,
    });
  }

  /**
   * Revoca todas las sesiones activas del usuario actual
   */
  revokeAllSessions(): Observable<void> {
    return this.http.post<void>(
      '/api/v1/auth/revoke-all',
      {},
      {
        withCredentials: true,
        headers: { 'X-Requested-With': 'XMLHttpRequest' },
      }
    );
  }

  /**
   * Solicita un enlace temporal de recuperación de contraseña por correo electrónico.
   */
  requestPasswordReset(email: string, tenantIdentifier?: string): Observable<ForgotPasswordResponse> {
    const payload: ForgotPasswordRequest = { email: email.trim() };
    if (tenantIdentifier && tenantIdentifier.trim().length > 0) {
      payload.tenantIdentifier = tenantIdentifier.trim();
    }
    return this.http.post<ForgotPasswordResponse>('/api/v1/auth/forgot-password', payload, {
      withCredentials: true,
      headers: {
        'X-Requested-With': 'XMLHttpRequest',
        'X-Skip-Error-Toast': 'true',
      },
    });
  }

  /**
   * Confirma el restablecimiento de contraseña utilizando el token temporal enviado por correo.
   */
  confirmPasswordReset(token: string, newPassword: string): Observable<ConfirmPasswordResetResponse> {
    const payload: ConfirmPasswordResetRequest = {
      token: token.trim(),
      newPassword,
    };
    return this.http.post<ConfirmPasswordResetResponse>('/api/v1/auth/reset-password', payload, {
      withCredentials: true,
      headers: {
        'X-Requested-With': 'XMLHttpRequest',
        'X-Skip-Error-Toast': 'true',
      },
    });
  }

  /**
   * Valida si el usuario actual posee un rol determinado
   */
  hasRole(role: string): boolean {
    const user = this.currentUser();
    return user?.role === role;
  }

  /**
   * Marca en el estado local y en almacenamiento que el usuario ya completó el cambio obligatorio de clave.
   */
  clearMustChangePassword(): void {
    const user = this.currentUser();
    if (!user || !user.mustChangePassword) {
      return;
    }
    const updated: UserDto = { ...user, mustChangePassword: false };
    this.currentUser.set(updated);
    if (this.isBrowser()) {
      localStorage.setItem(AUTH_USER_KEY, JSON.stringify(updated));
    }
  }

  /**
   * Valida si el usuario actual posee alguno de los roles permitidos
   */
  hasAnyRole(roles: string[]): boolean {
    const user = this.currentUser();
    if (!user) {
      return false;
    }
    if (user.role === 'SUPERADMIN' || user.role === 'ADMIN_TENANT') {
      return true;
    }
    return roles.includes(user.role);
  }

  /**
   * Valida si el usuario actual posee un permiso granular específico (recurso:acción).
   * Los roles de administración total (SUPERADMIN, ADMIN_TENANT) o el comodín '*' tienen autorización implícita.
   */
  hasPermission(permission: string): boolean {
    const user = this.currentUser();
    if (!user) {
      return false;
    }
    if (
      user.role === 'SUPERADMIN' ||
      user.role === 'ADMIN_TENANT' ||
      user.permissions?.includes('*')
    ) {
      return true;
    }
    return user.permissions?.includes(permission) ?? false;
  }

  /**
   * Helper para directivas y vistas: verifica uno o varios privilegios granulares
   */
  hasPrivilege(privilege: string | string[]): boolean {
    if (Array.isArray(privilege)) {
      return privilege.length === 0 || privilege.some((p) => this.hasPermission(p));
    }
    return this.hasPermission(privilege);
  }

  /**
   * Indica si existe una sesión POS offline autorizada tras recarga (F5) sin red (ADR-0003).
   */
  hasOfflineSessionMarker(): boolean {
    if (!this.isBrowser()) {
      return !!this.currentUser();
    }
    return localStorage.getItem(AUTH_OFFLINE_SESSION_KEY) === 'true' && !!this.currentUser();
  }

  /**
   * Activa la renovación silenciosa periódica para terminales permanentes (Kiosko GYM) mientras exista red.
   */
  enableKioskKeepAlive(expiresInSeconds?: number): void {
    this.kioskKeepAliveActive.set(true);
    this.scheduleKioskKeepAlive(expiresInSeconds);
  }

  /**
   * Desactiva la renovación silenciosa periódica de Kiosko.
   */
  disableKioskKeepAlive(): void {
    this.kioskKeepAliveActive.set(false);
    this.clearKioskKeepAliveTimer();
  }

  /**
   * Intenta recuperar silenciosamente el Access Token en RAM al reconectarse la red tras una recarga F5 offline.
   */
  attemptSilentRecoveryOnOnline(): void {
    if (!this.isBrowser() || !this.isAuthenticated() || this.token()) {
      return;
    }
    if (typeof navigator !== 'undefined' && navigator.onLine === false) {
      return;
    }
    this.refreshToken().subscribe({
      error: () => {
        // Si sigue sin red o la cookie expiró, el interceptor gestionará el siguiente request HTTP
      },
    });
  }

  /**
   * Cierra sesión, notifica al backend para revocar y limpiar cookie HttpOnly,
   * limpia almacenamiento local y Signals, y redirige a /auth/login
   */
  logout(notifyBackend = false): void {
    if (notifyBackend) {
      this.http
        .post(
          '/api/v1/auth/logout',
          {},
          {
            withCredentials: true,
            headers: { 'X-Requested-With': 'XMLHttpRequest' },
          }
        )
        .subscribe({
          error: () => {
            // Ignorar errores de red al cerrar sesión
          },
        });
    }
    this.clearSession();
    this.router?.navigate(['/auth/login']);
  }

  /**
   * Obtiene el Access Token JWT actual desde memoria RAM (nunca desde localStorage).
   */
  getToken(): string | null {
    return this.token();
  }

  /**
   * Refresh Token reside en cookie HttpOnly inaccesible desde JS.
   */
  getRefreshToken(): string | null {
    return null;
  }

  ngOnDestroy(): void {
    this.clearKioskKeepAliveTimer();
    if (this.isBrowser() && this.onlineListenerRegistered) {
      window.removeEventListener('online', this.boundOnlineHandler);
      this.onlineListenerRegistered = false;
    }
  }

  private restoreSession(): void {
    if (!this.isBrowser()) {
      return;
    }

    this.purgeLegacyTokenStorage();
    const savedUserStr = localStorage.getItem(AUTH_USER_KEY);

    if (savedUserStr) {
      try {
        const user: UserDto = JSON.parse(savedUserStr);
        this.currentUser.set(user);
        localStorage.setItem(AUTH_OFFLINE_SESSION_KEY, 'true');
        const configService = this.injector.get(ConfigurationService, null);
        configService?.restoreCachedSessionInactivityTimeout(user.tenantId);
      } catch {
        this.clearSession();
      }
    }
  }

  private setSession(response: LoginResponse): void {
    const accessToken = response.accessToken || response.token;
    this.token.set(accessToken);
    this.refreshTokenValue.set(null);
    this.currentUser.set(response.user);

    if (this.isBrowser()) {
      this.purgeLegacyTokenStorage();
      localStorage.setItem(AUTH_USER_KEY, JSON.stringify(response.user));
      localStorage.setItem(AUTH_OFFLINE_SESSION_KEY, 'true');
    }

    this.initializeAuthenticatedSession(response.user?.tenantId, response.expiresInSeconds);
  }

  private initializeAuthenticatedSession(tenantId?: string | null, expiresInSeconds?: number): void {
    const configService = this.injector.get(ConfigurationService, null);
    const idleTimer = this.injector.get(IdleTimerService, null);

    configService?.clearSessionCache();
    if (idleTimer) {
      idleTimer.startWatching();
      if (idleTimer.evaluateKioskExemption?.()) {
        this.enableKioskKeepAlive(expiresInSeconds);
      }
    } else if (configService) {
      configService.loadSessionInactivityTimeout(tenantId).subscribe();
    }
  }

  private clearSession(): void {
    this.token.set(null);
    this.refreshTokenValue.set(null);
    this.currentUser.set(null);
    this.disableKioskKeepAlive();

    this.injector.get(IdleTimerService, null)?.stopWatching();
    this.injector.get(ConfigurationService, null)?.clearSessionCache();

    if (this.isBrowser()) {
      this.purgeLegacyTokenStorage();
      localStorage.removeItem(AUTH_USER_KEY);
      localStorage.removeItem(AUTH_OFFLINE_SESSION_KEY);
      try {
        const noop = (): void => {
          // No-op para Dexie catch
        };
        appDb.cachedCategories.clear().catch(noop);
        appDb.cachedProducts.clear().catch(noop);
        appDb.cachedCombos.clear().catch(noop);
        appDb.cachedShiftMenus.clear().catch(noop);
        appDb.activeShift.clear().catch(noop);
      } catch {
        // Ignorar fallas si IndexedDB no está disponible
      }
    }
  }

  private purgeLegacyTokenStorage(): void {
    try {
      localStorage.removeItem(AUTH_TOKEN_KEY);
      localStorage.removeItem(AUTH_REFRESH_TOKEN_KEY);
    } catch {
      // Ignorar fallos de almacenamiento
    }
  }

  private scheduleKioskKeepAlive(expiresInSeconds?: number): void {
    if (!this.isBrowser()) {
      return;
    }
    this.clearKioskKeepAliveTimer();
    const intervalMs =
      expiresInSeconds && Number.isFinite(expiresInSeconds) && expiresInSeconds > 0
        ? Math.max(MIN_KEEPALIVE_INTERVAL_MS, Math.floor(expiresInSeconds * 750))
        : DEFAULT_KEEPALIVE_INTERVAL_MS;

    this.kioskKeepAliveTimerId = setInterval(() => {
      if (!this.kioskKeepAliveActive() || !this.isAuthenticated()) {
        return;
      }
      if (typeof navigator !== 'undefined' && navigator.onLine === false) {
        return;
      }
      this.refreshToken().subscribe({
        error: () => {
          // Si falla temporalmente por red, el siguiente tick o petición reintentará
        },
      });
    }, intervalMs);
  }

  private clearKioskKeepAliveTimer(): void {
    if (this.kioskKeepAliveTimerId !== null) {
      clearInterval(this.kioskKeepAliveTimerId);
      this.kioskKeepAliveTimerId = null;
    }
  }

  private registerOnlineRecoveryListener(): void {
    if (!this.isBrowser() || this.onlineListenerRegistered) {
      return;
    }
    window.addEventListener('online', this.boundOnlineHandler);
    this.onlineListenerRegistered = true;
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId) && typeof window !== 'undefined';
  }
}
