import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { RecycleBinService } from './recycle-bin.service';
import { RecycleBinItemDto, RecycleBinRestoreResponse } from '../models/lifecycle.models';

describe('RecycleBinService (TASK-1044)', () => {
  let service: RecycleBinService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(RecycleBinService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('consulta /api/v1/company/recycle-bin enviando filtros opcionales module, entityType y q', () => {
    const mockResponse: RecycleBinItemDto[] = [
      {
        module: 'CATALOG',
        moduleLabel: 'Catálogo',
        entityType: 'DISH',
        entityTypeLabel: 'Vendible / Producto',
        id: 'dish-1',
        code: 'PLT-001',
        name: 'Tacos al Pastor',
        contextLabel: 'Principales',
        deletedAt: '2026-12-16T15:00:00Z',
        deletedBy: 'user-1',
        deletedByName: 'Elena Admin',
        restorable: true,
        restoreConflictReason: null,
      },
    ];

    service.getItems({ module: 'CATALOG', entityType: 'DISH', q: 'Tacos' }).subscribe((items) => {
      expect(items).toEqual(mockResponse);
    });

    const req = httpMock.expectOne('/api/v1/company/recycle-bin?module=CATALOG&entityType=DISH&q=Tacos');
    expect(req.request.method).toBe('GET');
    req.flush(mockResponse);
  });

  it('ejecuta POST /api/v1/company/recycle-bin/{entityType}/{id}/restore al restaurar', () => {
    const mockRestore: RecycleBinRestoreResponse = {
      entityType: 'CATEGORY',
      id: 'cat-9',
      restored: true,
      message: 'Registro restaurado en estado pausado.',
    };

    service.restoreItem('CATEGORY', 'cat-9').subscribe((res) => {
      expect(res).toEqual(mockRestore);
    });

    const req = httpMock.expectOne('/api/v1/company/recycle-bin/CATEGORY/cat-9/restore');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({});
    req.flush(mockRestore);
  });
});
