import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { WikiComponent } from './wiki.component';
import { AuthService } from '../../core/services/auth.service';
import { UserDto } from '../../core/models/auth.models';

describe('WikiComponent', () => {
  let fixture: ComponentFixture<WikiComponent>;
  let component: WikiComponent;
  let authService: AuthService;

  const cashierUser: UserDto = {
    id: 'u-cashier',
    username: 'cajero1',
    email: null,
    role: 'CASHIER',
    tenantId: 't-1',
    branchId: 'b-1',
    permissions: ['pos:access', 'finance:shifts'],
  };

  const adminUser: UserDto = {
    id: 'u-admin',
    username: 'admin1',
    email: 'admin@t.bo',
    role: 'ADMIN_TENANT',
    tenantId: 't-1',
    branchId: 'b-1',
    permissions: ['pos:access', 'settings:read', 'inventory:read', 'catalog:write', 'finance:shifts'],
  };

  const staffAdminUser: UserDto = {
    ...adminUser,
    role: 'SUPERVISOR',
    permissions: ['pos:access', 'scheduling:read', 'staff:read', 'compensation:read'],
  };
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WikiComponent],
      providers: [provideRouter([])],
    }).compileComponents();

    authService = TestBed.inject(AuthService);
    authService.currentUser.set(cashierUser);
    fixture = TestBed.createComponent(WikiComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe filtrar artículos técnicos según los permisos RBAC del usuario', () => {
    const cashierTitles = component.authorizedArticles().map((a) => a.id);
    expect(cashierTitles).toContain('acceso-directo-slug');
    expect(cashierTitles).toContain('apertura-cobro-pos');
    expect(cashierTitles).not.toContain('impresion-termica-escpos');

    authService.currentUser.set(adminUser);
    fixture.detectChanges();
    const adminTitles = component.authorizedArticles().map((a) => a.id);
    expect(adminTitles).toContain('impresion-termica-escpos');
    expect(adminTitles).toContain('seguridad-roles-parametros');
    expect(adminTitles).toContain('horarios-y-turnos');
    expect(adminTitles).toContain('personal-y-compensaciones');

    authService.currentUser.set(staffAdminUser);
    fixture.detectChanges();
    const staffTitles = component.authorizedArticles().map((a) => a.id);
    expect(staffTitles).toContain('horarios-y-turnos');
    expect(staffTitles).toContain('personal-y-compensaciones');
    expect(cashierTitles).not.toContain('horarios-y-turnos');
    expect(cashierTitles).not.toContain('personal-y-compensaciones');
  });

  it('debe buscar artículos por término y cambiar el lector al hacer clic', () => {
    authService.currentUser.set(adminUser);
    fixture.detectChanges();

    component.searchTerm.set('térmicas');
    fixture.detectChanges();

    expect(component.filteredArticles().some((a) => a.id === 'impresion-termica-escpos')).toBe(true);
    const reader = fixture.nativeElement.querySelector('[data-testid="wiki-article-reader"]') as HTMLElement;
    expect(reader.textContent).toContain('impresoras térmicas ESC/POS');
    expect(reader.querySelector('script')).toBeNull();
  });

  it('debe redactar los manuales para usuario final sin jerga técnica de implementación (TASK-917)', () => {
    authService.currentUser.set(adminUser);
    fixture.detectChanges();

    const forbiddenTerms = [
      'IndexedDB',
      'Dexie',
      'OrderPaidEvent',
      'overridePrice',
      'RFC1918',
      'mustChangePassword',
      '/api/v1/',
      'OFFLINE_OPTIMISTIC',
      'SESSION_PACK',
      'CUSTOMER_ONBOARDING',
    ];

    for (const article of component.authorizedArticles()) {
      const fullText = `${article.title} ${article.summary} ${article.markdown}`;
      for (const term of forbiddenTerms) {
        expect(fullText).not.toContain(term);
      }
    }
  });
});
