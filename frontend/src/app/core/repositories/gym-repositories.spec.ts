import { TestBed } from '@angular/core/testing';
import { RestaurantPosDb } from '../db/app.database';
import { CachedCustomerEntity, PendingAttendanceEntity } from '../models/gym.models';
import { APP_DATABASE } from './app-database.token';
import { LocalAttendanceRepository } from './local-attendance.repository';
import { LocalCustomerRepository } from './local-customer.repository';

function createGymMockDb(): RestaurantPosDb {
  const cachedCustomers: CachedCustomerEntity[] = [];
  const pendingAttendanceLogs: PendingAttendanceEntity[] = [];
  let nextLocalId = 1;

  return {
    cachedCustomers: {
      where(field: keyof CachedCustomerEntity) {
        return {
          equals(value: string) {
            return {
              async toArray() {
                return cachedCustomers.filter((item) => item[field] === value);
              },
              async primaryKeys() {
                return cachedCustomers
                  .filter((item) => item[field] === value)
                  .map((item) => item.id);
              },
            };
          },
        };
      },
      async bulkDelete(ids: string[]) {
        for (let i = cachedCustomers.length - 1; i >= 0; i--) {
          if (ids.includes(cachedCustomers[i].id)) {
            cachedCustomers.splice(i, 1);
          }
        }
      },
      async bulkPut(items: CachedCustomerEntity[]) {
        for (const item of items) {
          const idx = cachedCustomers.findIndex((c) => c.id === item.id);
          if (idx >= 0) {
            cachedCustomers[idx] = { ...item };
          } else {
            cachedCustomers.push({ ...item });
          }
        }
      },
      async put(item: CachedCustomerEntity) {
        const idx = cachedCustomers.findIndex((c) => c.id === item.id);
        if (idx >= 0) {
          cachedCustomers[idx] = { ...item };
        } else {
          cachedCustomers.push({ ...item });
        }
        return item.id;
      },
      async clear() {
        cachedCustomers.length = 0;
      },
    },
    pendingAttendanceLogs: {
      where(field: keyof PendingAttendanceEntity) {
        return {
          equals(value: string) {
            return {
              async toArray() {
                return pendingAttendanceLogs.filter((row) => row[field] === value);
              },
              async first() {
                return pendingAttendanceLogs.find((row) => row[field] === value);
              },
            };
          },
        };
      },
      async add(row: PendingAttendanceEntity) {
        const localId = nextLocalId++;
        pendingAttendanceLogs.push({ ...row, localId });
        return localId;
      },
      async update(localId: number, patch: Partial<PendingAttendanceEntity>) {
        const found = pendingAttendanceLogs.find((row) => row.localId === localId);
        if (!found) return 0;
        Object.assign(found, patch);
        return 1;
      },
      async bulkDelete(keys: number[]) {
        for (let i = pendingAttendanceLogs.length - 1; i >= 0; i--) {
          const id = pendingAttendanceLogs[i].localId;
          if (id != null && keys.includes(id)) {
            pendingAttendanceLogs.splice(i, 1);
          }
        }
      },
    },
  } as unknown as RestaurantPosDb;
}

describe('Gym DAL Repositories (Dexie v5)', () => {
  let customerRepo: LocalCustomerRepository;
  let attendanceRepo: LocalAttendanceRepository;

  beforeEach(() => {
    const db = createGymMockDb();
    TestBed.configureTestingModule({
      providers: [{ provide: APP_DATABASE, useValue: db }],
    });
    customerRepo = TestBed.inject(LocalCustomerRepository);
    attendanceRepo = TestBed.inject(LocalAttendanceRepository);
  });

  it('aisla directorio de socios por tenant y busca por CI o nombre', async () => {
    await customerRepo.saveDirectory(
      [
        {
          id: 'c1',
          homeBranchId: 'b1',
          documentType: 'CI',
          documentNumber: '8392012',
          fullName: 'Mateo Morales',
          phone: '70001122',
          status: 'ACTIVE',
        },
        {
          id: 'c2',
          homeBranchId: 'b1',
          documentType: 'CI',
          documentNumber: '9988776',
          fullName: 'Lucia Vega',
          phone: '70003344',
          status: 'ACTIVE',
        },
      ],
      'tenant-a'
    );
    await customerRepo.saveDirectory(
      [
        {
          id: 'c3',
          homeBranchId: 'b2',
          documentType: 'CI',
          documentNumber: '8392012',
          fullName: 'Otro Tenant Socio',
          status: 'ACTIVE',
        },
      ],
      'tenant-b'
    );

    const byCi = await customerRepo.findByDocumentNumber('tenant-a', ' 8392012 ');
    expect(byCi?.id).toBe('c1');
    expect(byCi?.fullName).toBe('Mateo Morales');

    const byName = await customerRepo.searchCached('tenant-a', 'vega');
    expect(byName).toHaveLength(1);
    expect(byName[0].id).toBe('c2');

    const tenantBResults = await customerRepo.searchCached('tenant-b', '');
    expect(tenantBResults).toHaveLength(1);
    expect(tenantBResults[0].id).toBe('c3');
  });

  it('encola asistencias offline idempotentes por clientEventId y transiciona a SYNCED', async () => {
    const firstId = await attendanceRepo.enqueuePending({
      clientEventId: 'evt-1',
      tenantId: 'tenant-a',
      branchId: 'b1',
      customerId: 'c1',
      credentialType: 'OFFLINE_SYNC',
      credentialValue: '8392012',
      checkedInAt: '2026-11-27T12:00:00Z',
      syncStatus: 'PENDING',
    });
    const duplicateId = await attendanceRepo.enqueuePending({
      clientEventId: 'evt-1',
      tenantId: 'tenant-a',
      branchId: 'b1',
      customerId: 'c1',
      credentialType: 'OFFLINE_SYNC',
      credentialValue: '8392012',
      checkedInAt: '2026-11-27T12:00:00Z',
      syncStatus: 'PENDING',
    });

    expect(duplicateId).toBe(firstId);
    expect(await attendanceRepo.getPendingCount('tenant-a', 'b1')).toBe(1);
    expect(await attendanceRepo.getPendingCount('tenant-a', 'b2')).toBe(0);

    await attendanceRepo.markStatus(firstId, 'SYNCED', 'OFFLINE_OPTIMISTIC');
    expect(await attendanceRepo.getPendingCount('tenant-a', 'b1')).toBe(0);
  });
});
