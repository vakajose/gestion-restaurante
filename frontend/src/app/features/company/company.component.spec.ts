import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject, of } from 'rxjs';
import { CompanyComponent } from './company.component';
import { CompanyService } from '../../core/services/company.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { ThemeService } from '../../core/services/theme.service';
import { AuthService } from '../../core/services/auth.service';
import { RecycleBinService } from '../../core/services/recycle-bin.service';
import { UserService } from '../../core/services/user.service';
import { TenantDto, BranchDto } from '../../core/models/company.models';

describe('CompanyComponent', () => {
  let component: CompanyComponent;
  let fixture: ComponentFixture<CompanyComponent>;
  let companyServiceSpy: {
    getCompany: ReturnType<typeof vi.fn>;
    updateCompany: ReturnType<typeof vi.fn>;
    getBranches: ReturnType<typeof vi.fn>;
    createBranch: ReturnType<typeof vi.fn>;
    updateBranch: ReturnType<typeof vi.fn>;
    getBranchLifecycleImpact: ReturnType<typeof vi.fn>;
    toggleBranchStatus: ReturnType<typeof vi.fn>;
  };
  let branchContextServiceSpy: {
    loadBranches: ReturnType<typeof vi.fn>;
  };
  let userServiceSpy: {
    getUsers: ReturnType<typeof vi.fn>;
    getRoles: ReturnType<typeof vi.fn>;
    getPermissionsCatalog: ReturnType<typeof vi.fn>;
  };
  let queryParamSubject: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  let authService: AuthService;
  let router: Router;

  const mockTenant: TenantDto = {
    id: 'tenant-1',
    legalName: 'Restaurante Don Pollo',
    nitOrTaxId: '12345678',
    slug: 'don-pollo',
    isActive: true,
    createdAt: '2026-10-27T10:00:00Z',
    updatedAt: '2026-10-27T10:00:00Z',
  };

  const mockBranches: BranchDto[] = [
    {
      id: 'branch-1',
      tenantId: 'tenant-1',
      name: 'Sucursal Central',
      address: 'Av. 16 de Julio #1490',
      phone: '22440000',
      timezone: 'America/La_Paz',
      isActive: true,
      createdAt: '2026-10-27T10:00:00Z',
    },
  ];

  beforeEach(async () => {
    companyServiceSpy = {
      getCompany: vi.fn().mockReturnValue(of(mockTenant)),
      updateCompany: vi.fn(),
      getBranches: vi.fn().mockReturnValue(of(mockBranches)),
      createBranch: vi.fn(),
      updateBranch: vi.fn(),
      getBranchLifecycleImpact: vi.fn().mockReturnValue(of({
        entityType: 'BRANCH',
        entityId: 'branch-1',
        entityName: 'Sucursal Central',
        action: 'DISABLE',
        canProceed: true,
        blockers: [],
        strictDependents: [],
        compatibleDependents: [],
        warnings: ['Hay 1 usuario(s) activo(s) asignados a esta sucursal.'],
        availableResolutions: [],
        hasLinkedInventory: false,
      })),
      toggleBranchStatus: vi.fn(),
    };
    branchContextServiceSpy = {
      loadBranches: vi.fn().mockReturnValue(of(mockBranches)),
    };
    userServiceSpy = {
      getUsers: vi.fn().mockReturnValue(of([])),
      getRoles: vi.fn().mockReturnValue(of([])),
      getPermissionsCatalog: vi.fn().mockReturnValue(of([])),
    };
    queryParamSubject = new BehaviorSubject(convertToParamMap({}));

    await TestBed.configureTestingModule({
      imports: [CompanyComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        ThemeService,
        {
          provide: ActivatedRoute,
          useValue: {
            queryParamMap: queryParamSubject.asObservable(),
            get snapshot() {
              return { queryParamMap: queryParamSubject.value };
            },
          },
        },
        { provide: CompanyService, useValue: companyServiceSpy },
        { provide: BranchContextService, useValue: branchContextServiceSpy },
        { provide: UserService, useValue: userServiceSpy },
        {
          provide: RecycleBinService,
          useValue: { getItems: vi.fn().mockReturnValue(of([])), restoreItem: vi.fn() },
        },
      ],
    }).compileComponents();

    authService = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
    fixture = TestBed.createComponent(CompanyComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe crearse y cargar datos de empresa y sucursales en ngOnInit', () => {
    expect(component).toBeTruthy();
    expect(companyServiceSpy.getCompany).toHaveBeenCalled();
    expect(companyServiceSpy.getBranches).toHaveBeenCalled();
    expect(component.company()).toEqual(mockTenant);
    expect(component.branches()).toEqual(mockBranches);
    expect(component.companyForm.get('legalName')?.value).toBe('Restaurante Don Pollo');
    expect(component.companyForm.get('slug')?.value).toBe('don-pollo');
  });

  it('debe conmutar pestañas entre empresa y sucursales', () => {
    expect(component.activeTab()).toBe('company');
    component.activeTab.set('branches');
    expect(component.activeTab()).toBe('branches');
  });

  it('debe guardar cambios en los datos de la empresa', () => {
    companyServiceSpy.updateCompany.mockReturnValue(
      of({ ...mockTenant, legalName: 'Don Pollo Editado' })
    );

    component.companyForm.patchValue({
      legalName: 'Don Pollo Editado',
      nitOrTaxId: '12345678',
      slug: 'don-pollo',
    });

    component.saveCompany();

    expect(companyServiceSpy.updateCompany).toHaveBeenCalledWith({
      legalName: 'Don Pollo Editado',
      nitOrTaxId: '12345678',
      slug: 'don-pollo',
    });
    expect(component.message()?.type).toBe('success');
  });

  it('debe abrir modal para crear sucursal y persistir', () => {
    const newBranch: BranchDto = {
      id: 'branch-2',
      tenantId: 'tenant-1',
      name: 'Sucursal Calacoto',
      address: 'Calle 15',
      phone: '22790000',
      timezone: 'America/La_Paz',
      isActive: true,
      createdAt: '2026-10-27T10:00:00Z',
    };
    companyServiceSpy.createBranch.mockReturnValue(of(newBranch));

    component.openCreateBranchModal();
    expect(component.isBranchModalOpen()).toBe(true);
    expect(component.editingBranch()).toBeNull();

    component.branchForm.patchValue({
      name: 'Sucursal Calacoto',
      address: 'Calle 15',
      phone: '22790000',
      timezone: 'America/La_Paz',
    });

    component.saveBranch();

    expect(companyServiceSpy.createBranch).toHaveBeenCalledWith({
      name: 'Sucursal Calacoto',
      address: 'Calle 15',
      phone: '22790000',
      timezone: 'America/La_Paz',
    });
    expect(branchContextServiceSpy.loadBranches).toHaveBeenCalledTimes(1);
    expect(component.isBranchModalOpen()).toBe(false);
  });

  it('debe abrir modal para editar sucursal y refrescar el contexto global', () => {
    const updatedBranch = { ...mockBranches[0], name: 'Sucursal Central Editada' };
    companyServiceSpy.updateBranch.mockReturnValue(of(updatedBranch));

    component.openEditBranchModal(mockBranches[0]);
    component.branchForm.patchValue({ name: 'Sucursal Central Editada' });
    component.saveBranch();

    expect(companyServiceSpy.updateBranch).toHaveBeenCalledWith('branch-1', {
      name: 'Sucursal Central Editada',
      address: 'Av. 16 de Julio #1490',
      phone: '22440000',
      timezone: 'America/La_Paz',
      isActive: true,
    });
    expect(branchContextServiceSpy.loadBranches).toHaveBeenCalledTimes(1);
    expect(component.isBranchModalOpen()).toBe(false);
  });

  it('debe abrir auditoría previa antes de desactivar sucursal y confirmar cambio de estado (TASK-1046)', () => {
    const toggled = { ...mockBranches[0], isActive: false };
    companyServiceSpy.toggleBranchStatus.mockReturnValue(of(toggled));

    component.toggleBranchStatus(mockBranches[0]);

    expect(companyServiceSpy.getBranchLifecycleImpact).toHaveBeenCalledWith('branch-1');
    expect(component.isBranchLifecycleModalOpen()).toBe(true);
    expect(component.branchLifecycleImpact()?.warnings.length).toBe(1);
    expect(companyServiceSpy.toggleBranchStatus).not.toHaveBeenCalled();

    component.confirmBranchDisable();

    expect(companyServiceSpy.toggleBranchStatus).toHaveBeenCalledWith('branch-1', false);
    expect(branchContextServiceSpy.loadBranches).toHaveBeenCalledTimes(1);
    expect(component.branches()[0].isActive).toBe(false);
    expect(component.isBranchLifecycleModalOpen()).toBe(false);
  });

  it('debe renderizar la tarjeta compartible de acceso directo con URL y QR SVG (TASK-707 / PB-082)', () => {
    const accessCard = fixture.nativeElement.querySelector('[data-testid="tenant-access-card"]');
    const urlBox = fixture.nativeElement.querySelector('[data-testid="direct-access-url"]');
    const qrSvg = fixture.nativeElement.querySelector('[data-testid="tenant-qr-svg"]');
    const backupSlug = fixture.nativeElement.querySelector('[data-testid="backup-slug-value"]');

    expect(accessCard).toBeTruthy();
    expect(urlBox?.textContent).toContain('/t/don-pollo');
    expect(qrSvg).toBeTruthy();
    expect(backupSlug?.textContent).toContain('don-pollo');
  });

  describe('Consolidación por Pestañas y RBAC en /company (TASK-1050 / ADR-0040)', () => {
    it('expone las 5 pestañas para administrador y oculta pestañas sin permiso para roles delegados', () => {
      authService.currentUser.set({
        id: 'u-admin',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        username: 'admin',
        role: 'ADMIN_TENANT',
        permissions: ['*'],
      } as never);
      fixture.detectChanges();

      expect(component.visibleTabs().map((t) => t.tabKey)).toEqual([
        'company',
        'branches',
        'users',
        'roles',
        'trash',
      ]);
      expect(fixture.nativeElement.querySelector('[data-testid="company-tab-users"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="company-tab-roles"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="company-tab-trash"]')).toBeTruthy();

      authService.currentUser.set({
        id: 'u-hr',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        username: 'rrhh',
        role: 'CUSTOM_HR',
        permissions: ['users:read'],
      } as never);
      fixture.detectChanges();

      expect(component.visibleTabs().map((t) => t.tabKey)).toEqual(['users', 'roles']);
      expect(fixture.nativeElement.querySelector('[data-testid="company-tab-company"]')).toBeFalsy();
      expect(fixture.nativeElement.querySelector('[data-testid="company-tab-trash"]')).toBeFalsy();
    });

    it('sincroniza ?tab=roles, ?tab=users y ?tab=trash con el componente activo y actualiza URL al cambiar pestaña', () => {
      authService.currentUser.set({
        id: 'u-admin',
        tenantId: 'tenant-1',
        branchId: 'branch-1',
        username: 'admin',
        role: 'ADMIN_TENANT',
        permissions: ['*'],
      } as never);
      const navSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

      queryParamSubject.next(convertToParamMap({ tab: 'roles' }));
      fixture.detectChanges();
      expect(component.activeTab()).toBe('roles');
      expect(fixture.nativeElement.querySelector('app-roles')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('app-users')).toBeFalsy();

      queryParamSubject.next(convertToParamMap({ tab: 'users' }));
      fixture.detectChanges();
      expect(component.activeTab()).toBe('users');
      expect(fixture.nativeElement.querySelector('app-users')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('[data-testid="go-to-roles-btn"]')).toBeFalsy();

      component.selectTab('trash');
      fixture.detectChanges();
      expect(component.activeTab()).toBe('trash');
      expect(fixture.nativeElement.querySelector('[data-testid="company-trash-panel"]')).toBeTruthy();
      expect(fixture.nativeElement.querySelector('app-company-recycle-bin')).toBeTruthy();
      expect(navSpy).toHaveBeenCalledWith([], expect.objectContaining({
        queryParams: { tab: 'trash' },
        queryParamsHandling: 'merge',
        replaceUrl: true,
      }));
    });
  });
});
