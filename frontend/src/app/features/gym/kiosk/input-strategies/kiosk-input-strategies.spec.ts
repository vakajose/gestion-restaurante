import { vi } from 'vitest';
import {
  DEFAULT_KIOSK_INPUT_CONFIG,
  KioskInputEvent,
  classifyScannedCredential,
  isLoopbackWebSocketUrl,
  parseKioskInputConfig,
} from './kiosk-input-strategy';
import { StandardFocusStrategy } from './standard-focus.strategy';
import { WebSerialStrategy, SerialNavigatorLike } from './web-serial.strategy';
import { LocalBridgeWsStrategy, WebSocketLike } from './local-bridge-ws.strategy';
import { createKioskInputStrategy } from './kiosk-input-strategy.factory';

describe('KioskInputStrategy Pattern (TASK-1004)', () => {
  it('clasifica correctamente credenciales QR vs CI y parsea configuración desde parámetros GYM', () => {
    expect(classifyScannedCredential('GYM-QR-ABC-001')).toEqual({
      credentialType: 'QR_CAMERA',
      credentialValue: 'GYM-QR-ABC-001',
    });
    expect(classifyScannedCredential('  8392012\r\n')).toEqual({
      credentialType: 'CI',
      credentialValue: '8392012',
    });
    expect(classifyScannedCredential('hola')).toEqual({
      credentialType: 'CI',
      credentialValue: '',
    });
    expect(classifyScannedCredential('abc-123')).toEqual({
      credentialType: 'CI',
      credentialValue: '',
    });

    expect(parseKioskInputConfig([])).toEqual(DEFAULT_KIOSK_INPUT_CONFIG);
    const parsed = parseKioskInputConfig([
      { key: 'gym.kiosk_input_strategy', effectiveValue: 'LOCAL_BRIDGE_WS', defaultValue: 'STANDARD_FOCUS' },
      { key: 'gym.kiosk_bridge_ws_url', effectiveValue: 'ws://localhost:19000/ws', defaultValue: 'ws://127.0.0.1:18765/ws' },
    ]);
    expect(parsed.strategy).toBe('LOCAL_BRIDGE_WS');
    expect(parsed.bridgeWsUrl).toBe('ws://localhost:19000/ws');
  });

  it('valida estrictamente URLs loopback para WebSocket local y rechaza hosts remotos', () => {
    expect(isLoopbackWebSocketUrl('ws://127.0.0.1:18765/ws')).toBe(true);
    expect(isLoopbackWebSocketUrl('ws://localhost:18765/ws')).toBe(true);
    expect(isLoopbackWebSocketUrl('ws://[::1]:18765/ws')).toBe(true);
    expect(isLoopbackWebSocketUrl('ws://192.168.1.25:18765/ws')).toBe(false);
    expect(isLoopbackWebSocketUrl('wss://evil.example/ws')).toBe(false);
    expect(isLoopbackWebSocketUrl('http://127.0.0.1:18765/ws')).toBe(false);
  });

  it('StandardFocusStrategy entra en estado READY y fabrica todas las estrategias vía factory', () => {
    const std = createKioskInputStrategy(DEFAULT_KIOSK_INPUT_CONFIG);
    expect(std).toBeInstanceOf(StandardFocusStrategy);
    const events: KioskInputEvent[] = [];
    std.start((ev) => events.push(ev));
    expect(std.state()).toBe('READY');
    std.stop();

    expect(createKioskInputStrategy({ ...DEFAULT_KIOSK_INPUT_CONFIG, strategy: 'WEB_SERIAL' })).toBeInstanceOf(
      WebSerialStrategy
    );
    expect(
      createKioskInputStrategy({ ...DEFAULT_KIOSK_INPUT_CONFIG, strategy: 'LOCAL_BRIDGE_WS' })
    ).toBeInstanceOf(LocalBridgeWsStrategy);
  });

  it('WebSerialStrategy reporta UNSUPPORTED si navigator.serial no existe y lee líneas UTF-8 al conectar', async () => {
    const unsupported = new WebSerialStrategy(() => ({}) as SerialNavigatorLike);
    unsupported.start(() => undefined);
    expect(unsupported.state()).toBe('UNSUPPORTED');
    await unsupported.requestUserConnect();
    expect(unsupported.state()).toBe('UNSUPPORTED');

    const encoder = new TextEncoder();
    const chunks = [encoder.encode('GYM-QR-12'), encoder.encode('34\r\n8392012\n')];
    const cancelSpy = vi.fn().mockResolvedValue(undefined);
    const closeSpy = vi.fn().mockResolvedValue(undefined);
    const fakeReader = {
      read: vi.fn(async () => {
        const next = chunks.shift();
        if (next) return { value: next, done: false };
        return await new Promise<{ value?: Uint8Array; done: boolean }>(() => undefined);
      }),
      cancel: cancelSpy,
      releaseLock: vi.fn(),
    };
    const fakePort = {
      open: vi.fn().mockResolvedValue(undefined),
      close: closeSpy,
      readable: {
        getReader: () => fakeReader,
      },
    };
    const serial = new WebSerialStrategy(() => ({
      serial: { requestPort: vi.fn().mockResolvedValue(fakePort) },
    }));

    const received: KioskInputEvent[] = [];
    serial.start((ev) => received.push(ev));
    expect(serial.state()).toBe('DISCONNECTED');

    await serial.requestUserConnect();
    await Promise.resolve();
    await Promise.resolve();

    expect(fakePort.open).toHaveBeenCalledWith({ baudRate: 9600 });
    expect(received.map((r) => [r.credentialType, r.credentialValue, r.source])).toEqual([
      ['QR_CAMERA', 'GYM-QR-1234', 'WEB_SERIAL'],
      ['CI', '8392012', 'WEB_SERIAL'],
    ]);

    serial.stop();
    expect(cancelSpy).toHaveBeenCalled();
    expect(closeSpy).toHaveBeenCalled();
  });

  it('LocalBridgeWsStrategy rechaza URL no loopback, recibe eventos JSON/raw y se desconecta limpio en stop()', () => {
    const badStrategy = new LocalBridgeWsStrategy('ws://evil.example/ws');
    badStrategy.start(() => undefined);
    expect(badStrategy.state()).toBe('ERROR');
    expect(badStrategy.statusDetail()).toContain('loopback');

    let lastSocket: FakeWs | null = null;
    class FakeWs implements WebSocketLike {
      onopen: (() => void) | null = null;
      onmessage: ((ev: { data: string }) => void) | null = null;
      onerror: (() => void) | null = null;
      onclose: (() => void) | null = null;
      close = vi.fn(() => {
        this.onclose?.();
      });
      constructor(public url: string) {}
    }

    const received: KioskInputEvent[] = [];
    const strategy = new LocalBridgeWsStrategy('ws://127.0.0.1:18765/ws', (url) => {
      const ws = new FakeWs(url);
      lastSocket = ws;
      return ws;
    });
    strategy.start((ev) => received.push(ev));

    expect(strategy.state()).toBe('CONNECTING');
    expect(lastSocket).toBeTruthy();

    lastSocket!.onopen?.();
    expect(strategy.state()).toBe('CONNECTED');

    lastSocket!.onmessage?.({
      data: JSON.stringify({ type: 'status', captureEnabled: true, mode: 'RawInputHook', pairedDevice: 'HID-02' }),
    });
    expect(strategy.statusDetail()).toContain('RawInputHook');

    lastSocket!.onmessage?.({
      data: JSON.stringify({ type: 'scan', value: 'GYM-QR-BRIDGE-99', deviceId: 'HID-02' }),
    });
    lastSocket!.onmessage?.({ data: '77665544' });

    expect(received.map((r) => [r.credentialType, r.credentialValue, r.source])).toEqual([
      ['QR_CAMERA', 'GYM-QR-BRIDGE-99', 'LOCAL_BRIDGE_WS'],
      ['CI', '77665544', 'LOCAL_BRIDGE_WS'],
    ]);

    lastSocket!.onmessage?.({ data: JSON.stringify({ type: 'key', key: '4', deviceId: 'HID-02' }) });
    lastSocket!.onmessage?.({ data: JSON.stringify({ type: 'key', key: 'A', deviceId: 'HID-02' }) });
    lastSocket!.onmessage?.({ data: JSON.stringify({ type: 'key', key: 'BACKSPACE', deviceId: 'HID-02' }) });
    lastSocket!.onmessage?.({ data: JSON.stringify({ type: 'key', key: 'ENTER', deviceId: 'HID-02' }) });
    lastSocket!.onmessage?.({ data: JSON.stringify({ type: 'scan', value: 'hola', deviceId: 'HID-02' }) });

    expect(received.slice(2).map((r) => [r.action, r.credentialValue])).toEqual([
      ['KEY_DIGIT', '4'],
      ['KEY_BACKSPACE', ''],
      ['KEY_ENTER', ''],
    ]);

    const sockRef = lastSocket!;
    strategy.stop();
    expect(sockRef.close).toHaveBeenCalled();
    expect(strategy.state()).toBe('DISCONNECTED');
  });
});
