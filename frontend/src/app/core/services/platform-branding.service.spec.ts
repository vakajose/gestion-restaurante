import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Title } from '@angular/platform-browser';
import {
  DEFAULT_PLATFORM_BRAND_NAME,
  PlatformBrandingService,
} from './platform-branding.service';

describe('PlatformBrandingService', () => {
  let service: PlatformBrandingService;
  let httpTesting: HttpTestingController;
  let titleService: Title;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [PlatformBrandingService, provideHttpClient(), provideHttpClientTesting()],
    });

    service = TestBed.inject(PlatformBrandingService);
    httpTesting = TestBed.inject(HttpTestingController);
    titleService = TestBed.inject(Title);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('debe inicializar brandName y Title con fallback por defecto Tecton', () => {
    expect(service.brandName()).toBe(DEFAULT_PLATFORM_BRAND_NAME);
    expect(titleService.getTitle()).toBe('Tecton');
  });

  it('debe cargar GET /api/v1/public/platform/branding y actualizar signal y document.title', () => {
    let emitted = '';
    service.loadBranding().subscribe((name) => {
      emitted = name;
    });

    const req = httpTesting.expectOne('/api/v1/public/platform/branding');
    expect(req.request.method).toBe('GET');
    expect(req.request.headers.get('X-Skip-Error-Toast')).toBe('true');

    req.flush({ brandName: '  Tecton Gourmet  ' });

    expect(emitted).toBe('Tecton Gourmet');
    expect(service.brandName()).toBe('Tecton Gourmet');
    expect(titleService.getTitle()).toBe('Tecton Gourmet');
    expect(document.title).toBe('Tecton Gourmet');
  });

  it('debe conservar fallback Tecton cuando la respuesta es vacía o el servidor falla', () => {
    service.loadBranding().subscribe();
    const req1 = httpTesting.expectOne('/api/v1/public/platform/branding');
    req1.flush({ brandName: '   ' });
    expect(service.brandName()).toBe('Tecton');
    expect(titleService.getTitle()).toBe('Tecton');

    service.loadBranding().subscribe();
    const req2 = httpTesting.expectOne('/api/v1/public/platform/branding');
    req2.flush('Server Error', { status: 500, statusText: 'Internal Server Error' });
    expect(service.brandName()).toBe('Tecton');
    expect(titleService.getTitle()).toBe('Tecton');
  });
});
