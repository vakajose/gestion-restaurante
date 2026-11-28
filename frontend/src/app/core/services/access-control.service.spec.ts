import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { firstValueFrom } from 'rxjs';
import { AccessControlService } from './access-control.service';
import { AuthService } from './auth.service';
import { BranchContextService } from './branch-context.service';
import { LocalAttendanceRepository } from '../repositories/local-attendance.repository';
import { LocalCustomerRepository } from '../repositories/local-customer.repository';
import { PendingAttendanceEntity } from '../models/gym.models';

describe('AccessControlService (N2 Contingencia Offline & Sync)', () => {
  let service: AccessControlService;
  let httpMock: HttpTestingController;
  let pendingStore: PendingAttendanceEntity[];

  beforeEach(() => {
    pendingStore = [];
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        AccessControlService,
        {
          provide: AuthService,
          useValue: {
            currentUser: () => ({ id: 'u1', tenantId: 't1', branchId: 'b1' }),
          },
        },
        {
          provide: BranchContextService,
          useValue: {
            activeBranchId: () => 'b1',
          },
        },
        {
          provide: LocalCustomerRepository,
          useValue: {
            async findByDocumentNumber(_tenantId: string, ci: string) {
              return ci === '8392012'
                ? { id: 'cust-1', fullName: 'Mateo Morales', photoUrl: '/uploads/customers/m.webp' }
                : undefined;
            },
          },
        },
        {
          provide: LocalAttendanceRepository,
          useValue: {
            async enqueuePending(entry: Omit<PendingAttendanceEntity, 'localId'>) {
              const localId = pendingStore.length + 1;
              pendingStore.push({ ...entry, localId });
              return localId;
            },
            async getPending() {
              return pendingStore.filter((p) => p.syncStatus === 'PENDING');
            },
            async getPendingCount() {
              return pendingStore.filter((p) => p.syncStatus === 'PENDING').length;
            },
            async markStatus(localId: number, syncStatus: 'PENDING' | 'SYNCED' | 'FAILED') {
              const item = pendingStore.find((p) => p.localId === localId);
              if (item) item.syncStatus = syncStatus;
              return item ? 1 : 0;
            },
          },
        },
      ],
    });

    service = TestBed.inject(AccessControlService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('ante HTTP 503 encola asistencia offline con cliente local resuelto y sincroniza luego vía batch', async () => {
    const checkInPromise = service.checkInWithOfflineFallback('CI', '8392012');

    const req = httpMock.expectOne('/api/v1/access/check-in');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.credentialType).toBe('CI');
    expect(req.request.body.credentialValue).toBe('8392012');
    req.flush({ message: 'Service Unavailable' }, { status: 503, statusText: 'Service Unavailable' });

    const fallbackRes = await checkInPromise;
    expect(fallbackRes.decision).toBe('OFFLINE_OPTIMISTIC');
    expect(fallbackRes.customerName).toBe('Mateo Morales');
    expect(service.pendingSyncCount()).toBe(1);
    expect(pendingStore[0].credentialType).toBe('OFFLINE_SYNC');

    const syncPromise = service.syncPendingAttendance();
    await new Promise((r) => setTimeout(r, 0));
    const syncReq = httpMock.expectOne('/api/v1/access/check-in/sync-offline');
    expect(syncReq.request.method).toBe('POST');
    expect(syncReq.request.body.events).toHaveLength(1);
    expect(syncReq.request.body.events[0].customerId).toBe('cust-1');
    syncReq.flush({
      totalReceived: 1,
      totalProcessed: 1,
      syncedResults: [
        {
          logId: 'log-99',
          decision: 'OFFLINE_OPTIMISTIC',
          message: 'Conciliado',
          customerId: 'cust-1',
          customerName: 'Mateo Morales',
          daysRemaining: 0,
          expiringSoon: false,
          checkedInAt: pendingStore[0].checkedInAt,
        },
      ],
    });

    const syncResult = await syncPromise;
    expect(syncResult.totalProcessed).toBe(1);
    expect(service.pendingSyncCount()).toBe(0);
    expect(pendingStore[0].syncStatus).toBe('SYNCED');
  });

  it('propagará errores HTTP 4xx sin enmascararlos como caída offline', async () => {
    const checkInPromise = service.checkInWithOfflineFallback('QR_CAMERA', 'INVALID');
    const req = httpMock.expectOne('/api/v1/access/check-in');
    req.flush({ message: 'Bad Request' }, { status: 400, statusText: 'Bad Request' });

    await expect(checkInPromise).rejects.toMatchObject({ status: 400 });
    expect(service.pendingSyncCount()).toBe(0);
    expect(pendingStore).toHaveLength(0);
  });

  it('usa Observable getTodayGrantedCount correctamente', async () => {
    const countPromise = firstValueFrom(service.getTodayGrantedCount('b1'));
    const req = httpMock.expectOne('/api/v1/access/logs/today-count?branchId=b1');
    req.flush({ count: 14 });
    expect(await countPromise).toEqual({ count: 14 });
  });
});
