import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { AuthService } from './auth.service';
import { LiveAttendanceSseService } from './live-attendance-sse.service';

describe('LiveAttendanceSseService (N1 Behavioral)', () => {
  let service: LiveAttendanceSseService;
  let mockToken: string | null;

  beforeEach(() => {
    mockToken = 'jwt-token-ram-123';
    TestBed.configureTestingModule({
      providers: [
        LiveAttendanceSseService,
        {
          provide: AuthService,
          useValue: {
            token: () => mockToken,
          },
        },
      ],
    });
    service = TestBed.inject(LiveAttendanceSseService);
  });

  afterEach(() => {
    service.disconnect();
    vi.restoreAllMocks();
  });

  it('envía Bearer token en header (no en URL) y parsea eventos checkin segmentados en chunks', async () => {
    const encoder = new TextEncoder();
    const chunk1 =
      'event: connected\ndata: {"status":"ok"}\n\nevent: checkin\ndata: {"logId":"log-1","tenantId":"t1","branchId":"b1",';
    const chunk2 =
      '"customerId":"c1","customerName":"Ana Gómez","credentialType":"QR_CAMERA","decision":"GRANTED","planName":"Mensual Full","daysRemaining":20,"checkedInAt":"2026-11-27T14:00:00Z"}\n\n';

    let readIndex = 0;
    const fakeStream = new ReadableStream<Uint8Array>({
      pull(controller) {
        if (readIndex === 0) {
          controller.enqueue(encoder.encode(chunk1));
          readIndex++;
        } else if (readIndex === 1) {
          controller.enqueue(encoder.encode(chunk2));
          readIndex++;
        } else {
          // Terminar lectura limpiamente tras desconexión simulada
          service.disconnect();
          controller.close();
        }
      },
    });

    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      new Response(fakeStream, {
        status: 200,
        headers: { 'Content-Type': 'text/event-stream' },
      })
    );

    service.connect('branch-xyz');

    await vi.waitFor(() => {
      expect(service.events()).toHaveLength(1);
    });

    const [calledUrl, calledInit] = fetchSpy.mock.calls[0];
    expect(String(calledUrl)).toBe('/api/v1/access/live-stream?branchId=branch-xyz');
    expect(String(calledUrl)).not.toContain('jwt-token-ram-123');
    expect((calledInit?.headers as Record<string, string>)['Authorization']).toBe(
      'Bearer jwt-token-ram-123'
    );
    expect(service.events()[0].customerName).toBe('Ana Gómez');
    expect(service.events()[0].decision).toBe('GRANTED');
  });

  it('conserva decisionLabel, denialReasonLabel y credentialTypeLabel al hidratar desde logs (SSOT)', () => {
    service.seedFromLogs([
      {
        id: 'log-den-1',
        tenantId: 't1',
        branchId: 'b1',
        customerName: 'Carlos Test',
        credentialType: 'CI',
        credentialTypeLabel: 'Carnet (CI)',
        decision: 'DENIED',
        decisionLabel: 'Denegado',
        denialReason: 'NO_SUBSCRIPTIONS',
        denialReasonLabel: 'Sin suscripción vigente',
        checkedInAt: '2026-12-17T15:00:00Z',
      },
    ]);
    expect(service.events()[0].decisionLabel).toBe('Denegado');
    expect(service.events()[0].denialReasonLabel).toBe('Sin suscripción vigente');
    expect(service.events()[0].credentialTypeLabel).toBe('Carnet (CI)');
  });

  it('entra en estado error si no existe token en RAM', () => {
    mockToken = null;
    const fetchSpy = vi.spyOn(globalThis, 'fetch');

    service.connect('b1');

    expect(service.connectionState()).toBe('error');
    expect(fetchSpy).not.toHaveBeenCalled();
  });
});
