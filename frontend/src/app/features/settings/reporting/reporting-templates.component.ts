import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { ReportingService } from '../../../core/reporting/reporting.service';
import { ReportPrintService } from '../../../core/reporting/report-print.service';
import {
  PrinterTransportMode,
  ThermalPrinterService,
} from '../../../core/reporting/thermal-printer.service';
import {
  ReportTemplate,
  PaperFormat,
  StylePreset,
  CreateReportTemplateRequest,
  UpdateReportTemplateRequest,
  SalesReceiptPrintData,
} from '../../../core/reporting/reporting.models';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { AuthService } from '../../../core/services/auth.service';
import {
  CardComponent,
  ButtonComponent,
  BadgeComponent,
  ModalComponent,
  FormFieldComponent,
} from '../../../shared/components/ui';

@Component({
  selector: 'app-reporting-templates',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    CardComponent,
    ButtonComponent,
    BadgeComponent,
    ModalComponent,
    FormFieldComponent,
  ],
  templateUrl: './reporting-templates.component.html',
})
export class ReportingTemplatesComponent implements OnInit {
  readonly reportingService = inject(ReportingService);
  readonly reportPrintService = inject(ReportPrintService);
  readonly thermalPrinterService = inject(ThermalPrinterService, { optional: true });
  readonly branchContextService = inject(BranchContextService);
  readonly authService = inject(AuthService);
  private readonly sanitizer = inject(DomSanitizer);

  readonly currentBranchId = computed(() =>
    this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined
  );

  readonly activeModuleFilter = signal<string>('POS');
  readonly activeTypeFilter = signal<string>('SALES_RECEIPT');
  readonly selectedTemplate = signal<ReportTemplate | null>(null);

  readonly feedbackMessage = signal<{ type: 'success' | 'error'; text: string } | null>(null);
  readonly isSaving = signal<boolean>(false);

  // Modal / Edición de Plantilla Personalizada
  readonly showEditModal = signal<boolean>(false);
  readonly isCloning = signal<boolean>(false);
  readonly editingTemplateId = signal<string | null>(null);

  readonly formCode = signal<string>('');
  readonly formName = signal<string>('');
  readonly formModuleCode = signal<string>('POS');
  readonly formReportType = signal<string>('SALES_RECEIPT');
  readonly formPaperFormat = signal<PaperFormat>('ROLL_80MM');
  readonly formStylePreset = signal<StylePreset>('DETAILED');
  readonly formHtmlTemplate = signal<string>('');
  readonly formCssStyles = signal<string>('');

  // Previsualización mock segura aislada en iframe sandboxed (sin fugas CSS al host)
  readonly previewHtml = computed<SafeHtml>(() => {
    const tpl = this.selectedTemplate();
    if (!tpl) {
      return this.sanitizer.bypassSecurityTrustHtml('');
    }

    const mockData: SalesReceiptPrintData = {
      brandName: 'RESTAURANTE EL SABOR',
      companyName: 'Gastronomía Boliviana S.A.',
      branchName: 'Sucursal Central (Cochabamba)',
      ticketNumber: '00142',
      issuedAt: new Date().toLocaleString('es-BO'),
      cashierName: 'María Mendoza',
      modalityLabel: '🍽️ Consumo en Mesa 5',
      customerName: 'Juan Carlos Pérez',
      items: [
        { name: 'Pique Macho Especial', quantity: 1, unitPrice: 65.0, total: 65.0 },
        { name: 'Cerveza Huari 620ml', quantity: 2, unitPrice: 22.0, total: 44.0 },
        { name: 'Porción Papas Fritas', quantity: 1, unitPrice: 15.0, total: 15.0 },
      ],
      subtotal: 124.0,
      discounts: [{ label: 'Promoción Happy Hour', amount: 10.0 }],
      total: 114.0,
      paymentMethod: 'QR / SIMPLE',
      notes: 'Sin locoto picado en el pique.',
    };

    const rendered = this.reportPrintService.interpolateTemplate(tpl, mockData);
    const pageCss = this.reportPrintService.getExactPageCss(tpl.paperFormat);
    const previewResetCss =
      'html, body { max-width: 100%; box-sizing: border-box; margin: 0 auto; overflow-x: hidden; }';
    const doc = `<!doctype html><html><head><meta charset="utf-8"><style>${pageCss}\n${tpl.cssStyles}\n${previewResetCss}</style></head><body>${rendered}</body></html>`;

    return this.sanitizer.bypassSecurityTrustHtml(doc);
  });

  // Filtro de plantillas disponibles
  readonly filteredTemplates = computed(() => {
    const list = this.reportingService.templates();
    const mod = this.activeModuleFilter();
    const type = this.activeTypeFilter();

    return list.filter((t) => {
      const matchMod = !mod || t.moduleCode === mod;
      const matchType = !type || t.reportType === type;
      return matchMod && matchType;
    });
  });

  // ID de la plantilla asignada por defecto a la sucursal actual
  readonly currentBranchDefaultTemplateId = computed(() => {
    const branchId = this.currentBranchId();
    const assignments = this.reportingService.assignments();
    const mod = this.activeModuleFilter();
    const type = this.activeTypeFilter();

    const branchAss = assignments.find(
      (a) => a.branchId === branchId && a.moduleCode === mod && a.reportType === type
    );
    if (branchAss) return branchAss.templateId;

    const companyAss = assignments.find(
      (a) => !a.branchId && a.moduleCode === mod && a.reportType === type
    );
    return companyAss?.templateId || null;
  });

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    const branchId = this.currentBranchId();
    this.reportingService.getTemplates(this.activeModuleFilter(), this.activeTypeFilter()).subscribe({
      next: (list) => {
        if (list.length > 0 && !this.selectedTemplate()) {
          this.selectedTemplate.set(list[0]);
        }
      },
    });

    this.reportingService.getAssignments(branchId).subscribe();
  }

  selectTemplate(tpl: ReportTemplate): void {
    this.selectedTemplate.set(tpl);
  }

  // Define plantilla por defecto para la sucursal activa o nivel empresa
  setAsDefault(tpl: ReportTemplate, scope: 'branch' | 'company'): void {
    const branchId = scope === 'branch' ? this.currentBranchId() : null;

    this.reportingService
      .setAssignment({
        branchId,
        moduleCode: tpl.moduleCode,
        reportType: tpl.reportType,
        templateId: tpl.id,
      })
      .subscribe({
        next: () => {
          const scopeLabel = scope === 'branch' ? 'la sucursal actual' : 'toda la empresa';
          this.feedbackMessage.set({
            type: 'success',
            text: `Plantilla "${tpl.name}" establecida por defecto para ${scopeLabel}.`,
          });
          this.reportingService.getAssignments(this.currentBranchId()).subscribe();
        },
        error: () => {
          this.feedbackMessage.set({
            type: 'error',
            text: 'Error al establecer la plantilla por defecto.',
          });
        },
      });
  }

  // Iniciar clonación de plantilla existente
  openCloneModal(tpl: ReportTemplate): void {
    this.isCloning.set(true);
    this.editingTemplateId.set(null);
    this.formCode.set(`${tpl.code}_CUSTOM`);
    this.formName.set(`${tpl.name} (Personalizada)`);
    this.formModuleCode.set(tpl.moduleCode);
    this.formReportType.set(tpl.reportType);
    this.formPaperFormat.set(tpl.paperFormat);
    this.formStylePreset.set(tpl.stylePreset);
    this.formHtmlTemplate.set(tpl.htmlTemplate);
    this.formCssStyles.set(tpl.cssStyles);
    this.showEditModal.set(true);
  }

  // Iniciar edición de plantilla personalizada propia
  openEditModal(tpl: ReportTemplate): void {
    if (tpl.isSystemPreset) {
      this.openCloneModal(tpl);
      return;
    }

    this.isCloning.set(false);
    this.editingTemplateId.set(tpl.id);
    this.formCode.set(tpl.code);
    this.formName.set(tpl.name);
    this.formModuleCode.set(tpl.moduleCode);
    this.formReportType.set(tpl.reportType);
    this.formPaperFormat.set(tpl.paperFormat);
    this.formStylePreset.set(tpl.stylePreset);
    this.formHtmlTemplate.set(tpl.htmlTemplate);
    this.formCssStyles.set(tpl.cssStyles);
    this.showEditModal.set(true);
  }

  closeEditModal(): void {
    this.showEditModal.set(false);
    this.editingTemplateId.set(null);
  }

  saveTemplate(): void {
    if (!this.formName().trim() || !this.formHtmlTemplate().trim()) {
      this.feedbackMessage.set({
        type: 'error',
        text: 'Por favor complete el nombre y el HTML de la plantilla.',
      });
      return;
    }

    this.isSaving.set(true);

    if (this.isCloning()) {
      const req: CreateReportTemplateRequest = {
        code: this.formCode().trim().toUpperCase(),
        name: this.formName().trim(),
        moduleCode: this.formModuleCode(),
        reportType: this.formReportType(),
        paperFormat: this.formPaperFormat(),
        stylePreset: this.formStylePreset(),
        htmlTemplate: this.formHtmlTemplate(),
        cssStyles: this.formCssStyles(),
      };

      this.reportingService.createTemplate(req).subscribe({
        next: (created) => {
          this.isSaving.set(false);
          this.showEditModal.set(false);
          this.selectedTemplate.set(created);
          this.feedbackMessage.set({
            type: 'success',
            text: `Plantilla personalizada "${created.name}" creada con éxito.`,
          });
        },
        error: (err) => {
          this.isSaving.set(false);
          const msg = err.error?.detail || err.error?.message || 'Error al guardar la plantilla.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
    } else {
      const id = this.editingTemplateId();
      if (!id) return;

      const req: UpdateReportTemplateRequest = {
        name: this.formName().trim(),
        paperFormat: this.formPaperFormat(),
        stylePreset: this.formStylePreset(),
        htmlTemplate: this.formHtmlTemplate(),
        cssStyles: this.formCssStyles(),
      };

      this.reportingService.updateTemplate(id, req).subscribe({
        next: (updated) => {
          this.isSaving.set(false);
          this.showEditModal.set(false);
          this.selectedTemplate.set(updated);
          this.feedbackMessage.set({
            type: 'success',
            text: `Plantilla "${updated.name}" actualizada con éxito.`,
          });
        },
        error: (err) => {
          this.isSaving.set(false);
          const msg = err.error?.detail || err.error?.message || 'Error al actualizar la plantilla.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
    }
  }

  deleteTemplate(tpl: ReportTemplate): void {
    if (tpl.isSystemPreset) return;

    if (!confirm(`¿Está seguro de eliminar la plantilla personalizada "${tpl.name}"?`)) {
      return;
    }

    this.reportingService.deleteTemplate(tpl.id).subscribe({
      next: () => {
        this.feedbackMessage.set({
          type: 'success',
          text: `Plantilla "${tpl.name}" eliminada.`,
        });
        const remaining = this.filteredTemplates();
        if (remaining.length > 0) {
          this.selectedTemplate.set(remaining[0]);
        } else {
          this.selectedTemplate.set(null);
        }
      },
      error: () => {
        this.feedbackMessage.set({
          type: 'error',
          text: 'Error al eliminar la plantilla.',
        });
      },
    });
  }

  testPrint(tpl: ReportTemplate): void {
    const mockData: SalesReceiptPrintData = {
      brandName: 'RESTAURANTE EL SABOR',
      companyName: 'Gastronomía Boliviana S.A.',
      branchName: 'Sucursal Central',
      ticketNumber: '00142',
      issuedAt: new Date().toLocaleString('es-BO'),
      cashierName: 'María Mendoza',
      modalityLabel: '🍽️ Consumo en Mesa',
      customerName: 'Juan Carlos Pérez',
      items: [
        { name: 'Pique Macho Especial', quantity: 1, unitPrice: 65.0, total: 65.0 },
        { name: 'Cerveza Huari 620ml', quantity: 2, unitPrice: 22.0, total: 44.0 },
      ],
      subtotal: 109.0,
      total: 109.0,
      paymentMethod: 'EFECTIVO',
      notes: 'Impresión de prueba',
    };

    this.reportPrintService.printReceipt(tpl, mockData, this.currentBranchId()).catch((err: unknown) => {
      const detail = err instanceof Error ? err.message : 'No se pudo completar la impresión de prueba.';
      this.feedbackMessage.set({
        type: 'error',
        text: detail,
      });
    });
  }

  onPrinterModeChange(mode: PrinterTransportMode): void {
    this.thermalPrinterService?.updateConfig({ mode });
  }

  onPrinterTcpConfigChange(tcpHost: string, tcpPort: number): void {
    this.thermalPrinterService?.updateConfig({ tcpHost, tcpPort: Number(tcpPort) || 9100 });
  }

  onToggleCashDrawer(openCashDrawer: boolean): void {
    this.thermalPrinterService?.updateConfig({ openCashDrawer });
  }

  async connectBluetoothPrinter(): Promise<void> {
    if (!this.thermalPrinterService) return;
    try {
      const name = await this.thermalPrinterService.pairBluetoothPrinter();
      this.feedbackMessage.set({ type: 'success', text: `Impresora Bluetooth conectada: ${name}` });
    } catch (err: unknown) {
      const detail = err instanceof Error ? err.message : 'No se pudo conectar impresora Bluetooth.';
      this.feedbackMessage.set({ type: 'error', text: detail });
    }
  }

  async connectSerialPrinter(): Promise<void> {
    if (!this.thermalPrinterService) return;
    try {
      await this.thermalPrinterService.pairSerialPrinter();
      this.feedbackMessage.set({ type: 'success', text: 'Puerto Serial/USB térmico conectado.' });
    } catch (err: unknown) {
      const detail = err instanceof Error ? err.message : 'No se pudo conectar puerto Serial/USB.';
      this.feedbackMessage.set({ type: 'error', text: detail });
    }
  }
}
