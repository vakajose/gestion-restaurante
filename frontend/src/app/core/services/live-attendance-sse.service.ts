import { Injectable, OnDestroy, inject, signal } from '@angular/core';
import { AccessCheckInRecordedEvent, AttendanceLogDto } from '../models/gym.models';
import { AuthService } from './auth.service';
import { getRuntimeApiBaseUrl } from '../config/runtime-env';

export type SseConnectionState = 'idle' | 'connecting' | 'connected' | 'reconnecting' | 'error';

const MAX_FEED_EVENTS = 40;
const BASE_BACKOFF_MS = 1000;
const MAX_BACKOFF_MS = 15000;

/**
 * Cliente SSE autenticado basado en fetch() ReadableStream (Bearer Header en RAM,
 * nunca token en URL) con reconexión automática con backoff exponencial.
 */
@Injectable({
  providedIn: 'root',
})
export class LiveAttendanceSseService implements OnDestroy {
  private readonly authService = inject(AuthService);

  readonly events = signal<AccessCheckInRecordedEvent[]>([]);
  readonly connectionState = signal<SseConnectionState>('idle');
  readonly lastError = signal<string | null>(null);

  private abortController: AbortController | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private reconnectAttempts = 0;
  private currentBranchId: string | null = null;
  private manuallyStopped = false;

  connect(branchId?: string | null): void {
    const normalizedBranch = branchId || null;
    if (this.abortController && this.currentBranchId === normalizedBranch) {
      return;
    }

    this.disconnect();
    this.manuallyStopped = false;
    this.currentBranchId = normalizedBranch;
    this.reconnectAttempts = 0;
    void this.openStream();
  }

  disconnect(): void {
    this.manuallyStopped = true;
    this.clearReconnectTimer();
    if (this.abortController) {
      this.abortController.abort();
      this.abortController = null;
    }
    this.connectionState.set('idle');
  }

  seedFromLogs(logs: AttendanceLogDto[]): void {
    const mapped: AccessCheckInRecordedEvent[] = logs.map((l) => ({
      logId: l.id,
      tenantId: l.tenantId,
      branchId: l.branchId,
      customerId: l.customerId ?? null,
      customerName: l.customerName ?? 'Socio sin identificar',
      customerPhotoUrl: l.customerPhotoUrl ?? null,
      credentialType: l.credentialType,
      credentialTypeLabel: l.credentialTypeLabel,
      decision: l.decision,
      decisionLabel: l.decisionLabel,
      denialReason: l.denialReason ?? null,
      denialReasonLabel: l.denialReasonLabel ?? null,
      planName: l.planName ?? null,
      daysRemaining: 0,
      remainingSessions: null,
      checkedInAt: l.checkedInAt,
    }));
    this.events.set(mapped.slice(0, MAX_FEED_EVENTS));
  }

  pushEvent(event: AccessCheckInRecordedEvent): void {
    this.events.update((current) => {
      const filtered = event.logId
        ? current.filter((item) => item.logId !== event.logId)
        : current;
      return [event, ...filtered].slice(0, MAX_FEED_EVENTS);
    });
  }

  ngOnDestroy(): void {
    this.disconnect();
  }

  private async openStream(): Promise<void> {
    if (this.manuallyStopped) {
      return;
    }

    const token = this.authService.token();
    if (!token) {
      this.connectionState.set('error');
      this.lastError.set('Sesión no autenticada para stream en vivo.');
      return;
    }

    this.abortController = new AbortController();
    this.connectionState.set(this.reconnectAttempts > 0 ? 'reconnecting' : 'connecting');
    this.lastError.set(null);

    const apiBase = getRuntimeApiBaseUrl();
    const query = this.currentBranchId
      ? `?branchId=${encodeURIComponent(this.currentBranchId)}`
      : '';
    const url = `${apiBase}/api/v1/access/live-stream${query}`;

    try {
      const response = await fetch(url, {
        method: 'GET',
        headers: {
          Authorization: `Bearer ${token}`,
          Accept: 'text/event-stream',
          'Cache-Control': 'no-cache',
        },
        signal: this.abortController.signal,
      });

      if (!response.ok || !response.body) {
        throw new Error(`HTTP ${response.status} al conectar con live-stream`);
      }

      this.connectionState.set('connected');
      this.reconnectAttempts = 0;

      const reader = response.body.getReader();
      const decoder = new TextDecoder('utf-8');
      let buffer = '';

      while (!this.manuallyStopped) {
        const { done, value } = await reader.read();
        if (done) {
          break;
        }
        buffer += decoder.decode(value, { stream: true }).replace(/\r\n?/g, '\n');
        const frames = buffer.split('\n\n');
        buffer = frames.pop() ?? '';
        for (const frame of frames) {
          this.handleSseFrame(frame);
        }
      }

      if (!this.manuallyStopped) {
        this.scheduleReconnect();
      }
    } catch (err) {
      if (this.manuallyStopped || (err instanceof Error && err.name === 'AbortError')) {
        return;
      }
      this.lastError.set(err instanceof Error ? err.message : 'Conexión SSE interrumpida');
      this.scheduleReconnect();
    }
  }

  private handleSseFrame(rawFrame: string): void {
    const trimmed = rawFrame.trim();
    if (!trimmed) {
      return;
    }

    let eventName = 'message';
    const dataLines: string[] = [];

    for (const line of trimmed.split('\n')) {
      if (line.startsWith(':')) {
        continue;
      }
      if (line.startsWith('event:')) {
        eventName = line.slice(6).trim();
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).trimStart());
      }
    }

    if (dataLines.length === 0) {
      return;
    }

    const payloadText = dataLines.join('\n');
    if (eventName === 'checkin') {
      try {
        const parsed = JSON.parse(payloadText) as AccessCheckInRecordedEvent;
        this.pushEvent(parsed);
      } catch {
        // Ignorar trama malformada sin romper la suscripción activa
      }
    }
  }

  private scheduleReconnect(): void {
    if (this.manuallyStopped) {
      return;
    }
    this.clearReconnectTimer();
    const delayMs = Math.min(MAX_BACKOFF_MS, BASE_BACKOFF_MS * Math.pow(2, this.reconnectAttempts));
    this.reconnectAttempts += 1;
    this.connectionState.set('reconnecting');
    this.reconnectTimer = setTimeout(() => {
      void this.openStream();
    }, delayMs);
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer !== null) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }
}
