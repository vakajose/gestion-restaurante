import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it, vi } from 'vitest';
import { ModuleContextChipsComponent } from './module-context-chips.component';

describe('ModuleContextChipsComponent', () => {
  it('renderiza las pestañas hermanas y emite tabChange al seleccionar otra', async () => {
    await TestBed.configureTestingModule({
      imports: [ModuleContextChipsComponent],
    }).compileComponents();

    const fixture: ComponentFixture<ModuleContextChipsComponent> = TestBed.createComponent(
      ModuleContextChipsComponent
    );
    fixture.componentRef.setInput('items', [
      { key: 'stock', label: 'Stock y Artículos', badge: 12 },
      { key: 'counts', label: 'Conteo Físico' },
    ]);
    fixture.componentRef.setInput('activeKey', 'stock');
    const spy = vi.fn();
    fixture.componentInstance.tabChange.subscribe(spy);
    fixture.detectChanges();

    const stockBtn = fixture.nativeElement.querySelector('[data-testid="tab-stock"]') as HTMLButtonElement;
    const countsBtn = fixture.nativeElement.querySelector('[data-testid="tab-counts"]') as HTMLButtonElement;
    expect(stockBtn.getAttribute('aria-selected')).toBe('true');
    expect(stockBtn.textContent).toContain('12');

    countsBtn.click();
    expect(spy).toHaveBeenCalledWith('counts');
  });

  it('oculta las pestañas hermanas y muestra el breadcrumb de retorno al activar una extensión', async () => {
    await TestBed.configureTestingModule({
      imports: [ModuleContextChipsComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(ModuleContextChipsComponent);
    fixture.componentRef.setInput('items', [
      { key: 'stock', label: 'Stock y Artículos' },
      { key: 'kardex', label: 'Kardex y Bajas' },
    ]);
    fixture.componentRef.setInput('activeKey', 'stock');
    fixture.componentRef.setInput('activeExtension', {
      label: 'Importador de Catálogo Inicial (.xlsx)',
      backLabel: 'Volver a Stock y Artículos',
      badge: '25 filas',
    });
    const exitSpy = vi.fn();
    fixture.componentInstance.exitExtension.subscribe(exitSpy);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="tab-stock"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="module-context-extension-bar"]')?.textContent).toContain(
      'Importador de Catálogo Inicial (.xlsx)'
    );
    const backBtn = fixture.nativeElement.querySelector('[data-testid="module-context-back-btn"]') as HTMLButtonElement;
    backBtn.click();
    expect(exitSpy).toHaveBeenCalledOnce();
  });
});
