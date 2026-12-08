import { signal } from '@angular/core';
import {
  KioskInputConnectionState,
  KioskInputStrategy,
} from './kiosk-input-strategy';

export class StandardFocusStrategy implements KioskInputStrategy {
  readonly kind = 'STANDARD_FOCUS' as const;
  readonly label = 'Cámara / Foco Estándar';
  readonly state = signal<KioskInputConnectionState>('READY');
  readonly statusDetail = signal<string>('Cámara QR y teclado de pantalla listos');
  readonly requiresUserGestureToConnect = false;

  start(): void {
    this.state.set('READY');
    this.statusDetail.set('Cámara QR y teclado de pantalla listos');
  }

  stop(): void {
    this.state.set('IDLE');
  }
}
