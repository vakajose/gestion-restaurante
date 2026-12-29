import { DestroyRef } from '@angular/core';
import { describe, expect, it, vi } from 'vitest';
import { TopbarContextService } from './topbar-context.service';

describe('TopbarContextService (Design System v3.2)', () => {
  it('calcula los niveles de densidad según la cantidad de pestañas o extensión activa', () => {
    const service = new TopbarContextService();
    const owner = Symbol('owner');

    expect(service.hasContext()).toBe(false);
    expect(service.densityTier()).toBe('none');

    service.register(owner, {
      items: [
        { key: 'a', label: 'A' },
        { key: 'b', label: 'B' },
        { key: 'c', label: 'C' },
      ],
      activeKey: 'a',
      ariaLabel: 'Tabs',
      activeExtension: null,
      onTabChange: vi.fn(),
      onExitExtension: vi.fn(),
    });
    expect(service.hasContext()).toBe(true);
    expect(service.tabCount()).toBe(3);
    expect(service.densityTier()).toBe('moderate');

    service.register(owner, {
      items: [
        { key: '1', label: '1' },
        { key: '2', label: '2' },
        { key: '3', label: '3' },
        { key: '4', label: '4' },
      ],
      activeKey: '1',
      ariaLabel: 'Tabs',
      activeExtension: null,
      onTabChange: vi.fn(),
      onExitExtension: vi.fn(),
    });
    expect(service.densityTier()).toBe('dense');

    service.register(owner, {
      items: [
        { key: '1', label: '1' },
        { key: '2', label: '2' },
        { key: '3', label: '3' },
        { key: '4', label: '4' },
        { key: '5', label: '5' },
        { key: '6', label: '6' },
      ],
      activeKey: '1',
      ariaLabel: 'Tabs',
      activeExtension: null,
      onTabChange: vi.fn(),
      onExitExtension: vi.fn(),
    });
    expect(service.densityTier()).toBe('ultra');

    // Al activar extensión/subnivel, las hermanas se repliegan a 2 chips (Volver + Subnivel)
    service.register(owner, {
      items: [
        { key: '1', label: '1' },
        { key: '2', label: '2' },
        { key: '3', label: '3' },
        { key: '4', label: '4' },
        { key: '5', label: '5' },
        { key: '6', label: '6' },
      ],
      activeKey: '1',
      ariaLabel: 'Tabs',
      activeExtension: { label: 'Importador', backLabel: 'Volver a Stock' },
      onTabChange: vi.fn(),
      onExitExtension: vi.fn(),
    });
    expect(service.tabCount()).toBe(2);
    expect(service.densityTier()).toBe('moderate');
  });

  it('evita que el unregister de una vista saliente borre el contexto de la vista entrante', () => {
    const service = new TopbarContextService();
    const oldOwner = Symbol('old');
    const newOwner = Symbol('new');

    service.register(oldOwner, {
      items: [{ key: 'old', label: 'Old' }],
      activeKey: 'old',
      ariaLabel: 'Old',
      activeExtension: null,
      onTabChange: vi.fn(),
      onExitExtension: vi.fn(),
    });
    service.register(newOwner, {
      items: [{ key: 'new', label: 'New' }],
      activeKey: 'new',
      ariaLabel: 'New',
      activeExtension: null,
      onTabChange: vi.fn(),
      onExitExtension: vi.fn(),
    });

    service.unregister(oldOwner);
    expect(service.config()?.activeKey).toBe('new');

    service.unregister(newOwner);
    expect(service.config()).toBeNull();
    expect(service.hasContext()).toBe(false);
  });

  it('rastrea el ciclo de vida del host outlet mediante DestroyRef', () => {
    const service = new TopbarContextService();
    const callbacks: (() => void)[] = [];
    const fakeDestroyRef = {
      onDestroy: (fn: () => void) => {
        callbacks.push(fn);
        return () => undefined;
      },
    } as unknown as DestroyRef;

    expect(service.hasHostOutlet()).toBe(false);
    service.registerHost(fakeDestroyRef);
    expect(service.hasHostOutlet()).toBe(true);

    callbacks.forEach((fn) => fn());
    expect(service.hasHostOutlet()).toBe(false);
  });
});
