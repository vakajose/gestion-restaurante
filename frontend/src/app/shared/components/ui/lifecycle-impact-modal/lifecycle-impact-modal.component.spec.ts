import { ComponentFixture, TestBed } from '@angular/core/testing';
import { LifecycleImpactModalComponent } from './lifecycle-impact-modal.component';
import {
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../../../core/models/lifecycle.models';
import { CategoryDto } from '../../../../core/models/catalog.models';

describe('LifecycleImpactModalComponent', () => {
  let fixture: ComponentFixture<LifecycleImpactModalComponent>;
  let component: LifecycleImpactModalComponent;

  const sampleImpactWithStrictAndOptions: LifecycleImpactDto = {
    entityType: 'DISH',
    entityId: 'dish-1',
    entityName: 'Pollo a la Brasa',
    action: 'DELETE',
    canProceed: true,
    blockers: [],
    strictDependents: [
      {
        entityType: 'COMBO',
        entityId: 'combo-1',
        entityName: 'Combo Familiar',
        severity: 'STRICT',
        reason: 'Es componente obligatorio del combo.',
        suggestedResolution: 'PAUSE_STRICT_DEPENDENTS',
      },
    ],
    compatibleDependents: [
      {
        entityType: 'DAILY_MENU',
        entityId: 'menu-1',
        entityName: 'Menú Lunes',
        severity: 'COMPATIBLE',
        reason: 'El menú puede continuar sin este plato.',
        suggestedResolution: 'DETACH_AND_CONTINUE',
      },
    ],
    warnings: ['Tiene stock remanente de 12 unidades en inventario vinculado.'],
    availableResolutions: [
      {
        strategy: 'PAUSE_STRICT_DEPENDENTS',
        label: 'Pausar dependientes estrictos',
        description: 'Pausa Combo Familiar y desvincula del menú compatible.',
        requiresTargetSelection: false,
      },
      {
        strategy: 'PAUSE_ALL_DEPENDENTS',
        label: 'Pausar todos los dependientes',
        description: 'Pausa tanto estrictos como compatibles.',
        requiresTargetSelection: false,
      },
    ],
    hasLinkedInventory: true,
    linkedInventoryName: 'Pollo Brasa Insumo',
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LifecycleImpactModalComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(LifecycleImpactModalComponent);
    component = fixture.componentInstance;
  });

  it('muestra bloqueadores y deshabilita confirmación cuando canProceed es false', () => {
    const blockedImpact: LifecycleImpactDto = {
      entityType: 'DAILY_MENU',
      entityId: 'menu-2',
      entityName: 'Menú Especial',
      action: 'DELETE',
      canProceed: false,
      blockers: [{ code: 'ACTIVE_SHIFT', message: 'Está asignado al turno de caja abierto.' }],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [],
      hasLinkedInventory: false,
    };

    fixture.componentRef.setInput('isOpen', true);
    fixture.componentRef.setInput('impact', blockedImpact);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Está asignado al turno de caja abierto.');
    expect(component.isConfirmDisabled()).toBe(true);
  });

  it('renderiza dependientes estrictos, compatibles, advertencias, resoluciones y checkbox de inventario vinculado', () => {
    fixture.componentRef.setInput('isOpen', true);
    fixture.componentRef.setInput('impact', sampleImpactWithStrictAndOptions);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Combo Familiar');
    expect(text).toContain('Menú Lunes');
    expect(text).toContain('Tiene stock remanente');
    expect(text).toContain('Pausar dependientes estrictos');
    expect(text).toContain('Pollo Brasa Insumo');

    const emitted: LifecycleExecutionRequest[] = [];
    component.confirmExecution.subscribe((req) => emitted.push(req));

    component.selectedResolution.set('PAUSE_ALL_DEPENDENTS');
    component.applyToLinkedInventory.set(true);
    fixture.detectChanges();

    component.submitExecution();

    expect(emitted).toEqual([
      {
        resolution: 'PAUSE_ALL_DEPENDENTS',
        targetCategoryId: null,
        targetIngredientId: null,
        applyToLinkedInventory: true,
      },
    ]);
  });

  it('exige selección de categoría destino cuando la resolución seleccionada es REASSIGN_TO', () => {
    const categoryImpact: LifecycleImpactDto = {
      entityType: 'CATEGORY',
      entityId: 'cat-old',
      entityName: 'Entradas',
      action: 'DELETE',
      canProceed: true,
      blockers: [],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [
        {
          strategy: 'REASSIGN_TO',
          label: 'Reasignar platos a otra categoría',
          description: 'Mueve los vendibles activos antes de archivar.',
          requiresTargetSelection: true,
          targetEntityType: 'CATEGORY',
        },
      ],
      hasLinkedInventory: false,
    };
    const otherCategories: CategoryDto[] = [
      { id: 'cat-old', name: 'Entradas', sortOrder: 1 },
      { id: 'cat-new', name: 'Platos Fuertes', sortOrder: 2 },
    ];

    fixture.componentRef.setInput('isOpen', true);
    fixture.componentRef.setInput('impact', categoryImpact);
    fixture.componentRef.setInput('reassignCategories', otherCategories);
    fixture.detectChanges();

    // Auto-selects the first category different from entityId
    expect(component.targetCategoryId()).toBe('cat-new');
    expect(component.isConfirmDisabled()).toBe(false);

    // Clearing target disables confirm
    component.targetCategoryId.set('');
    fixture.detectChanges();
    expect(component.isConfirmDisabled()).toBe(true);
  });

  it('permite seleccionar dependientes compatibles con checkboxes y botón Pausar en su lugar ante bloqueo', () => {
    const blockedPlanImpact: LifecycleImpactDto = {
      entityType: 'MEMBERSHIP_PLAN',
      entityId: 'plan-1',
      entityName: 'Plan VIP',
      action: 'DELETE',
      canProceed: false,
      blockers: [{ code: 'ACTIVE_SUBSCRIPTIONS', message: 'Existen 2 suscripciones vigentes.' }],
      strictDependents: [],
      compatibleDependents: [
        {
          entityType: 'DISH',
          entityId: 'sellable-1',
          entityName: 'Pase VIP Mensual',
          severity: 'COMPATIBLE',
          reason: 'Vendible POS que activa este plan al venderse.',
        },
      ],
      warnings: [],
      availableResolutions: [],
      hasLinkedInventory: false,
    };

    fixture.componentRef.setInput('isOpen', true);
    fixture.componentRef.setInput('impact', blockedPlanImpact);
    fixture.componentRef.setInput('allowDependentSelection', true);
    fixture.componentRef.setInput('allowPauseFallback', true);
    fixture.detectChanges();

    const pauseInsteadSpy = vi.fn();
    component.pauseInstead.subscribe(pauseInsteadSpy);

    const checkbox = fixture.nativeElement.querySelector('input[type="checkbox"]') as HTMLInputElement;
    expect(checkbox).toBeTruthy();
    checkbox.checked = true;
    checkbox.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(component.selectedDependentIds()).toEqual(['sellable-1']);

    const pauseBtn = fixture.nativeElement.querySelector('[data-testid="lifecycle-pause-instead-btn"]') as HTMLButtonElement;
    expect(pauseBtn).toBeTruthy();
    pauseBtn.click();
    expect(pauseInsteadSpy).toHaveBeenCalledOnce();
  });

  it('soporta REASSIGN_TO con selector de rol destino (ROLE) y plantilla destino (REPORT_TEMPLATE)', () => {
    const roleImpact: LifecycleImpactDto = {
      entityType: 'ROLE',
      entityId: 'role-custom',
      entityName: 'Recepción',
      action: 'DELETE',
      canProceed: true,
      blockers: [],
      strictDependents: [
        {
          entityType: 'USER',
          entityId: 'u-1',
          entityName: 'ana@gym',
          severity: 'STRICT',
          reason: 'Usuario asignado a este rol.',
        },
      ],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [
        {
          strategy: 'REASSIGN_TO',
          label: 'Reasignar usuarios a otro rol',
          description: 'Transfiere los usuarios al rol destino.',
          requiresTargetSelection: true,
          targetEntityType: 'ROLE',
        },
      ],
      hasLinkedInventory: false,
    };

    fixture.componentRef.setInput('isOpen', true);
    fixture.componentRef.setInput('impact', roleImpact);
    fixture.componentRef.setInput('eligibleRoles', [
      { id: 'role-custom', name: 'Recepción' },
      { id: 'role-cashier', name: 'Cajero' },
    ]);
    fixture.detectChanges();

    expect(component.targetRoleId()).toBe('role-cashier');
    expect(component.isConfirmDisabled()).toBe(false);

    const emitted: LifecycleExecutionRequest[] = [];
    component.confirmExecution.subscribe((req) => emitted.push(req));
    component.submitExecution();

    expect(emitted[0]).toMatchObject({
      resolution: 'REASSIGN_TO',
      targetRoleId: 'role-cashier',
    });

    const tplImpact: LifecycleImpactDto = {
      entityType: 'REPORT_TEMPLATE',
      entityId: 'tpl-1',
      entityName: 'Ticket Custom',
      action: 'DELETE',
      canProceed: true,
      blockers: [],
      strictDependents: [],
      compatibleDependents: [],
      warnings: [],
      availableResolutions: [
        {
          strategy: 'REASSIGN_TO',
          label: 'Reasignar asignaciones',
          description: 'Mueve las asignaciones activas.',
          requiresTargetSelection: true,
          targetEntityType: 'REPORT_TEMPLATE',
        },
      ],
      hasLinkedInventory: false,
    };

    fixture.componentRef.setInput('impact', tplImpact);
    fixture.componentRef.setInput('eligibleTemplates', [
      { id: 'tpl-1', name: 'Ticket Custom' },
      { id: 'tpl-2', name: 'Ticket Default' },
    ]);
    fixture.detectChanges();

    expect(component.targetTemplateId()).toBe('tpl-2');
    component.submitExecution();
    expect(emitted[1]).toMatchObject({
      resolution: 'REASSIGN_TO',
      targetTemplateId: 'tpl-2',
    });
  });
});
