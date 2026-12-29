import { TestBed } from '@angular/core/testing';
import { GuidedSpotlightService } from './guided-spotlight.service';

describe('GuidedSpotlightService', () => {
  let service: GuidedSpotlightService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [GuidedSpotlightService],
    });
    service = TestBed.inject(GuidedSpotlightService);
  });

  afterEach(() => {
    service.stop();
    document.querySelectorAll('[data-tour="test-target"]').forEach((el) => el.remove());
  });

  it('debe inicializarse inactivo', () => {
    expect(service.isActive()).toBe(false);
    expect(service.activeTitle()).toBe('');
  });

  it('debe retornar false y activar lastTargetMissing cuando el elemento no aparece antes del timeout', async () => {
    const shown = await service.highlightTarget({
      selector: '[data-tour="missing-element"]',
      title: 'Prueba',
      description: 'No existe',
      timeoutMs: 30,
    });

    expect(shown).toBe(false);
    expect(service.isActive()).toBe(false);
    expect(service.lastTargetMissing()).toBe(true);
  });

  it('debe encontrar el elemento target en el DOM, activar el spotlight y cerrarse con stop()', async () => {
    const el = document.createElement('button');
    el.setAttribute('data-tour', 'test-target');
    el.textContent = 'Botón Demo';
    document.body.appendChild(el);

    const shown = await service.highlightTarget({
      selector: '[data-tour="test-target"]',
      title: 'Abrir Turno',
      description: 'Haz clic para iniciar jornada',
      timeoutMs: 100,
    });

    expect(shown).toBe(true);
    expect(service.isActive()).toBe(true);
    expect(service.activeTitle()).toBe('Abrir Turno');

    service.stop();
    expect(service.isActive()).toBe(false);
    expect(service.activeTitle()).toBe('');
  });
});
