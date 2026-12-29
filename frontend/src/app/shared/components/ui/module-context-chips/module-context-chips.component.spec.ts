import { DestroyRef } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it, vi } from 'vitest';
import { TopbarContextService } from '../../../../core/services/topbar-context.service';
import { ModuleContextChipsComponent } from './module-context-chips.component';

describe('ModuleContextChipsComponent', () => {
  it('renderiza las pestañas hermanas con altura uniforme h-8 y emite tabChange al seleccionar otra', async () => {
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
    expect(stockBtn.classList.contains('h-8')).toBe(true);
    expect(stockBtn.textContent).toContain('12');

    countsBtn.click();
    expect(spy).toHaveBeenCalledWith('counts');
  });

  it('oculta las pestañas hermanas y muestra volver + subnivel con altura uniforme h-8 al activar extensión', async () => {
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
    const backBtn = fixture.nativeElement.querySelector('[data-testid="module-context-back-btn"]') as HTMLButtonElement;
    const extChip = fixture.nativeElement.querySelector('[data-testid="module-context-extension-chip"]') as HTMLElement;
    expect(backBtn.classList.contains('h-8')).toBe(true);
    expect(extChip.classList.contains('h-8')).toBe(true);
    expect(extChip.textContent).toContain('Importador de Catálogo Inicial (.xlsx)');

    backBtn.click();
    expect(exitSpy).toHaveBeenCalledOnce();
  });

  it('proyecta la configuración hacia TopbarContextService y oculta el render inline cuando existe host outlet', async () => {
    await TestBed.configureTestingModule({
      imports: [ModuleContextChipsComponent],
    }).compileComponents();

    const topbarContext = TestBed.inject(TopbarContextService);
    const destroyCallbacks: (() => void)[] = [];
    topbarContext.registerHost({
      onDestroy: (fn: () => void) => {
        destroyCallbacks.push(fn);
        return () => undefined;
      },
    } as unknown as DestroyRef);

    const fixture = TestBed.createComponent(ModuleContextChipsComponent);
    fixture.componentRef.setInput('items', [
      { key: 'orders', label: 'Ventas' },
      { key: 'expenses', label: 'Gastos' },
    ]);
    fixture.componentRef.setInput('activeKey', 'orders');
    const spy = vi.fn();
    fixture.componentInstance.tabChange.subscribe(spy);
    fixture.detectChanges();

    // Render inline omitido porque AppComponent aloja los chips en el Topbar
    expect(fixture.nativeElement.querySelector('[data-testid="module-context-chips"]')).toBeNull();
    expect(topbarContext.config()?.items.length).toBe(2);
    expect(topbarContext.config()?.activeKey).toBe('orders');

    topbarContext.config()?.onTabChange('expenses');
    expect(spy).toHaveBeenCalledWith('expenses');

    fixture.destroy();
    expect(topbarContext.config()).toBeNull();
    destroyCallbacks.forEach((fn) => fn());
  });
});
