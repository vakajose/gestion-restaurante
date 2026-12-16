import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ReportingTemplatesComponent } from './reporting-templates.component';
import { ReportingService } from '../../../core/reporting/reporting.service';
import { ReportPrintService } from '../../../core/reporting/report-print.service';
import { ReportTemplate, ReportTemplateAssignment } from '../../../core/reporting/reporting.models';
import { AuthService } from '../../../core/services/auth.service';
import { BranchContextService } from '../../../core/services/branch-context.service';

describe('ReportingTemplatesComponent', () => {
  let component: ReportingTemplatesComponent;
  let fixture: ComponentFixture<ReportingTemplatesComponent>;
  let mockReportingService: {
    getTemplates: ReturnType<typeof vi.fn>;
    getAssignments: ReturnType<typeof vi.fn>;
    setAssignment: ReturnType<typeof vi.fn>;
    createTemplate: ReturnType<typeof vi.fn>;
    updateTemplate: ReturnType<typeof vi.fn>;
    getTemplateLifecycleImpact: ReturnType<typeof vi.fn>;
    toggleTemplateStatus: ReturnType<typeof vi.fn>;
    deleteTemplate: ReturnType<typeof vi.fn>;
    templates: () => ReportTemplate[];
    assignments: () => ReportTemplateAssignment[];
    isLoading: () => boolean;
    errorMessage: () => string | null;
  };
  let mockReportPrintService: {
    interpolateTemplate: ReturnType<typeof vi.fn>;
    getExactPageCss: ReturnType<typeof vi.fn>;
    printReceipt: ReturnType<typeof vi.fn>;
  };

  const mockTemplates: ReportTemplate[] = [
    {
      id: 'tpl-1',
      code: 'POS_RECEIPT_80MM_MINIMAL',
      name: 'Ticket POS 80mm Compacto',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      paperFormat: 'ROLL_80MM',
      stylePreset: 'MINIMALIST',
      htmlTemplate: '<div>Minimal 80mm</div>',
      cssStyles: '@page { size: 80mm auto; }',
      isSystemPreset: true,
      isActive: true,
    },
    {
      id: 'tpl-2',
      code: 'POS_RECEIPT_LETTER',
      name: 'Nota de Venta Carta',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      paperFormat: 'LETTER',
      stylePreset: 'DETAILED',
      htmlTemplate: '<div>Carta</div>',
      cssStyles: '@page { size: letter; }',
      isSystemPreset: true,
      isActive: true,
    },
  ];

  beforeEach(async () => {
    mockReportingService = {
      getTemplates: vi.fn().mockReturnValue(of(mockTemplates)),
      getAssignments: vi.fn().mockReturnValue(of([])),
      setAssignment: vi.fn().mockReturnValue(of({
        id: 'ass-2',
        tenantId: 't-1',
        branchId: 'b-1',
        moduleCode: 'POS',
        reportType: 'SALES_RECEIPT',
        templateId: 'tpl-2',
        templateCode: 'POS_RECEIPT_LETTER',
        templateName: 'Nota de Venta Carta',
        paperFormat: 'LETTER',
        isDefault: true,
      })),
      createTemplate: vi.fn(),
      updateTemplate: vi.fn(),
      getTemplateLifecycleImpact: vi.fn().mockReturnValue(of({
        entityType: 'REPORT_TEMPLATE',
        entityId: 'tpl-custom',
        entityName: 'Ticket Custom',
        action: 'DELETE',
        canProceed: true,
        blockers: [],
        strictDependents: [],
        compatibleDependents: [],
        warnings: [],
        availableResolutions: [],
        hasLinkedInventory: false,
      })),
      toggleTemplateStatus: vi.fn(),
      deleteTemplate: vi.fn().mockReturnValue(of(undefined)),
      templates: () => mockTemplates,
      assignments: () => [
        {
          id: 'ass-1',
          tenantId: 't-1',
          branchId: 'b-1',
          moduleCode: 'POS',
          reportType: 'SALES_RECEIPT',
          templateId: 'tpl-1',
          templateCode: 'POS_RECEIPT_80MM_MINIMAL',
          templateName: 'Ticket POS 80mm Compacto',
          paperFormat: 'ROLL_80MM',
          isDefault: true,
        },
      ],
      isLoading: () => false,
      errorMessage: () => null,
    };

    mockReportPrintService = {
      interpolateTemplate: vi.fn().mockReturnValue('<div>Rendered HTML</div>'),
      getExactPageCss: vi.fn().mockReturnValue('@page { size: 80mm auto; }'),
      printReceipt: vi.fn().mockReturnValue(Promise.resolve()),
    };

    const mockAuthService = {
      currentUser: () => ({ branchId: 'b-1', tenantId: 't-1', role: 'ADMIN_TENANT' }),
      hasPermission: vi.fn().mockReturnValue(true),
    };

    const mockBranchContextService = {
      activeBranchId: () => 'b-1',
    };

    await TestBed.configureTestingModule({
      imports: [ReportingTemplatesComponent],
      providers: [
        { provide: ReportingService, useValue: mockReportingService },
        { provide: ReportPrintService, useValue: mockReportPrintService },
        { provide: AuthService, useValue: mockAuthService },
        { provide: BranchContextService, useValue: mockBranchContextService },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ReportingTemplatesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('debe crearse e inicializarse correctamente cargando plantillas', () => {
    expect(component).toBeTruthy();
    expect(mockReportingService.getTemplates).toHaveBeenCalledWith('POS', 'SALES_RECEIPT');
    expect(component.selectedTemplate()?.id).toBe('tpl-1');
  });

  it('debe permitir seleccionar otra plantilla y actualizar la previsualización', () => {
    component.selectTemplate(mockTemplates[1]);
    expect(component.selectedTemplate()?.id).toBe('tpl-2');
  });

  it('debe asignar plantilla por defecto para la sucursal', () => {
    component.setAsDefault(mockTemplates[1], 'branch');

    expect(mockReportingService.setAssignment).toHaveBeenCalledWith({
      branchId: 'b-1',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      templateId: 'tpl-2',
    });
    expect(component.feedbackMessage()?.type).toBe('success');
  });

  it('debe abrir el modal de clonación con datos precargados', () => {
    component.openCloneModal(mockTemplates[0]);

    expect(component.showEditModal()).toBe(true);
    expect(component.isCloning()).toBe(true);
    expect(component.formCode()).toBe('POS_RECEIPT_80MM_MINIMAL_CUSTOM');
    expect(component.formPaperFormat()).toBe('ROLL_80MM');
  });

  it('debe aislar estilos body de la plantilla dentro de iframe[srcdoc] sin inyectar <style> en el host', () => {
    const roll58Template: ReportTemplate = {
      id: 'tpl-58',
      code: 'POS_RECEIPT_58MM_MINIMAL',
      name: 'Ticket POS 58mm Ultra Compacto',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      paperFormat: 'ROLL_58MM',
      stylePreset: 'MINIMALIST',
      htmlTemplate: '<div class="receipt">Ticket 58mm</div>',
      cssStyles: 'body { width: 55mm; padding: 1.5mm; }',
      isSystemPreset: true,
      isActive: true,
    };

    component.selectTemplate(roll58Template);
    fixture.detectChanges();

    const hostEl = fixture.nativeElement as HTMLElement;
    const iframe = hostEl.querySelector('iframe[data-testid="reporting-preview-iframe"]') as HTMLIFrameElement | null;
    expect(iframe).toBeTruthy();
    expect(hostEl.querySelectorAll('style').length).toBe(0);
    expect(iframe?.getAttribute('srcdoc') || '').toContain('width: 55mm');
  });

  it('debe mostrar pestañas Plantillas vs Hardware y filtrar tipos de reporte al cambiar de módulo (TASK-1020)', () => {
    const hostEl = fixture.nativeElement as HTMLElement;
    expect(hostEl.querySelector('[data-testid="reporting-tab-templates"]')).toBeTruthy();
    expect(hostEl.querySelector('[data-testid="reporting-tab-hardware"]')).toBeTruthy();
    expect(hostEl.querySelector('[data-testid="printer-mode-select"]')).toBeFalsy();

    component.switchModule('FINANCE');
    fixture.detectChanges();
    expect(component.activeModuleFilter()).toBe('FINANCE');
    expect(component.activeTypeFilter()).toBe('SHIFT_SUMMARY');
    expect(mockReportingService.getTemplates).toHaveBeenCalledWith('FINANCE', 'SHIFT_SUMMARY');

    component.setMainTab('hardware');
    fixture.detectChanges();
    expect(component.mainTab()).toBe('hardware');
  });

  it('debe soportar Editor Visual + reordenamiento + vista previa en vivo al clonar (TASK-1020)', () => {
    component.openCloneModal(mockTemplates[0]);
    fixture.detectChanges();

    expect(component.editorMode()).toBe('visual');
    component.updateVisualField('title', 'RECIBO POWERFIT');
    component.moveVisualSection(1, 1); // Mueve 'meta' hacia abajo
    fixture.detectChanges();

    expect(component.formHtmlTemplate()).toContain('RECIBO POWERFIT');
    const previewIframe = document.body.querySelector(
      'iframe[data-testid="reporting-editor-preview-iframe"]'
    ) as HTMLIFrameElement | null;
    expect(previewIframe).toBeTruthy();

    component.setEditorMode('wysiwyg');
    fixture.detectChanges();
    const wysiwygCanvas = document.body.querySelector('[data-testid="reporting-wysiwyg-editor"]') as HTMLElement | null;
    expect(wysiwygCanvas).toBeTruthy();
  });

  it('no corrompe {{#each items}} ni {{#each discounts}} dentro de <table> al abrir o editar en WYSIWYG', () => {
    const tableTemplate: ReportTemplate = {
      id: 'tpl-table',
      code: 'POS_58',
      name: 'Ticket 58mm',
      moduleCode: 'POS',
      reportType: 'SALES_RECEIPT',
      paperFormat: 'ROLL_58MM',
      stylePreset: 'DETAILED',
      htmlTemplate:
        '<div class="receipt">' +
        '<table class="items-table"><thead><tr><th>Cant / Ítem</th><th align="right">Total</th></tr></thead>' +
        '<tbody>{{#each items}}<tr><td>{{quantity}}x {{name}}</td><td class="right">{{totalFormatted}}</td></tr>{{/each}}</tbody></table>' +
        '<table class="totals-table"><tr><td>Subtotal:</td><td class="right">{{currency}} {{subtotalFormatted}}</td></tr>' +
        '{{#each discounts}}<tr><td>Desc. {{label}}:</td><td class="right">-{{currency}} {{amountFormatted}}</td></tr>{{/each}}' +
        '<tr><td class="bold">TOTAL:</td><td class="right bold">{{currency}} {{totalFormatted}}</td></tr></table>' +
        '</div>',
      cssStyles: '@page { size: 58mm auto; }',
      isSystemPreset: false,
      isActive: true,
    };

    component.openEditModal(tableTemplate);
    fixture.detectChanges();

    component.setEditorMode('wysiwyg');
    fixture.detectChanges();
    // Esperar al setTimeout(0) de syncWysiwygCanvasFromHtml
    return new Promise<void>((resolve) => {
      setTimeout(() => {
        component.onWysiwygInput();
        const savedHtml = component.formHtmlTemplate();
        expect(savedHtml).toMatch(/<tbody>\s*{{#each items}}<tr>/);
        expect(savedHtml).toContain('</tr>{{/each}}');
        expect(savedHtml).toMatch(/{{#each discounts}}<tr><td>Desc\./);
        resolve();
      }, 20);
    });
  });

  it('permite agregar, quitar y editar componentes como Nota de la Venta y Nota Personalizada Fija desde el Editor Visual', () => {
    const minimalTpl: ReportTemplate = {
      ...mockTemplates[0],
      id: 'tpl-min',
      stylePreset: 'MINIMALIST',
      isSystemPreset: false,
    };

    component.openEditModal(minimalTpl);
    fixture.detectChanges();

    // En MINIMALIST inicial, 'notes' y 'customNote' no están en sectionOrder
    expect(component.visualConfig().sectionOrder).not.toContain('notes');
    expect(component.visualConfig().sectionOrder).not.toContain('customNote');

    // Agregar componente Nota de la Venta ('notes')
    component.addVisualSection('notes');
    expect(component.visualConfig().sectionOrder).toContain('notes');
    expect(component.visualConfig().showNotes).toBe(true);
    expect(component.formHtmlTemplate()).toContain('{{{notes}}}');

    // Agregar componente Nota Personalizada Fija ('customNote') y escribir texto
    component.addVisualSection('customNote');
    component.updateVisualField('customNote', 'Horario: Lun-Dom 08:00 a 22:00');
    expect(component.visualConfig().sectionOrder).toContain('customNote');
    expect(component.visualConfig().showCustomNote).toBe(true);
    expect(component.formHtmlTemplate()).toContain('Horario: Lun-Dom 08:00 a 22:00');

    // Quitar ambos componentes y ocultar Razón Social / Cliente
    component.removeVisualSection('notes');
    component.removeVisualSection('customNote');
    component.updateVisualField('showLegalName', false);
    component.updateVisualField('showCustomer', false);

    expect(component.visualConfig().sectionOrder).not.toContain('notes');
    expect(component.visualConfig().showNotes).toBe(false);
    expect(component.visualConfig().sectionOrder).not.toContain('customNote');
    expect(component.visualConfig().showCustomNote).toBe(false);
    expect(component.formHtmlTemplate()).not.toContain('{{{notes}}}');
    expect(component.formHtmlTemplate()).not.toContain('Horario: Lun-Dom');
    expect(component.formHtmlTemplate()).not.toContain('{{company.legalName}}');
    expect(component.formHtmlTemplate()).not.toContain('{{customerName}}');
  });

  it('debe abrir modal de impacto al archivar plantilla personalizada y enviar estrategia (TASK-1046)', () => {
    const customTpl: ReportTemplate = {
      ...mockTemplates[0],
      id: 'tpl-custom',
      code: 'CUSTOM_TICKET',
      name: 'Ticket Custom',
      isSystemPreset: false,
      isActive: true,
    };

    component.deleteTemplate(customTpl);
    expect(mockReportingService.getTemplateLifecycleImpact).toHaveBeenCalledWith('tpl-custom', 'DELETE');
    expect(component.isTemplateLifecycleModalOpen()).toBe(true);

    component.confirmTemplateLifecycleExecution({
      resolution: 'DETACH_AND_CONTINUE',
    });

    expect(mockReportingService.deleteTemplate).toHaveBeenCalledWith('tpl-custom', {
      resolution: 'DETACH_AND_CONTINUE',
    });
    expect(component.isTemplateLifecycleModalOpen()).toBe(false);
  });
});
