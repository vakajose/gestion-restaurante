import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { CheckInResultDto } from '../models/gym.models';
import {
  AccessAudioService,
  DEFAULT_ACCESS_AUDIO_CONFIG,
  formatAccessAnnouncement,
  parseAccessAudioConfig,
} from './access-audio.service';

describe('AccessAudioService (TASK-1003)', () => {
  const baseGrantedResult: CheckInResultDto = {
    logId: 'log-1',
    decision: 'GRANTED',
    message: 'Acceso permitido',
    customerId: 'cust-1',
    customerName: 'Mateo Morales',
    planName: 'Plan Mensual Full',
    daysRemaining: 12,
    expiringSoon: false,
    checkedInAt: '2026-12-08T13:00:00Z',
  };

  let originalSpeechSynthesis: SpeechSynthesis | undefined;
  let originalUtterance: typeof SpeechSynthesisUtterance | undefined;
  let originalAudioContext: typeof AudioContext | undefined;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    originalSpeechSynthesis = window.speechSynthesis;
    originalUtterance = (globalThis as { SpeechSynthesisUtterance?: typeof SpeechSynthesisUtterance })
      .SpeechSynthesisUtterance;
    originalAudioContext = window.AudioContext;
  });

  afterEach(() => {
    Object.defineProperty(window, 'speechSynthesis', {
      configurable: true,
      writable: true,
      value: originalSpeechSynthesis,
    });
    (globalThis as { SpeechSynthesisUtterance?: typeof SpeechSynthesisUtterance }).SpeechSynthesisUtterance =
      originalUtterance;
    Object.defineProperty(window, 'AudioContext', {
      configurable: true,
      writable: true,
      value: originalAudioContext,
    });
  });

  it('parseAccessAudioConfig resuelve defaults y valores efectivos de parámetros GYM', () => {
    const defaults = parseAccessAudioConfig([]);
    expect(defaults).toEqual(DEFAULT_ACCESS_AUDIO_CONFIG);

    const parsed = parseAccessAudioConfig([
      { key: 'gym.access_audio_mode', defaultValue: 'BEEP_AND_SPEECH', effectiveValue: 'SPEECH_ONLY' },
      { key: 'gym.access_speech_granted_template', defaultValue: 'Bienvenido {nombre}', effectiveValue: 'Hola {nombre}, {plan} ({dias}d)' },
      { key: 'gym.access_speech_grace_template', defaultValue: 'Grace', effectiveValue: 'Gracia {nombre}' },
      { key: 'gym.access_speech_denied_template', defaultValue: 'Denied', effectiveValue: 'Pase por caja {nombre}' },
      { key: 'gym.access_reception_audio_enabled', defaultValue: 'false', effectiveValue: 'true' },
    ]);

    expect(parsed.mode).toBe('SPEECH_ONLY');
    expect(parsed.grantedTemplate).toBe('Hola {nombre}, {plan} ({dias}d)');
    expect(parsed.graceTemplate).toBe('Gracia {nombre}');
    expect(parsed.deniedTemplate).toBe('Pase por caja {nombre}');
    expect(parsed.receptionAudioEnabled).toBe(true);
  });

  it('formatAccessAnnouncement interpola {nombre}, {plan} y {dias} según la decisión', () => {
    const config = {
      ...DEFAULT_ACCESS_AUDIO_CONFIG,
      grantedTemplate: 'Bienvenido {nombre} al {plan}, quedan {dias} días',
      graceTemplate: 'Atención {nombre}, período de gracia ({dias} días)',
      deniedTemplate: 'Acceso denegado para {nombre}',
    };

    expect(formatAccessAnnouncement(baseGrantedResult, config)).toBe(
      'Bienvenido Mateo Morales al Plan Mensual Full, quedan 12 días'
    );
    expect(
      formatAccessAnnouncement({ ...baseGrantedResult, decision: 'OFFLINE_OPTIMISTIC' }, config)
    ).toBe('Bienvenido Mateo Morales al Plan Mensual Full, quedan 12 días');
    expect(
      formatAccessAnnouncement({ ...baseGrantedResult, decision: 'GRANTED_GRACE', daysRemaining: 2 }, config)
    ).toBe('Atención Mateo Morales, período de gracia (2 días)');
    expect(
      formatAccessAnnouncement({ ...baseGrantedResult, decision: 'DENIED', customerName: null }, config)
    ).toBe('Acceso denegado para Socio');
  });

  it('announce respeta modo SILENT y flag muted=true sin emitir pitido ni voz', () => {
    const service = TestBed.inject(AccessAudioService);
    const beepSpy = vi.spyOn(service, 'playBeep');
    const speakSpy = vi.spyOn(service, 'speak');

    service.announce(baseGrantedResult, { ...DEFAULT_ACCESS_AUDIO_CONFIG, mode: 'SILENT' });
    service.announce(baseGrantedResult, DEFAULT_ACCESS_AUDIO_CONFIG, { muted: true });

    expect(beepSpy).not.toHaveBeenCalled();
    expect(speakSpy).not.toHaveBeenCalled();
  });

  it('announce ejecuta pitido y síntesis de voz en modo BEEP_AND_SPEECH y cancela locución previa', () => {
    const cancelSpy = vi.fn();
    const speakSpy = vi.fn();
    Object.defineProperty(window, 'speechSynthesis', {
      configurable: true,
      writable: true,
      value: { cancel: cancelSpy, speak: speakSpy },
    });
    class FakeUtterance {
      lang = '';
      rate = 1;
      constructor(public text: string) {}
    }
    (globalThis as { SpeechSynthesisUtterance?: typeof SpeechSynthesisUtterance }).SpeechSynthesisUtterance =
      FakeUtterance as unknown as typeof SpeechSynthesisUtterance;

    const startSpy = vi.fn();
    const stopSpy = vi.fn();
    Object.defineProperty(window, 'AudioContext', {
      configurable: true,
      writable: true,
      value: class {
        currentTime = 0;
        destination = {};
        createOscillator() {
          return { type: 'sine', frequency: { value: 0 }, connect: vi.fn(), start: startSpy, stop: stopSpy };
        }
        createGain() {
          return { gain: { value: 0 }, connect: vi.fn() };
        }
      },
    });

    const service = TestBed.inject(AccessAudioService);
    service.announce(baseGrantedResult, { ...DEFAULT_ACCESS_AUDIO_CONFIG, mode: 'BEEP_AND_SPEECH' });

    expect(startSpy).toHaveBeenCalledTimes(1);
    expect(cancelSpy).toHaveBeenCalledTimes(1);
    expect(speakSpy).toHaveBeenCalledTimes(1);
    const spoken = speakSpy.mock.calls[0][0] as FakeUtterance;
    expect(spoken.text).toBe('Bienvenido Mateo Morales');
    expect(spoken.lang).toBe('es-BO');
  });

  it('announce en modo SPEECH_ONLY hace fallback a pitido cuando window.speechSynthesis no está disponible', () => {
    Object.defineProperty(window, 'speechSynthesis', {
      configurable: true,
      writable: true,
      value: undefined,
    });
    const service = TestBed.inject(AccessAudioService);
    const beepSpy = vi.spyOn(service, 'playBeep').mockImplementation(() => undefined);

    service.announce({ ...baseGrantedResult, decision: 'DENIED' }, { ...DEFAULT_ACCESS_AUDIO_CONFIG, mode: 'SPEECH_ONLY' });

    expect(beepSpy).toHaveBeenCalledWith(false);
  });
});
