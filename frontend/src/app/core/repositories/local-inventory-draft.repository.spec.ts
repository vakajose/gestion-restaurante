import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { APP_DATABASE } from './app-database.token';
import { LocalInventoryDraftRepository } from './local-inventory-draft.repository';
import { LocalInventoryDraftEntity } from '../db/app.database';

describe('LocalInventoryDraftRepository', () => {
  let store: Map<string, LocalInventoryDraftEntity>;
  let repo: LocalInventoryDraftRepository;

  beforeEach(() => {
    store = new Map<string, LocalInventoryDraftEntity>();
    const fakeDb = {
      inventoryDrafts: {
        put: async (entity: LocalInventoryDraftEntity) => {
          store.set(entity.id, entity);
          return entity.id;
        },
        get: async (id: string) => store.get(id),
        delete: async (id: string) => {
          store.delete(id);
        },
      },
    };
    TestBed.configureTestingModule({
      providers: [
        LocalInventoryDraftRepository,
        { provide: APP_DATABASE, useValue: fakeDb },
      ],
    });
    repo = TestBed.inject(LocalInventoryDraftRepository);
  });

  it('persiste, recupera y limpia borradores aislados por tenant, sucursal y tipo', async () => {
    await repo.saveDraft('t1', 'b1', 'BULK_ONBOARDING', [{ name: 'Whey' }], 1);
    await repo.saveDraft('t1', 'b2', 'BULK_ONBOARDING', [{ name: 'Creatina' }], 1);
    await repo.saveDraft('t2', 'b1', 'BULK_ONBOARDING', [{ name: 'Agua' }], 1);

    const t1b1 = await repo.loadDraft<{ name: string }[]>('t1', 'b1', 'BULK_ONBOARDING');
    const t1b2 = await repo.loadDraft<{ name: string }[]>('t1', 'b2', 'BULK_ONBOARDING');
    const t2b1 = await repo.loadDraft<{ name: string }[]>('t2', 'b1', 'BULK_ONBOARDING');

    expect(t1b1?.payload[0].name).toBe('Whey');
    expect(t1b2?.payload[0].name).toBe('Creatina');
    expect(t2b1?.payload[0].name).toBe('Agua');

    await repo.clearDraft('t1', 'b1', 'BULK_ONBOARDING');
    expect(await repo.loadDraft('t1', 'b1', 'BULK_ONBOARDING')).toBeNull();
    expect(await repo.loadDraft('t1', 'b2', 'BULK_ONBOARDING')).not.toBeNull();
  });

  it('descarta automáticamente un borrador con JSON corrupto', async () => {
    store.set('t1:b1:PHYSICAL_COUNT', {
      id: 't1:b1:PHYSICAL_COUNT',
      tenantId: 't1',
      branchId: 'b1',
      draftType: 'PHYSICAL_COUNT',
      payloadJson: '{invalid',
      rowCount: 3,
      updatedAt: new Date().toISOString(),
    });

    const loaded = await repo.loadDraft('t1', 'b1', 'PHYSICAL_COUNT');
    expect(loaded).toBeNull();
    expect(store.has('t1:b1:PHYSICAL_COUNT')).toBe(false);
  });
});
