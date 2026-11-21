import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { ProductTourComponent } from './product-tour.component';
import { OnboardingTourService } from '../../services/onboarding-tour.service';

describe('ProductTourComponent', () => {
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

  it('no debe mostrar el modal cuando el tour está inactivo', () => {
    expect(component).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="product-tour-modal"]')).toBeFalsy();
  });

  it('debe renderizar el panel push 100vh con el Hito 1 (Catálogo) cuando se activa el tour y navegar entre pasos (TASK-810)', () => {
    tourService.startTour();
    fixture.detectChanges();

    const modal = fixture.nativeElement.querySelector('[data-testid="product-tour-modal"]') as HTMLElement;
    expect(modal).toBeTruthy();
    expect(modal.className).toContain('lg:static');
    expect(modal.className).toContain('lg:h-screen');

    const title = fixture.nativeElement.querySelector('[data-testid="tour-milestone-title"]');
    expect(title.textContent).toContain('Hito 1: Catálogo');

    const nextBtn = fixture.nativeElement.querySelector('[data-testid="tour-next-btn"]') as HTMLButtonElement;
    nextBtn.click();
    fixture.detectChanges();

    expect(title.textContent).toContain('Hito 2: Menús y Jornada de Servicio');
  });

  it('debe cerrar y saltar el tour al presionar la tecla Escape', () => {
    tourService.startTour();
    fixture.detectChanges();
    expect(tourService.isTourActive()).toBe(true);

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(tourService.isTourActive()).toBe(false);
    expect(tourService.isCompleted()).toBe(true);
  });

  it('debe renderizar el Paso 0 con URL directa /t/:slug y marcar checklist al copiar enlace', async () => {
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
