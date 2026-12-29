import { Signal } from '@angular/core';
import { CheckInCredentialType } from '../../../../core/models/gym.models';
import { ParameterLike } from '../../../../core/services/access-audio.service';

export type KioskInputStrategyKind = 'STANDARD_FOCUS' | 'WEB_SERIAL' | 'LOCAL_BRIDGE_WS';

export type KioskInputConnectionState =
  | 'IDLE'
  | 'READY'
  | 'CONNECTING'
  | 'CONNECTED'
  | 'DISCONNECTED'
  | 'UNSUPPORTED'
  | 'ERROR';

export type KioskInputEventAction = 'SUBMIT' | 'KEY_DIGIT' | 'KEY_BACKSPACE' | 'KEY_CLEAR' | 'KEY_ENTER';

export interface KioskInputEvent {
  credentialType: CheckInCredentialType;
  credentialValue: string;
  source: KioskInputStrategyKind;
  deviceId?: string;
  action?: KioskInputEventAction;
}

export interface KioskInputConfig {
  strategy: KioskInputStrategyKind;
  bridgeWsUrl: string;
}

export interface KioskInputStrategy {
  readonly kind: KioskInputStrategyKind;
  readonly label: string;
  readonly state: Signal<KioskInputConnectionState>;
  readonly statusDetail: Signal<string>;
  readonly requiresUserGestureToConnect: boolean;
  start(onEvent: (event: KioskInputEvent) => void): void;
  requestUserConnect?(): Promise<void>;
  stop(): void;
}

export const DEFAULT_KIOSK_INPUT_CONFIG: KioskInputConfig = {
  strategy: 'STANDARD_FOCUS',
  bridgeWsUrl: 'ws://127.0.0.1:18765/ws',
};

const VALID_STRATEGIES = new Set<KioskInputStrategyKind>([
  'STANDARD_FOCUS',
  'WEB_SERIAL',
  'LOCAL_BRIDGE_WS',
]);

export function classifyScannedCredential(raw: string): {
  credentialType: CheckInCredentialType;
  credentialValue: string;
} {
  const clean = raw.replace(/[\r\n]+/g, '').trim();
  const isQr = clean.toUpperCase().startsWith('GYM-QR-');
  if (isQr) {
    return {
      credentialType: 'QR_CAMERA',
      credentialValue: clean,
    };
  }
  const isNumericCi = /^\d+$/.test(clean);
  return {
    credentialType: 'CI',
    credentialValue: isNumericCi ? clean : '',
  };
}

export function isLoopbackWebSocketUrl(rawUrl: string): boolean {
  const trimmed = (rawUrl || '').trim();
  if (!trimmed) {
    return false;
  }
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== 'ws:' && parsed.protocol !== 'wss:') {
      return false;
    }
    const host = parsed.hostname.toLowerCase();
    return host === '127.0.0.1' || host === 'localhost' || host === '[::1]' || host === '::1';
  } catch {
    return false;
  }
}

export function parseKioskInputConfig(params?: readonly ParameterLike[] | null): KioskInputConfig {
  const strategyParam = (params ?? []).find((p) => p.key === 'gym.kiosk_input_strategy');
  const strategyRaw = (strategyParam?.effectiveValue ?? strategyParam?.defaultValue ?? '')
    .trim()
    .toUpperCase() as KioskInputStrategyKind;
  const strategy = VALID_STRATEGIES.has(strategyRaw)
    ? strategyRaw
    : DEFAULT_KIOSK_INPUT_CONFIG.strategy;

  const urlParam = (params ?? []).find((p) => p.key === 'gym.kiosk_bridge_ws_url');
  const bridgeWsUrl =
    (urlParam?.effectiveValue ?? urlParam?.defaultValue ?? '').trim() ||
    DEFAULT_KIOSK_INPUT_CONFIG.bridgeWsUrl;

  return {
    strategy,
    bridgeWsUrl,
  };
}
