import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { WikiComponent } from './wiki.component';
import { AuthService } from '../../core/services/auth.service';
import { VerticalProfileService, DEFAULT_RESTAURANT_VERTICAL_PROFILE } from '../../core/services/vertical-profile.service';
import { VerticalProfileDto } from '../../core/models/company.models';
import { UserDto } from '../../core/models/auth.models';

describe('WikiComponent', () => {
  let fixture: ComponentFixture<WikiComponent>;
  let component: WikiComponent;
  let authService: AuthService;
  let verticalService: VerticalProfileService;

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
    permissions: [
      'pos:access',
      'settings:read',
      'inventory:read',
      'catalog:write',
      'finance:shifts',
      'subscription_plans:read',
      'customers:read',
      'access:checkin',
    ],
  };

  const staffAdminUser: UserDto = {
    ...adminUser,
    role: 'SUPERVISOR',
    permissions: ['pos:access', 'scheduling:read', 'staff:read', 'compensation:read'],
  };

  const gymProfile: VerticalProfileDto = {
    ...DEFAULT_RESTAURANT_VERTICAL_PROFILE,
    code: 'GYM',
    displayName: 'Gimnasio y Fitness',
    capabilities: {
      ...DEFAULT_RESTAURANT_VERTICAL_PROFILE.capabilities,
      hasDailyMenus: false,
      hasKitchenComanda: false,
      hasSubscriptions: true,
      hasAccessControl: true,
    },
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [WikiComponent],
      providers: [provideRouter([])],
    }).compileComponents();

    authService = TestBed.inject(AuthService);
    verticalService = TestBed.inject(VerticalProfileService);
    verticalService.profile.set(gymProfile);
    authService.currentUser.set(cashierUser);
    fixture = TestBed.createComponent(WikiComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe filtrar artículos según permisos RBAC del usuario', () => {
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

  it('debe mostrar portada limpia sin selector de rubro, sin chips de nivel y sin etiquetas Nivel 0/1/2/3', () => {
    authService.currentUser.set(adminUser);
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Empieza aquí');
    expect(text).toContain('Operación por Área');
    expect(text).not.toMatch(/Nivel\s*[0-3]/i);
    expect(fixture.nativeElement.querySelector('[role="tablist"][aria-label="Categorías de la Wiki"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="wiki-vertical-selector"]')).toBeNull();
  });

  it('debe filtrar automáticamente áreas por rubro del negocio', () => {
    authService.currentUser.set(adminUser);
    verticalService.profile.set(gymProfile);
    fixture.detectChanges();
    expect(component.visibleAreas().some((a) => a.id === 'gimnasio-membresias')).toBe(true);

    verticalService.profile.set(DEFAULT_RESTAURANT_VERTICAL_PROFILE);
    fixture.detectChanges();
    expect(component.visibleAreas().some((a) => a.id === 'gimnasio-membresias')).toBe(false);
    expect(component.authorizedArticles().some((a) => a.id === 'gym-planes-pos')).toBe(false);
  });

  it('debe buscar con sinónimos cotidianos y previsualizar el resultado en el lector sin scripts', () => {
    authService.currentUser.set(adminUser);
    fixture.detectChanges();

    component.searchTerm.set('devolver plata');
    fixture.detectChanges();
    expect(component.filteredArticles().some((a) => a.id === 'turnos-arqueo-anulaciones')).toBe(true);

    component.searchTerm.set('térmicas');
    fixture.detectChanges();
    expect(component.filteredArticles().some((a) => a.id === 'impresion-termica-escpos')).toBe(true);
    const reader = fixture.nativeElement.querySelector('[data-testid="wiki-article-reader"]') as HTMLElement;
    expect(reader).not.toBeNull();
    expect(reader.textContent).toContain('impresoras térmicas ESC/POS');
    expect(reader.querySelector('script')).toBeNull();
  });

  it('debe navegar Portada -> Guía Básica -> Volver y Portada -> Área -> Guía de Área -> Volver con extensión Topbar', () => {
    authService.currentUser.set(adminUser);
    fixture.detectChanges();

    expect(component.viewMode()).toBe('home');
    expect(component.topbarExtension()).toBeNull();

    // Abrir guía básica desde Empieza aquí
    component.openStarterArticle('apertura-cobro-pos');
    fixture.detectChanges();
    expect(component.viewMode()).toBe('article');
    expect(component.topbarExtension()).toEqual({
      backLabel: 'Volver a Centro de Ayuda',
      label: 'Tu primer turno',
      badge: '3 min',
      testId: 'wiki-topbar-sublevel',
    });

    // Volver a portada
    component.handleBackNavigation();
    fixture.detectChanges();
    expect(component.viewMode()).toBe('home');
    expect(component.topbarExtension()).toBeNull();

    // Entrar a Área y luego a una guía dentro del área
    component.openArea('pos-caja');
    fixture.detectChanges();
    expect(component.viewMode()).toBe('area');
    expect(component.topbarExtension()?.label).toBe('Punto de Venta y Caja');
    expect(component.topbarExtension()?.backLabel).toBe('Volver a Centro de Ayuda');

    component.openAreaArticle('turnos-arqueo-anulaciones');
    fixture.detectChanges();
    expect(component.viewMode()).toBe('article');
    expect(component.topbarExtension()).toEqual({
      backLabel: 'Volver a Punto de Venta y Caja',
      label: 'Caja y arqueo',
      badge: '4 min',
      testId: 'wiki-topbar-sublevel',
    });

    // Volver del artículo al área y luego a portada
    component.handleBackNavigation();
    fixture.detectChanges();
    expect(component.viewMode()).toBe('area');
    component.handleBackNavigation();
    fixture.detectChanges();
    expect(component.viewMode()).toBe('home');
  });

  it('debe renderizar los 3 callouts semánticos, acordeón FAQ interactivo y lightbox de diagramas', () => {
    authService.currentUser.set(adminUser);
    component.openArea('pos-caja');
    component.openAreaArticle('turnos-arqueo-anulaciones');
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[data-testid="wiki-callout-warning"]')).not.toBeNull();
    expect(el.querySelector('[data-testid="wiki-callout-offline"]')).not.toBeNull();
    expect(el.querySelector('[data-testid="wiki-callout-tip"]')).not.toBeNull();

    const faqButtons = el.querySelectorAll('[data-testid="wiki-faq-toggle"]');
    expect(faqButtons.length).toBeGreaterThanOrEqual(2);
    expect(faqButtons[0].getAttribute('aria-expanded')).toBe('true');
    (faqButtons[1] as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(faqButtons[1].getAttribute('aria-expanded')).toBe('true');

    // Probar lightbox con diagrama de gimnasio
    component.openStarterArticle('gym-planes-pos');
    fixture.detectChanges();
    const expandBtn = el.querySelector('[data-testid="wiki-figure-expand-btn"]') as HTMLButtonElement;
    expect(expandBtn).not.toBeNull();
    expandBtn.click();
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="wiki-lightbox"]')).not.toBeNull();

    component.closeLightbox();
    fixture.detectChanges();
    expect(el.querySelector('[data-testid="wiki-lightbox"]')).toBeNull();
  });

  it('debe incluir la guía introductoria y las 4 sub-guías dedicadas en Inventario y Almacén respetando RBAC', () => {
    authService.currentUser.set(cashierUser);
    fixture.detectChanges();
    const cashierInv = component.authorizedArticles().filter((a) => a.areaId === 'inventario-almacen');
    expect(cashierInv.length).toBe(0);

    authService.currentUser.set(adminUser);
    fixture.detectChanges();
    const adminInvIds = component
      .authorizedArticles()
      .filter((a) => a.areaId === 'inventario-almacen')
      .map((a) => a.id);

    expect(adminInvIds).toContain('inventario-kardex-lotes');
    expect(adminInvIds).toContain('inventario-stock-articulos');
    expect(adminInvIds).toContain('inventario-compras-lotes');
    expect(adminInvIds).toContain('inventario-conteo-fisico');
    expect(adminInvIds).toContain('inventario-kardex-bajas');

    // Navegación desde área a sub-guía y retorno al área
    component.openArea('inventario-almacen');
    fixture.detectChanges();
    expect(component.areaArticles().length).toBe(5);
    component.openAreaArticle('inventario-compras-lotes');
    fixture.detectChanges();
    expect(component.topbarExtension()?.backLabel).toBe('Volver a Inventario y Almacén');
  });

  it('debe redactar los manuales para usuario final sin jerga técnica ni etiquetas Nivel 0/1/2/3 (TASK-917)', () => {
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
      'CATALOG_ITEM',
      'TRIGGERS N:M',
      'SCHEDULED',
      'FROZEN',
      'EXPIRED',
      'CANCELLED',
      'endDate',
      'GRANTED/DENIED',
      'PRESERVE_LIMITED_FIRST',
      'CONSUME_LIMITED_FIRST',
      'SSE EN VIVO',
    ];

    for (const article of component.authorizedArticles()) {
      const fullText = `${article.title} ${article.summary} ${article.markdown}`;
      for (const term of forbiddenTerms) {
        expect(fullText).not.toContain(term);
      }
      expect(fullText).not.toMatch(/Nivel\s*[0-3]/i);
    }
  });
});
