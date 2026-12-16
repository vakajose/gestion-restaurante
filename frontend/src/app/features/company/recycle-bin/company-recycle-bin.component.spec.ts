import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { of, throwError } from 'rxjs';
import { CompanyRecycleBinComponent } from './company-recycle-bin.component';
import { RecycleBinService } from '../../../core/services/recycle-bin.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { RecycleBinItemDto } from '../../../core/models/lifecycle.models';

describe('CompanyRecycleBinComponent (TASK-1044)', () => {
  let fixture: ComponentFixture<CompanyRecycleBinComponent>;
  let component: CompanyRecycleBinComponent;
  let recycleBinServiceSpy: {
    getItems: ReturnType<typeof vi.fn>;
    restoreItem: ReturnType<typeof vi.fn>;
  };
  let notificationSpy: {
    success: ReturnType<typeof vi.fn>;
    error: ReturnType<typeof vi.fn>;
  };

  const mockItems: RecycleBinItemDto[] = [
    {
      module: 'CATALOG',
      moduleLabel: 'Catálogo',
      entityType: 'DISH',
      entityTypeLabel: 'Vendible / Producto',
      id: 'dish-1',
      code: 'CAF-01',
      name: 'Café Americano',
      contextLabel: 'Cafetería',
      deletedAt: '2026-12-16T14:30:00Z',
      deletedBy: 'user-1',
      deletedByName: 'Elena Admin',
      restorable: true,
      restoreConflictReason: null,
    },
    {
      module: 'CATALOG',
      moduleLabel: 'Catálogo',
      entityType: 'CATEGORY',
      entityTypeLabel: 'Categoría',
      id: 'cat-2',
      code: 'BEB',
      name: 'Bebidas Original',
      contextLabel: null,
      deletedAt: '2026-12-16T14:00:00Z',
      deletedBy: 'user-1',
      deletedByName: 'Elena Admin',
      restorable: false,
      restoreConflictReason: "Ya existe otra categoría activa con el prefijo 'BEB'.",
    },
  ];

  beforeEach(async () => {
    recycleBinServiceSpy = {
      getItems: vi.fn().mockReturnValue(of(mockItems)),
      restoreItem: vi.fn().mockReturnValue(
        of({
          entityType: 'DISH',
          id: 'dish-1',
          restored: true,
          message: 'Registro restaurado en estado pausado.',
        })
      ),
    };
    notificationSpy = {
      success: vi.fn(),
      error: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [CompanyRecycleBinComponent],
      providers: [
        { provide: RecycleBinService, useValue: recycleBinServiceSpy },
        { provide: NotificationService, useValue: notificationSpy },
        {
          provide: BranchContextService,
          useValue: { activeBranch: () => ({ timezone: 'America/La_Paz' }) },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(CompanyRecycleBinComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('carga los elementos archivados al iniciarse, muestra módulo, autor y bloquea visualmente registros con conflicto', () => {
    expect(recycleBinServiceSpy.getItems).toHaveBeenCalledTimes(1);
    expect(component.items().length).toBe(2);

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Café Americano');
    expect(text).toContain('Elena Admin');
    expect(text).toContain("Ya existe otra categoría activa con el prefijo 'BEB'.");

    const restoreOkBtn = fixture.nativeElement.querySelector('[data-testid="recycle-bin-restore-dish-1"]') as HTMLButtonElement;
    const restoreBlockedBtn = fixture.nativeElement.querySelector('[data-testid="recycle-bin-restore-cat-2"]') as HTMLButtonElement;
    expect(restoreOkBtn.disabled).toBe(false);
    expect(restoreBlockedBtn.disabled).toBe(true);
  });

  it('consulta al servidor al cambiar filtros de módulo, tipo y búsqueda', () => {
    const moduleSelect = fixture.nativeElement.querySelector('[data-testid="recycle-bin-module-filter"]') as HTMLSelectElement;
    const typeSelect = fixture.nativeElement.querySelector('[data-testid="recycle-bin-type-filter"]') as HTMLSelectElement;
    const searchInput = fixture.nativeElement.querySelector('[data-testid="recycle-bin-search-input"]') as HTMLInputElement;

    moduleSelect.value = 'CATALOG';
    moduleSelect.dispatchEvent(new Event('change'));
    typeSelect.value = 'DISH';
    typeSelect.dispatchEvent(new Event('change'));
    searchInput.value = 'Café';
    searchInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(recycleBinServiceSpy.getItems).toHaveBeenLastCalledWith({
      module: 'CATALOG',
      entityType: 'DISH',
      q: 'Café',
    });
  });

  it('restaura el elemento, lo retira de la lista y maneja 409 Conflict mostrando el detalle del error', () => {
    const restoreOkBtn = fixture.nativeElement.querySelector('[data-testid="recycle-bin-restore-dish-1"]') as HTMLButtonElement;
    restoreOkBtn.click();
    fixture.detectChanges();

    expect(recycleBinServiceSpy.restoreItem).toHaveBeenCalledWith('DISH', 'dish-1');
    expect(notificationSpy.success).toHaveBeenCalled();
    expect(component.items().some((i) => i.id === 'dish-1')).toBe(false);

    recycleBinServiceSpy.restoreItem.mockReturnValueOnce(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { detail: 'Conflicto de clave única al restaurar.' },
          })
      )
    );
    component.items.set([mockItems[0]]);
    component.restore(mockItems[0]);
    fixture.detectChanges();

    expect(component.errorMessage()).toBe('Conflicto de clave única al restaurar.');
    expect(component.items().length).toBe(1);
    expect(notificationSpy.error).toHaveBeenCalled();
  });
});
