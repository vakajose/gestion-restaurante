import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ProductTourComponent } from './product-tour.component';
import { OnboardingTourService } from '../../services/onboarding-tour.service';

describe('ProductTourComponent (Checklist de Primer Día — TASK-1111)', () => {
  let component: ProductTourComponent;
  let fixture: ComponentFixture<ProductTourComponent>;
  let tourService: OnboardingTourService;

  beforeEach(async () => {
    localStorage.clear();

    await TestBed.configureTestingModule({
      imports: [ProductTourComponent],
      providers: [OnboardingTourService, provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(ProductTourComponent);
    component = fixture.componentInstance;
    tourService = TestBed.inject(OnboardingTourService);
    fixture.detectChanges();
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('no debe mostrar el panel cuando el checklist está inactivo', () => {
    expect(component).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="product-tour-modal"]')).toBeFalsy();
  });

  it('debe renderizar el panel push 100vh minimalista sin spotlight ni jerga Nivel 0 y navegar entre metas', () => {
    tourService.startTour();
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const modal = el.querySelector('[data-testid="product-tour-modal"]') as HTMLElement;
    expect(modal).toBeTruthy();
    expect(modal.className).toContain('lg:static');
    expect(modal.className).toContain('lg:h-screen');

    // Sin spotlight ni etiqueta Nivel 0
    expect(el.querySelector('[data-testid="tour-spotlight-btn"]')).toBeNull();
    expect(el.querySelector('[data-testid="spotlight-floating-controls"]')).toBeNull();
    expect(modal.textContent).toContain('Checklist de Primer Día');
    expect(modal.textContent).toContain('Primer ingreso');
    expect(modal.textContent).not.toMatch(/Nivel\s*[0-3]/i);

    const title = el.querySelector('[data-testid="tour-milestone-title"]') as HTMLElement;
    expect(title.textContent).toContain('Catálogo');

    const nextBtn = el.querySelector('[data-testid="tour-next-btn"]') as HTMLButtonElement;
    nextBtn.click();
    fixture.detectChanges();

    expect(title.textContent).toContain('Lista de Ventas');
  });

  it('debe cerrar y marcar como completado al presionar Escape', () => {
    tourService.startTour();
    fixture.detectChanges();
    expect(tourService.isTourActive()).toBe(true);

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(tourService.isTourActive()).toBe(false);
    expect(tourService.isCompleted()).toBe(true);
  });

  it('debe renderizar el enlace directo /t/:slug y marcar la meta al copiar', async () => {
    localStorage.setItem(
      'tecton_bound_tenant',
      JSON.stringify({ slug: 'mi-churrasco', commercialName: 'Mi Churrasco' })
    );
    tourService.startTour();
    fixture.detectChanges();

    const stepZero = fixture.nativeElement.querySelector('[data-testid="tour-step-zero"]');
    const urlText = fixture.nativeElement.querySelector('[data-testid="tour-direct-url"]')?.textContent ?? '';
    expect(stepZero).toBeTruthy();
    expect(urlText).toContain('/t/mi-churrasco');

    const copyBtn = fixture.nativeElement.querySelector('[data-testid="copy-direct-link-btn"]') as HTMLButtonElement;
    copyBtn.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(tourService.isStepCompleted('access-link')).toBe(true);
    expect(copyBtn.textContent).toContain('¡Copiado!');
  });
});
