import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AppVersionService } from './app-version.service';

describe('AppVersionService', () => {
  let service: AppVersionService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AppVersionService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('debe consultar /api/v1/public/version una sola vez y formatear la etiqueta', () => {
    service.ensureLoaded();
    service.ensureLoaded();

    const req = httpMock.expectOne('/api/v1/public/version');
    expect(req.request.headers.get('X-Skip-Error-Toast')).toBe('true');
    req.flush({ version: 'v1.0.0', commit: '272c0ae' });

    expect(service.label()).toBe('v1.0.0 · 272c0ae');
  });

  it('debe fallar en silencio si el backend no está disponible', () => {
    service.ensureLoaded();
    const req = httpMock.expectOne('/api/v1/public/version');
    req.error(new ProgressEvent('error'), { status: 0, statusText: 'Offline' });

    expect(service.versionInfo()).toBeNull();
    expect(service.label()).toBe('');
  });
});
