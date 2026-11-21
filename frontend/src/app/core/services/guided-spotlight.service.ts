import { Injectable, PLATFORM_ID, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { Driver, driver } from 'driver.js';

export interface SpotlightOptions {
  selector: string;
  title: string;
  description: string;
  fallbackSelector?: string;
  timeoutMs?: number;
  onDismissed?: () => void;
}

/**
 * Servicio encapsulado para resaltar elementos reales de pantalla mediante driver.js (TASK-804).
 * Totalmente seguro para SSR/tests y compatible con Angular 22 Zoneless mediante Signals.
 */
@Injectable({
  providedIn: 'root',
})
export class GuidedSpotlightService {
  private readonly platformId = inject(PLATFORM_ID);

  readonly isActive = signal<boolean>(false);
  readonly activeTitle = signal<string>('');
  readonly lastTargetMissing = signal<boolean>(false);

  private activeDriver: Driver | null = null;
  private cancelWaitFn: (() => void) | null = null;

  async highlightTarget(options: SpotlightOptions): Promise<boolean> {
    if (!isPlatformBrowser(this.platformId) || typeof document === 'undefined') {
      return false;
    }

    this.stop();
    this.lastTargetMissing.set(false);

    const timeout = options.timeoutMs ?? 2500;
    const targetEl =
      (await this.waitForElement(options.selector, timeout)) ??
      (options.fallbackSelector ? await this.waitForElement(options.fallbackSelector, 500) : null);

    if (!targetEl) {
      this.lastTargetMissing.set(true);
      return false;
    }

    this.activeTitle.set(options.title);
    this.isActive.set(true);

    const instance = driver({
      allowClose: true,
      allowKeyboardControl: true,
      overlayClickBehavior: 'close',
      animate: true,
      overlayOpacity: 0.55,
      stagePadding: 8,
      stageRadius: 10,
      showProgress: false,
      popoverClass: 'tecton-driver-popover',
      doneBtnText: 'Entendido · Solo leer (Esc)',
      closeBtnLabel: 'Cerrar guía visual',
      allowedElements: () =>
        Array.from(
          document.querySelectorAll(
            '[data-testid="spotlight-floating-controls"], [data-testid="stop-spotlight-btn"]'
          )
        ),
      onDestroyed: () => {
        this.activeDriver = null;
        this.isActive.set(false);
        this.activeTitle.set('');
        options.onDismissed?.();
      },
      steps: [
        {
          element: targetEl,
          popover: {
            title: options.title,
            description: options.description,
            side: 'bottom',
            align: 'start',
            showButtons: ['next', 'close'],
            doneBtnText: 'Entendido · Solo leer (Esc)',
            onNextClick: () => {
              this.stop();
            },
          },
        },
      ],
    });

    this.activeDriver = instance;
    instance.drive(0);
    if (typeof requestAnimationFrame === 'function') {
      requestAnimationFrame(() => {
        this.activeDriver?.refresh();
      });
    }
    return true;
  }

  stop(): void {
    if (this.cancelWaitFn) {
      this.cancelWaitFn();
      this.cancelWaitFn = null;
    }
    if (this.activeDriver) {
      const current = this.activeDriver;
      this.activeDriver = null;
      current.destroy();
    }
    this.isActive.set(false);
    this.activeTitle.set('');
  }

  private waitForElement(selector: string, timeoutMs: number): Promise<HTMLElement | null> {
    const immediate = document.querySelector<HTMLElement>(selector);
    if (immediate) {
      return Promise.resolve(immediate);
    }

    return new Promise((resolve) => {
      let settled = false;
      let timerId: ReturnType<typeof setTimeout> | null = null;
      let observer: MutationObserver | null = null;

      const cleanup = () => {
        if (timerId !== null) {
          clearTimeout(timerId);
          timerId = null;
        }
        if (observer) {
          observer.disconnect();
          observer = null;
        }
        if (this.cancelWaitFn === cancel) {
          this.cancelWaitFn = null;
        }
      };

      const finish = (el: HTMLElement | null) => {
        if (settled) {
          return;
        }
        settled = true;
        cleanup();
        resolve(el);
      };

      const cancel = () => finish(null);
      this.cancelWaitFn = cancel;

      if (typeof MutationObserver !== 'undefined' && document.body) {
        observer = new MutationObserver(() => {
          const found = document.querySelector<HTMLElement>(selector);
          if (found) {
            finish(found);
          }
        });
        observer.observe(document.body, { childList: true, subtree: true });
      }

      timerId = setTimeout(() => {
        finish(document.querySelector<HTMLElement>(selector));
      }, timeoutMs);
    });
  }
}
