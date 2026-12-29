import { Injectable, signal, inject, PLATFORM_ID, OnDestroy, DestroyRef } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from './auth.service';
import { ConfigurationService } from './configuration.service';

export const DEFAULT_IDLE_TIMEOUT_MINUTES = 30;
export const WARNING_COUNTDOWN_SECONDS = 120;
export const KIOSK_EXEMPT_PERMISSION = 'access:checkin_kiosk';

@Injectable({
  providedIn: 'root',
})
export class IdleTimerService implements OnDestroy {
  private readonly authService = inject(AuthService);
  private readonly configService = inject(ConfigurationService, { optional: true });
  private readonly platformId = inject(PLATFORM_ID);
  private readonly destroyRef = inject(DestroyRef);

  readonly isWarningModalOpen = signal<boolean>(false);
  readonly remainingSeconds = signal<number>(WARNING_COUNTDOWN_SECONDS);
  readonly timeoutMinutes = signal<number>(DEFAULT_IDLE_TIMEOUT_MINUTES);
  readonly isWatching = signal<boolean>(false);
  readonly isKioskExempt = signal<boolean>(false);
  readonly kioskExemptionReason = signal<string | null>(null);

  private warningTimeoutId: ReturnType<typeof setTimeout> | null = null;
  private countdownIntervalId: ReturnType<typeof setInterval> | null = null;
  private lastActivityTimestamp = 0;

  private readonly activityEvents = ['mousemove', 'keydown', 'click', 'scroll', 'touchstart'];
  private readonly boundActivityHandler = (): void => this.onUserInteraction();

  constructor() {
    this.configService?.sessionInactivityTimeout$
      ?.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((minutes) => {
        if (minutes !== null && Number.isFinite(minutes) && minutes > 0) {
          this.setTimeoutMinutes(minutes);
        }
      });

    const initialMinutes = this.configService?.sessionInactivityTimeoutMinutes?.();
    if (initialMinutes !== null && initialMinutes !== undefined && initialMinutes > 0) {
      this.setTimeoutMinutes(initialMinutes);
    }
  }

  /**
   * Activa o desactiva la exención de bloqueo por inactividad para terminales permanentes (Kiosko GYM).
   * Cuando está activa, suprime el modal de cierre por inactividad y mantiene viva la sesión mediante silent refresh.
   */
  setKioskExemption(exempt: boolean, reason = 'GYM_KIOSK'): void {
    this.isKioskExempt.set(exempt);
    this.kioskExemptionReason.set(exempt ? reason : null);

    if (exempt) {
      this.isWarningModalOpen.set(false);
      this.clearTimers();
      this.authService.enableKioskKeepAlive?.();
      return;
    }

    this.authService.disableKioskKeepAlive?.();
    if (this.isWatching()) {
      this.scheduleIdleWarning();
    }
  }

  /**
   * Evalúa si la sesión actual debe quedar exenta del temporizador de inactividad
   * (por bandera explícita o por perfil dedicado únicamente a Kiosko con permiso {@code access:checkin_kiosk}).
   */
  evaluateKioskExemption(): boolean {
    if (this.isKioskExempt()) {
      return true;
    }
    const user = this.authService.currentUser?.();
    if (!user?.permissions || user.permissions.includes('*')) {
      return false;
    }
    const isDedicatedKiosk =
      user.permissions.includes(KIOSK_EXEMPT_PERMISSION) &&
      !user.permissions.includes('pos:access') &&
      !user.permissions.includes('company:write');

    if (isDedicatedKiosk) {
      this.isKioskExempt.set(true);
      this.kioskExemptionReason.set('KIOSK_ROLE_PROFILE');
      return true;
    }
    return false;
  }

  /**
   * Configura el tiempo máximo de inactividad en minutos (mínimo 3 minutos).
   */
  setTimeoutMinutes(minutes: number): void {
    const safeMinutes = Math.max(3, minutes);
    this.timeoutMinutes.set(safeMinutes);
    if (this.isWatching()) {
      this.scheduleIdleWarning();
    }
  }

  /**
   * Inicia el monitoreo de eventos de actividad del usuario en el navegador.
   */
  startWatching(): void {
    if (!this.isBrowser()) {
      return;
    }
    this.stopWatching();
    this.isWatching.set(true);
    this.lastActivityTimestamp = Date.now();

    if (this.evaluateKioskExemption()) {
      this.authService.enableKioskKeepAlive?.();
      return;
    }

    for (const evt of this.activityEvents) {
      window.addEventListener(evt, this.boundActivityHandler, { passive: true });
    }
    this.syncTimeoutFromConfiguration(false);
    this.scheduleIdleWarning();
  }

  /**
   * Sincroniza el timeout desde ConfigurationService (parámetro security.session_inactivity_timeout_minutes).
   */
  syncTimeoutFromConfiguration(forceRefresh = false): void {
    if (!this.configService) {
      return;
    }

    const tenantId = this.authService.currentUser?.()?.tenantId ?? null;
    const activeConfigVal = this.configService.sessionInactivityTimeoutMinutes?.() ?? null;
    if (activeConfigVal !== null && activeConfigVal > 0) {
      this.setTimeoutMinutes(activeConfigVal);
    } else {
      const cached = this.configService.getCachedSessionInactivityTimeout?.(tenantId) ?? null;
      if (cached !== null && cached > 0) {
        this.setTimeoutMinutes(cached);
      }
    }

    if (this.authService.isAuthenticated() && (forceRefresh || activeConfigVal === null)) {
      this.configService
        .loadSessionInactivityTimeout?.(tenantId)
        ?.pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe((minutes) => {
          if (minutes !== null && Number.isFinite(minutes) && minutes > 0) {
            this.setTimeoutMinutes(minutes);
          }
        });
    }
  }

  /**
   * Detiene todos los temporizadores y remueve los listeners de actividad.
   */
  stopWatching(): void {
    this.isWatching.set(false);
    this.isWarningModalOpen.set(false);
    this.clearTimers();

    if (this.isBrowser()) {
      for (const evt of this.activityEvents) {
        window.removeEventListener(evt, this.boundActivityHandler);
      }
    }
  }

  /**
   * Registra actividad explícita y reinicia el contador si el modal de advertencia no está abierto.
   */
  recordActivity(): void {
    if (this.isWarningModalOpen()) {
      return;
    }
    this.lastActivityTimestamp = Date.now();
    if (this.isWatching()) {
      this.scheduleIdleWarning();
    }
  }

  /**
   * Cierra el modal de advertencia preventiva y reinicia el ciclo de inactividad ("Continuar trabajando").
   */
  continueWorking(): void {
    this.isWarningModalOpen.set(false);
    this.remainingSeconds.set(WARNING_COUNTDOWN_SECONDS);
    this.clearTimers();
    this.lastActivityTimestamp = Date.now();
    if (this.isWatching()) {
      this.scheduleIdleWarning();
    }
  }

  /**
   * Abre inmediatamente el modal de advertencia e inicia la cuenta regresiva de 120 segundos.
   */
  triggerWarning(): void {
    if (this.evaluateKioskExemption()) {
      return;
    }
    this.clearTimers();
    this.remainingSeconds.set(WARNING_COUNTDOWN_SECONDS);
    this.isWarningModalOpen.set(true);

    this.countdownIntervalId = setInterval(() => {
      const nextVal = this.remainingSeconds() - 1;
      if (nextVal <= 0) {
        this.remainingSeconds.set(0);
        this.handleSessionExpiredByInactivity();
      } else {
        this.remainingSeconds.set(nextVal);
      }
    }, 1000);
  }

  /**
   * Ejecuta el cierre de sesión automático cuando el contador de inactividad llega a cero.
   */
  handleSessionExpiredByInactivity(): void {
    this.stopWatching();
    this.authService.logout(true);
  }

  ngOnDestroy(): void {
    this.stopWatching();
  }

  private onUserInteraction(): void {
    // Throttle ligero (1 segundo) para evitar reprogramar en cada pixel de mousemove
    const now = Date.now();
    if (now - this.lastActivityTimestamp < 1000) {
      return;
    }
    this.recordActivity();
  }

  private scheduleIdleWarning(): void {
    this.clearTimers();
    if (this.evaluateKioskExemption()) {
      return;
    }
    const totalSeconds = this.timeoutMinutes() * 60;
    const warningDelaySeconds = Math.max(5, totalSeconds - WARNING_COUNTDOWN_SECONDS);

    this.warningTimeoutId = setTimeout(() => {
      if (this.authService.isAuthenticated() && !this.evaluateKioskExemption()) {
        this.triggerWarning();
      }
    }, warningDelaySeconds * 1000);
  }

  private clearTimers(): void {
    if (this.warningTimeoutId !== null) {
      clearTimeout(this.warningTimeoutId);
      this.warningTimeoutId = null;
    }
    if (this.countdownIntervalId !== null) {
      clearInterval(this.countdownIntervalId);
      this.countdownIntervalId = null;
    }
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId) && typeof window !== 'undefined';
  }
}
