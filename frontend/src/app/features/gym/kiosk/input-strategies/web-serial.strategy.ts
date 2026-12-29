import { signal } from '@angular/core';
import {
  KioskInputConnectionState,
  KioskInputEvent,
  KioskInputStrategy,
  classifyScannedCredential,
} from './kiosk-input-strategy';

export interface SerialReaderLike {
  read(): Promise<{ value?: Uint8Array; done: boolean }>;
  cancel(): Promise<void>;
  releaseLock(): void;
}

export interface SerialPortLike {
  open(options: { baudRate: number }): Promise<void>;
  close(): Promise<void>;
  readable?: {
    getReader(): SerialReaderLike;
  } | null;
}

export interface SerialNavigatorLike {
  serial?: {
    requestPort(): Promise<SerialPortLike>;
  };
}

export class WebSerialStrategy implements KioskInputStrategy {
  readonly kind = 'WEB_SERIAL' as const;
  readonly label = 'Lector Serial (COM / USB)';
  readonly state = signal<KioskInputConnectionState>('IDLE');
  readonly statusDetail = signal<string>('Puerto serial sin vincular');
  readonly requiresUserGestureToConnect = true;

  private onEvent: ((event: KioskInputEvent) => void) | null = null;
  private activePort: SerialPortLike | null = null;
  private activeReader: SerialReaderLike | null = null;
  private stopped = false;

  constructor(
    private readonly getNavigator: () => SerialNavigatorLike | undefined = () =>
      typeof navigator !== 'undefined' ? (navigator as unknown as SerialNavigatorLike) : undefined
  ) {}

  start(onEvent: (event: KioskInputEvent) => void): void {
    this.stopped = false;
    this.onEvent = onEvent;
    const nav = this.getNavigator();
    if (!nav?.serial || typeof nav.serial.requestPort !== 'function') {
      this.state.set('UNSUPPORTED');
      this.statusDetail.set('Web Serial API no soportada en este navegador');
      return;
    }
    this.state.set('DISCONNECTED');
    this.statusDetail.set('Haz clic en Conectar para elegir el puerto COM del lector');
  }

  async requestUserConnect(): Promise<void> {
    const nav = this.getNavigator();
    if (!nav?.serial || typeof nav.serial.requestPort !== 'function') {
      this.state.set('UNSUPPORTED');
      this.statusDetail.set('Web Serial API no soportada en este navegador');
      return;
    }
    try {
      this.state.set('CONNECTING');
      const port = await nav.serial.requestPort();
      await port.open({ baudRate: 9600 });
      this.activePort = port;
      this.state.set('CONNECTED');
      this.statusDetail.set('Puerto serial conectado');
      void this.readLoop(port);
    } catch {
      this.state.set('ERROR');
      this.statusDetail.set('No se pudo abrir el puerto serial seleccionado');
    }
  }

  stop(): void {
    this.stopped = true;
    this.onEvent = null;
    if (this.activeReader) {
      void this.activeReader.cancel().catch(() => undefined);
      this.activeReader = null;
    }
    if (this.activePort) {
      void this.activePort.close().catch(() => undefined);
      this.activePort = null;
    }
    this.state.set('DISCONNECTED');
  }

  private async readLoop(port: SerialPortLike): Promise<void> {
    if (!port.readable) {
      return;
    }
    const decoder = new TextDecoder();
    let buffer = '';
    const reader = port.readable.getReader();
    this.activeReader = reader;

    try {
      while (!this.stopped) {
        const { value, done } = await reader.read();
        if (done) {
          break;
        }
        if (value) {
          buffer += decoder.decode(value, { stream: true });
          const lines = buffer.split(/\r?\n/);
          buffer = lines.pop() ?? '';
          for (const line of lines) {
            const parsed = classifyScannedCredential(line);
            if (parsed.credentialValue && this.onEvent) {
              this.onEvent({
                ...parsed,
                source: 'WEB_SERIAL',
              });
            }
          }
        }
      }
    } catch {
      if (!this.stopped) {
        this.state.set('ERROR');
        this.statusDetail.set('Lectura serial interrumpida');
      }
    } finally {
      try {
        reader.releaseLock();
      } catch {
        // Ignorar si ya fue liberado
      }
      this.activeReader = null;
    }
  }
}
