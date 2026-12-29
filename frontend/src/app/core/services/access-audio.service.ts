import { Injectable } from '@angular/core';
import { CheckInResultDto } from '../models/gym.models';

export type AccessAudioMode = 'SILENT' | 'BEEP_ONLY' | 'SPEECH_ONLY' | 'BEEP_AND_SPEECH';

export interface AccessAudioConfig {
  mode: AccessAudioMode;
  grantedTemplate: string;
  graceTemplate: string;
  deniedTemplate: string;
  receptionAudioEnabled: boolean;
}

export interface ParameterLike {
  key: string;
  defaultValue?: string | null;
  effectiveValue?: string | null;
}

export const DEFAULT_ACCESS_AUDIO_CONFIG: AccessAudioConfig = {
  mode: 'BEEP_AND_SPEECH',
  grantedTemplate: 'Bienvenido {nombre}',
  graceTemplate: 'Bienvenido {nombre}, tu plan está en período de gracia',
  deniedTemplate: 'Acceso denegado, pase por recepción',
  receptionAudioEnabled: false,
};

const VALID_MODES = new Set<AccessAudioMode>([
  'SILENT',
  'BEEP_ONLY',
  'SPEECH_ONLY',
  'BEEP_AND_SPEECH',
]);

function readParamValue(params: readonly ParameterLike[] | null | undefined, key: string): string | null {
  const found = (params ?? []).find((p) => p.key === key);
  const raw = found?.effectiveValue ?? found?.defaultValue;
  return raw !== undefined && raw !== null ? String(raw).trim() : null;
}

export function parseAccessAudioConfig(params?: readonly ParameterLike[] | null): AccessAudioConfig {
  const modeRaw = (readParamValue(params, 'gym.access_audio_mode') || '').toUpperCase() as AccessAudioMode;
  const mode = VALID_MODES.has(modeRaw) ? modeRaw : DEFAULT_ACCESS_AUDIO_CONFIG.mode;

  const grantedTemplate =
    readParamValue(params, 'gym.access_speech_granted_template') ||
    DEFAULT_ACCESS_AUDIO_CONFIG.grantedTemplate;
  const graceTemplate =
    readParamValue(params, 'gym.access_speech_grace_template') ||
    DEFAULT_ACCESS_AUDIO_CONFIG.graceTemplate;
  const deniedTemplate =
    readParamValue(params, 'gym.access_speech_denied_template') ||
    DEFAULT_ACCESS_AUDIO_CONFIG.deniedTemplate;
  const receptionRaw = readParamValue(params, 'gym.access_reception_audio_enabled');
  const receptionAudioEnabled =
    receptionRaw !== null
      ? receptionRaw.toLowerCase() === 'true'
      : DEFAULT_ACCESS_AUDIO_CONFIG.receptionAudioEnabled;

  return {
    mode,
    grantedTemplate,
    graceTemplate,
    deniedTemplate,
    receptionAudioEnabled,
  };
}

export function formatAccessAnnouncement(result: CheckInResultDto, config: AccessAudioConfig): string {
  const template =
    result.decision === 'DENIED'
      ? config.deniedTemplate
      : result.decision === 'GRANTED_GRACE'
        ? config.graceTemplate
        : config.grantedTemplate;

  const customerName = result.customerName?.trim() || 'Socio';
  const planName = result.planName?.trim() || 'tu plan';
  const days = String(Math.max(0, Number(result.daysRemaining ?? 0)));

  return template
    .replace(/\{nombre\}/gi, customerName)
    .replace(/\{plan\}/gi, planName)
    .replace(/\{dias\}/gi, days)
    .trim();
}

@Injectable({
  providedIn: 'root',
})
export class AccessAudioService {
  announce(
    result: CheckInResultDto,
    config: AccessAudioConfig = DEFAULT_ACCESS_AUDIO_CONFIG,
    options?: { muted?: boolean; lang?: string }
  ): void {
    if (options?.muted || config.mode === 'SILENT') {
      return;
    }

    const positive = result.decision !== 'DENIED';
    const wantsBeep = config.mode === 'BEEP_ONLY' || config.mode === 'BEEP_AND_SPEECH';
    const wantsSpeech = config.mode === 'SPEECH_ONLY' || config.mode === 'BEEP_AND_SPEECH';

    if (wantsBeep) {
      this.playBeep(positive);
    }

    if (wantsSpeech) {
      const spokenText = formatAccessAnnouncement(result, config);
      const spoke = spokenText ? this.speak(spokenText, options?.lang) : false;
      if (!spoke && !wantsBeep) {
        this.playBeep(positive);
      }
    }
  }

  playBeep(positive: boolean): void {
    if (typeof window === 'undefined') {
      return;
    }
    const AudioCtx = window.AudioContext;
    if (!AudioCtx) {
      return;
    }
    try {
      const ctx = new AudioCtx();
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.value = positive ? 880 : 240;
      gain.gain.value = 0.08;
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start();
      osc.stop(ctx.currentTime + (positive ? 0.16 : 0.3));
    } catch {
      // Ignorar bloqueo de autoplay si no hubo gesto previo
    }
  }

  speak(text: string, lang = 'es-BO'): boolean {
    const clean = text.trim();
    if (!clean || typeof window === 'undefined') {
      return false;
    }
    const synth = window.speechSynthesis;
    const UtteranceCtor = (globalThis as { SpeechSynthesisUtterance?: typeof SpeechSynthesisUtterance })
      .SpeechSynthesisUtterance;
    if (!synth || typeof synth.speak !== 'function' || !UtteranceCtor) {
      return false;
    }
    try {
      if (typeof synth.cancel === 'function') {
        synth.cancel();
      }
      const utterance = new UtteranceCtor(clean);
      utterance.lang = lang;
      utterance.rate = 1;
      synth.speak(utterance);
      return true;
    } catch {
      return false;
    }
  }
}
