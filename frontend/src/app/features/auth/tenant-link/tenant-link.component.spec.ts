import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { TenantLinkComponent } from './tenant-link.component';
import { BOUND_TENANT_STORAGE_KEY, TenantBindingService } from '../tenant-binding.service';

describe('TenantLinkComponent', () => {
  let fixture: ComponentFixture<TenantLinkComponent>;
  let router: Router;
  let paramMapSubject: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  let tenantBindingSpy: {
    fetchPublicTenant: ReturnType<typeof vi.fn>;
    saveBoundTenant: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    localStorage.clear();
    paramMapSubject = new BehaviorSubject(convertToParamMap({ slug: 'pizzeria-napoli' }));

    tenantBindingSpy = {
      fetchPublicTenant: vi.fn(),
      saveBoundTenant: vi.fn((info) => {
        localStorage.setItem(BOUND_TENANT_STORAGE_KEY, JSON.stringify(info));
        return info;
      }),
    };

    await TestBed.configureTestingModule({
      imports: [TenantLinkComponent],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { paramMap: paramMapSubject.asObservable() },
        },
        { provide: TenantBindingService, useValue: tenantBindingSpy },
      ],
    }).compileComponents();

    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('debe consultar metadata pública, guardar tecton_bound_tenant en localStorage y redirigir a /login', () => {
    tenantBindingSpy.fetchPublicTenant.mockReturnValue(
      of({
        slug: 'pizzeria-napoli',
        commercialName: 'Pizzería Napoli',
        logoUrl: 'https://cdn.example.com/napoli.png',
        active: true,
      })
    );

    fixture = TestBed.createComponent(TenantLinkComponent);
    fixture.detectChanges();

    expect(tenantBindingSpy.fetchPublicTenant).toHaveBeenCalledWith('pizzeria-napoli');
    expect(tenantBindingSpy.saveBoundTenant).toHaveBeenCalledWith({
      slug: 'pizzeria-napoli',
      commercialName: 'Pizzería Napoli',
      logoUrl: 'https://cdn.example.com/napoli.png',
    });

    const stored = JSON.parse(localStorage.getItem(BOUND_TENANT_STORAGE_KEY) || '{}');
    expect(stored).toEqual({
      slug: 'pizzeria-napoli',
      commercialName: 'Pizzería Napoli',
      logoUrl: 'https://cdn.example.com/napoli.png',
    });
    expect(router.navigate).toHaveBeenCalledWith(['/login'], { replaceUrl: true });
  });

  it('debe mostrar estado de error con enlace al login manual si el tenant no existe (404)', () => {
    tenantBindingSpy.fetchPublicTenant.mockReturnValue(throwError(() => ({ status: 404 })));

    fixture = TestBed.createComponent(TenantLinkComponent);
    fixture.detectChanges();

    expect(localStorage.getItem(BOUND_TENANT_STORAGE_KEY)).toBeNull();
    expect(router.navigate).not.toHaveBeenCalled();

    const errorTitle = fixture.nativeElement.querySelector('[data-testid="tenant-link-error-title"]');
    const manualBtn = fixture.nativeElement.querySelector('[data-testid="tenant-link-manual-login-btn"]');
    expect(errorTitle?.textContent).toContain('Enlace de empresa no disponible');
    expect(manualBtn).toBeTruthy();
  });
});
