import { Injectable, computed, signal } from '@angular/core';

export type RightSidebarKind = 'none' | 'tour' | 'live-attendance';

/**
 * Coordina los paneles derechos de 100vh que empujan el viewport (push-viewport).
 * Solo un panel derecho global puede estar abierto a la vez: Tour Guiado o Ingresos en Vivo.
 */
@Injectable({
  providedIn: 'root',
})
export class RightSidebarService {
  readonly activeSidebar = signal<RightSidebarKind>('none');

  readonly isAnyOpen = computed<boolean>(() => this.activeSidebar() !== 'none');
  readonly isTourOpen = computed<boolean>(() => this.activeSidebar() === 'tour');
  readonly isLiveAttendanceOpen = computed<boolean>(
    () => this.activeSidebar() === 'live-attendance'
  );

  open(kind: Exclude<RightSidebarKind, 'none'>): void {
    this.activeSidebar.set(kind);
  }

  close(kind?: Exclude<RightSidebarKind, 'none'>): void {
    if (!kind || this.activeSidebar() === kind) {
      this.activeSidebar.set('none');
    }
  }

  toggle(kind: Exclude<RightSidebarKind, 'none'>): void {
    if (this.activeSidebar() === kind) {
      this.activeSidebar.set('none');
    } else {
      this.activeSidebar.set(kind);
    }
  }
}
