import { signal } from '@angular/core';
import {
  KioskInputConnectionState,
  KioskInputEvent,
  KioskInputStrategy,
  classifyScannedCredential,
  isLoopbackWebSocketUrl,
} from './kiosk-input-strategy';

export interface WebSocketLike {
  onopen: (() => void) | null;
  onmessage: ((ev: { data: string }) => void) | null;
  onerror: (() => void) | null;
  onclose: (() => void) | null;
  close(): void;
}

interface BridgeMessagePayload {
  type?: string;
  value?: string;
  key?: string;
  deviceId?: string;
  captureEnabled?: boolean;
  mode?: string;
  pairedDevice?: string;
}

export class LocalBridgeWsStrategy implements KioskInputStrategy {
  readonly kind = 'LOCAL_BRIDGE_WS' as const;
  readonly label = 'Agente Local (Sin Foco)';
  readonly state = signal<KioskInputConnectionState>('IDLE');
  readonly statusDetail = signal<string>('Esperando agente local...');
  readonly requiresUserGestureToConnect = false;

  private onEvent: ((event: KioskInputEvent) => void) | null = null;
  private socket: WebSocketLike | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private reconnectAttempt = 0;
  private stopped = false;

  constructor(
    private readonly wsUrl: string,
    private readonly socketFactory: (url: string) => WebSocketLike = (url) =>
      new WebSocket(url) as unknown as WebSocketLike
  ) {}

  start(onEvent: (event: KioskInputEvent) => void): void {
    this.stopped = false;
    this.onEvent = onEvent;
    this.connect();
  }

  async requestUserConnect(): Promise<void> {
    this.stopped = false;
    this.reconnectAttempt = 0;
    this.connect();
  }

  stop(): void {
    this.stopped = true;
    this.onEvent = null;
    this.clearReconnectTimer();
    const current = this.socket;
    this.socket = null;
    if (current) {
      try {
        current.close();
      } catch {
        // Ignorar errores de cierre
      }
    }
    this.state.set('DISCONNECTED');
    this.statusDetail.set('Agente local desconectado');
  }

  private connect(): void {
    this.clearReconnectTimer();
    if (!isLoopbackWebSocketUrl(this.wsUrl)) {
      this.state.set('ERROR');
      this.statusDetail.set('Solo se permiten conexiones WebSocket loopback (127.0.0.1 / localhost)');
      return;
    }

    if (this.socket) {
      try {
        this.socket.close();
      } catch {
        // Ignorar
      }
      this.socket = null;
    }

    try {
      this.state.set('CONNECTING');
      this.statusDetail.set(`Conectando a ${this.wsUrl}...`);
      console.info(`[KioskBridge] Conectando WebSocket a ${this.wsUrl}...`);
      const ws = this.socketFactory(this.wsUrl);
      this.socket = ws;

      ws.onopen = () => {
        if (this.stopped) return;
        this.reconnectAttempt = 0;
        this.state.set('CONNECTED');
        this.statusDetail.set('Agente local conectado (sin robo de foco)');
        console.info(`[KioskBridge] Conectado a ${this.wsUrl}`);
      };

      ws.onmessage = (ev: { data: string }) => {
        if (this.stopped) return;
        const raw = String(ev.data ?? '');
        console.info('[KioskBridge] Mensaje recibido:', raw);
        this.handleMessage(raw);
      };

      ws.onerror = () => {
        if (this.stopped) return;
        this.state.set('ERROR');
        this.statusDetail.set('Agente local no disponible en esta PC');
        console.warn(`[KioskBridge] Error de conexión con ${this.wsUrl}`);
      };

      ws.onclose = () => {
        if (this.stopped) {
          this.state.set('DISCONNECTED');
          return;
        }
        this.state.set('DISCONNECTED');
        this.statusDetail.set('Reconectando con agente local...');
        console.warn(`[KioskBridge] Conexión cerrada con ${this.wsUrl}; programando reconexión...`);
        this.scheduleReconnect();
      };
    } catch (err) {
      this.state.set('ERROR');
      this.statusDetail.set('No se pudo inicializar WebSocket local');
      console.warn('[KioskBridge] Fallo inicializando WebSocket:', err);
      this.scheduleReconnect();
    }
  }

  private handleMessage(rawData: string): void {
    const trimmed = rawData.trim();
    if (!trimmed) {
      return;
    }

    if (trimmed.startsWith('{')) {
      try {
        const parsed = JSON.parse(trimmed) as BridgeMessagePayload;
        if (parsed.type === 'status') {
          const modeLabel = parsed.mode || 'RawInputHook';
          const stateLabel = parsed.captureEnabled === false ? 'pausado' : 'activo';
          this.statusDetail.set(`Agente ${stateLabel} · ${modeLabel}`);
          return;
        }
        if (parsed.type === 'key' && this.onEvent) {
          const rawKey = String(parsed.key ?? '').trim().toUpperCase();
          if (rawKey === 'BACKSPACE') {
            this.onEvent({
              credentialType: 'CI',
              credentialValue: '',
              source: 'LOCAL_BRIDGE_WS',
              deviceId: parsed.deviceId,
              action: 'KEY_BACKSPACE',
            });
          } else if (rawKey === 'ENTER' || rawKey === 'RETURN') {
            this.onEvent({
              credentialType: 'CI',
              credentialValue: '',
              source: 'LOCAL_BRIDGE_WS',
              deviceId: parsed.deviceId,
              action: 'KEY_ENTER',
            });
          } else if (rawKey === 'CLEAR' || rawKey === 'ESCAPE') {
            this.onEvent({
              credentialType: 'CI',
              credentialValue: '',
              source: 'LOCAL_BRIDGE_WS',
              deviceId: parsed.deviceId,
              action: 'KEY_CLEAR',
            });
          } else if (/^[0-9]$/.test(rawKey)) {
            this.onEvent({
              credentialType: 'CI',
              credentialValue: rawKey,
              source: 'LOCAL_BRIDGE_WS',
              deviceId: parsed.deviceId,
              action: 'KEY_DIGIT',
            });
          }
          return;
        }
        if (parsed.type === 'scan' && parsed.value) {
          const classified = classifyScannedCredential(parsed.value);
          if (classified.credentialValue && this.onEvent) {
            this.onEvent({
              ...classified,
              source: 'LOCAL_BRIDGE_WS',
              deviceId: parsed.deviceId,
            });
          }
          return;
        }
      } catch {
        // Tratar como cadena cruda si el JSON está malformado
      }
    }

    const classified = classifyScannedCredential(trimmed);
    if (classified.credentialValue && this.onEvent) {
      this.onEvent({
        ...classified,
        source: 'LOCAL_BRIDGE_WS',
      });
    }
  }

  private scheduleReconnect(): void {
    if (this.stopped) return;
    this.clearReconnectTimer();
    const delayMs = Math.min(15000, 1500 * Math.pow(2, Math.min(this.reconnectAttempt, 3)));
    this.reconnectAttempt += 1;
    this.reconnectTimer = setTimeout(() => {
      if (!this.stopped) {
        this.connect();
      }
    }, delayMs);
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer !== null) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }
}
