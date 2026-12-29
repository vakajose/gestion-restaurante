import { Component, ElementRef, OnInit, ViewChild, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { ReportingService } from '../../../core/reporting/reporting.service';
import { ReportPrintService, resolveCurrencySymbol } from '../../../core/reporting/report-print.service';
import {
  PrinterTransportMode,
  ThermalPrinterService,
} from '../../../core/reporting/thermal-printer.service';
import {
  AnalyticsTablePrintData,
  CreateReportTemplateRequest,
  DEFAULT_REPORT_DOCUMENT_CATALOG,
  PaperFormat,
  ReportDocumentDefinition,
  ReportTemplate,
  ReportVariableDefinition,
  SalesReceiptPrintData,
  ShiftSummaryPrintData,
  StylePreset,
  UpdateReportTemplateRequest,
} from '../../../core/reporting/reporting.models';
import {
  TEMPLATE_SECTION_LABELS,
  TemplateSectionKey,
  VisualTemplateConfig,
  buildTemplateFromVisualConfig,
  getAvailableSectionsForDocument,
  getDefaultVisualConfig,
  parseVisualConfig,
  serializeVisualConfig,
} from '../../../core/reporting/template-visual-builder';
import {
  protectTemplateBlocksInTables,
  repairFosterParentedLoops,
  restoreTemplateBlocksFromDom,
} from '../../../core/reporting/template-engine';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { AuthService } from '../../../core/services/auth.service';
import { CompanyService } from '../../../core/services/company.service';
import { VerticalProfileService } from '../../../core/services/vertical-profile.service';
import {
  BadgeComponent,
  ButtonComponent,
  CardComponent,
  FormFieldComponent,
  IconComponent,
  LifecycleImpactModalComponent,
  ModalComponent,
} from '../../../shared/components/ui';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../../core/models/lifecycle.models';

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
    IconComponent,
    LifecycleImpactModalComponent,
  ],
  templateUrl: './reporting-templates.component.html',
})
export class ReportingTemplatesComponent implements OnInit {
  readonly reportingService = inject(ReportingService);
  readonly reportPrintService = inject(ReportPrintService);
  readonly thermalPrinterService = inject(ThermalPrinterService, { optional: true });
  readonly branchContextService = inject(BranchContextService);
  readonly authService = inject(AuthService);
  readonly companyService = inject(CompanyService, { optional: true });
  readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  private readonly sanitizer = inject(DomSanitizer);

  @ViewChild('wysiwygEditor') wysiwygEditorRef?: ElementRef<HTMLDivElement>;
  @ViewChild('htmlTextarea') htmlTextareaRef?: ElementRef<HTMLTextAreaElement>;

  readonly currentBranchId = computed(() =>
    this.branchContextService.activeBranchId() || this.authService.currentUser()?.branchId || undefined
  );

  readonly isTemplateLifecycleModalOpen = signal<boolean>(false);
  readonly isLoadingTemplateImpact = signal<boolean>(false);
  readonly isSubmittingTemplateLifecycle = signal<boolean>(false);
  readonly templateLifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly pendingLifecycleTemplate = signal<ReportTemplate | null>(null);
  readonly pendingLifecycleAction = signal<LifecycleAction>('DELETE');

  readonly eligibleTemplatesForReassign = computed(() => {
    const current = this.pendingLifecycleTemplate();
    return this.reportingService
      .templates()
      .filter(
        (t) =>
          t.isActive &&
          (!current ||
            (t.id !== current.id &&
              t.moduleCode === current.moduleCode &&
              t.reportType === current.reportType))
      )
      .map((t) => ({ id: t.id, name: `${t.name} (${t.code})` }));
  });

  // Pestaña principal: Plantillas vs Hardware ESC/POS
  readonly mainTab = signal<'templates' | 'hardware'>('templates');

  // Catálogo cerrado de módulos y tipos de reporte
  readonly documentCatalog = computed<ReportDocumentDefinition[]>(() => {
    const svcCatalog = typeof this.reportingService.catalog === 'function'
      ? this.reportingService.catalog()
      : null;
    return svcCatalog && svcCatalog.length > 0 ? svcCatalog : DEFAULT_REPORT_DOCUMENT_CATALOG;
  });

  readonly availableModules = computed(() => {
    const map = new Map<string, string>();
    for (const item of this.documentCatalog()) {
      if (!map.has(item.moduleCode)) {
        map.set(item.moduleCode, item.moduleName);
      }
    }
    return Array.from(map.entries()).map(([code, name]) => ({ code, name }));
  });

  readonly activeModuleFilter = signal<string>('POS');
  readonly activeTypeFilter = signal<string>('SALES_RECEIPT');

  readonly reportTypesForActiveModule = computed(() =>
    this.documentCatalog().filter((item) => item.moduleCode === this.activeModuleFilter())
  );

  readonly activeDocumentDefinition = computed<ReportDocumentDefinition | null>(() => {
    const list = this.documentCatalog();
    return (
      list.find(
        (d) => d.moduleCode === this.activeModuleFilter() && d.reportType === this.activeTypeFilter()
      ) ||
      list[0] ||
      null
    );
  });

  readonly selectedTemplate = signal<ReportTemplate | null>(null);
  readonly feedbackMessage = signal<{ type: 'success' | 'error'; text: string } | null>(null);
  readonly isSaving = signal<boolean>(false);

  // Modal / Editor Híbrido (Visual + WYSIWYG + Código HTML/CSS)
  readonly showEditModal = signal<boolean>(false);
  readonly isCloning = signal<boolean>(false);
  readonly editingTemplateId = signal<string | null>(null);
  readonly editorMode = signal<'visual' | 'wysiwyg' | 'code'>('visual');

  readonly formCode = signal<string>('');
  readonly formName = signal<string>('');
  readonly formModuleCode = signal<string>('POS');
  readonly formReportType = signal<string>('SALES_RECEIPT');
  readonly formPaperFormat = signal<PaperFormat>('ROLL_80MM');
  readonly formStylePreset = signal<StylePreset>('DETAILED');
  readonly formHtmlTemplate = signal<string>('');
  readonly formCssStyles = signal<string>('');
  readonly visualConfig = signal<VisualTemplateConfig>(
    getDefaultVisualConfig('POS', 'SALES_RECEIPT', 'DETAILED')
  );

  readonly sectionLabels = TEMPLATE_SECTION_LABELS;

  readonly availableSectionsToAdd = computed<TemplateSectionKey[]>(() => {
    const allowed = getAvailableSectionsForDocument(this.formModuleCode(), this.formReportType());
    const active = new Set(this.visualConfig().sectionOrder);
    return allowed.filter((s) => !active.has(s));
  });

  readonly activeEditorVariables = computed<ReportVariableDefinition[]>(() => {
    const mod = this.formModuleCode();
    const rep = this.formReportType();
    return (
      this.documentCatalog().find((d) => d.moduleCode === mod && d.reportType === rep)?.variables ||
      DEFAULT_REPORT_DOCUMENT_CATALOG[0].variables
    );
  });

  // Previsualización principal aislada en iframe sandboxed con datos reales de empresa/sucursal
  readonly previewHtml = computed<SafeHtml>(() => {
    const tpl = this.selectedTemplate();
    if (!tpl) {
      return this.sanitizer.bypassSecurityTrustHtml('');
    }
    return this.buildSafePreviewDoc(tpl);
  });

  // Previsualización en vivo del borrador dentro del Editor Dual
  readonly editorPreviewHtml = computed<SafeHtml>(() => {
    if (!this.showEditModal()) {
      return this.sanitizer.bypassSecurityTrustHtml('');
    }
    const draftTemplate: ReportTemplate = {
      id: this.editingTemplateId() || 'draft',
      code: this.formCode() || 'DRAFT',
      name: this.formName() || 'Vista Previa',
      moduleCode: this.formModuleCode(),
      reportType: this.formReportType(),
      paperFormat: this.formPaperFormat(),
      stylePreset: this.formStylePreset(),
      htmlTemplate: this.formHtmlTemplate(),
      cssStyles: this.formCssStyles(),
      visualConfig: serializeVisualConfig(this.visualConfig()),
      isSystemPreset: false,
      isActive: true,
    };
    return this.buildSafePreviewDoc(draftTemplate);
  });

  readonly filteredTemplates = computed(() => {
    const list = this.reportingService.templates();
    const mod = this.activeModuleFilter();
    const type = this.activeTypeFilter();
    return list.filter((t) => (!mod || t.moduleCode === mod) && (!type || t.reportType === type));
  });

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
    this.reportingService.getCatalog?.()?.subscribe?.({ error: () => undefined });
    if (this.companyService && !this.companyService.currentCompany?.()) {
      this.companyService.getCompany?.()?.subscribe?.({ error: () => undefined });
    }
    this.loadData();
  }

  setMainTab(tab: 'templates' | 'hardware'): void {
    this.mainTab.set(tab);
  }

  switchModule(moduleCode: string): void {
    this.activeModuleFilter.set(moduleCode);
    const matchingTypes = this.documentCatalog().filter((d) => d.moduleCode === moduleCode);
    if (matchingTypes.length > 0 && !matchingTypes.some((d) => d.reportType === this.activeTypeFilter())) {
      this.activeTypeFilter.set(matchingTypes[0].reportType);
    }
    this.selectedTemplate.set(null);
    this.loadData();
  }

  switchReportType(reportType: string): void {
    this.activeTypeFilter.set(reportType);
    this.selectedTemplate.set(null);
    this.loadData();
  }

  loadData(): void {
    const branchId = this.currentBranchId();
    this.reportingService.getTemplates(this.activeModuleFilter(), this.activeTypeFilter()).subscribe({
      next: (list) => {
        const current = this.selectedTemplate();
        const stillExists = current ? list.find((t) => t.id === current.id) : null;
        if (stillExists) {
          this.selectedTemplate.set(stillExists);
        } else if (list.length > 0) {
          this.selectedTemplate.set(list[0]);
        } else {
          this.selectedTemplate.set(null);
        }
      },
    });

    this.reportingService.getAssignments(branchId).subscribe();
  }

  selectTemplate(tpl: ReportTemplate): void {
    this.selectedTemplate.set(tpl);
  }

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

  openCloneModal(tpl: ReportTemplate): void {
    this.isCloning.set(true);
    this.editingTemplateId.set(null);
    this.formCode.set(`${tpl.code}_CUSTOM`);
    this.formName.set(`${tpl.name} (Personalizada)`);
    this.formModuleCode.set(tpl.moduleCode);
    this.formReportType.set(tpl.reportType);
    this.formPaperFormat.set(tpl.paperFormat);
    this.formStylePreset.set(tpl.stylePreset);
    this.formHtmlTemplate.set(repairFosterParentedLoops(tpl.htmlTemplate));
    this.formCssStyles.set(tpl.cssStyles);
    this.visualConfig.set(
      parseVisualConfig(tpl.visualConfig, tpl.moduleCode, tpl.reportType, tpl.stylePreset)
    );
    this.editorMode.set('visual');
    this.showEditModal.set(true);
  }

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
    this.formHtmlTemplate.set(repairFosterParentedLoops(tpl.htmlTemplate));
    this.formCssStyles.set(tpl.cssStyles);
    this.visualConfig.set(
      parseVisualConfig(tpl.visualConfig, tpl.moduleCode, tpl.reportType, tpl.stylePreset)
    );
    this.editorMode.set('visual');
    this.showEditModal.set(true);
  }

  closeEditModal(): void {
    this.showEditModal.set(false);
    this.editingTemplateId.set(null);
  }

  setEditorMode(mode: 'visual' | 'wysiwyg' | 'code'): void {
    this.editorMode.set(mode);
    if (mode === 'wysiwyg') {
      setTimeout(() => this.syncWysiwygCanvasFromHtml(), 0);
    }
  }

  private syncWysiwygCanvasFromHtml(): void {
    const el = this.wysiwygEditorRef?.nativeElement;
    if (!el) return;
    const rawHtml = repairFosterParentedLoops(this.formHtmlTemplate());
    const safe =
      typeof this.reportPrintService.sanitizeHtml === 'function'
        ? this.reportPrintService.sanitizeHtml(rawHtml)
        : rawHtml;
    el.innerHTML = protectTemplateBlocksInTables(safe);
  }

  onWysiwygInput(): void {
    const el = this.wysiwygEditorRef?.nativeElement;
    if (!el) return;
    this.formHtmlTemplate.set(restoreTemplateBlocksFromDom(el.innerHTML));
  }

  execWysiwygCommand(command: string): void {
    if (typeof document === 'undefined') return;
    const el = this.wysiwygEditorRef?.nativeElement;
    if (el) {
      el.focus();
    }
    try {
      document.execCommand(command, false);
      this.onWysiwygInput();
    } catch {
      // Ignorar en entornos headless sin soporte execCommand
    }
  }

  insertVariableToken(key: string): void {
    const token = `{{${key}}}`;
    if (this.editorMode() === 'wysiwyg') {
      const el = this.wysiwygEditorRef?.nativeElement;
      if (el) {
        el.focus();
        try {
          if (typeof document !== 'undefined' && document.execCommand) {
            document.execCommand('insertText', false, token);
            this.onWysiwygInput();
            return;
          }
        } catch {
          // fallback abajo
        }
        el.innerHTML = `${el.innerHTML}${token}`;
        this.onWysiwygInput();
        return;
      }
    }

    const textarea = this.htmlTextareaRef?.nativeElement;
    const current = this.formHtmlTemplate();
    if (textarea && typeof textarea.selectionStart === 'number') {
      const start = textarea.selectionStart;
      const end = textarea.selectionEnd ?? start;
      this.formHtmlTemplate.set(current.slice(0, start) + token + current.slice(end));
    } else {
      this.formHtmlTemplate.set(`${current}${token}`);
    }
  }

  updateVisualField<K extends keyof VisualTemplateConfig>(
    key: K,
    value: VisualTemplateConfig[K]
  ): void {
    const sectionSyncMap: Partial<Record<keyof VisualTemplateConfig, TemplateSectionKey>> = {
      showNotes: 'notes',
      showCustomNote: 'customNote',
      showSignatures: 'signatures',
      showKpis: 'kpis',
    };
    const mappedSection = sectionSyncMap[key];

    if (mappedSection && typeof value === 'boolean') {
      if (value) {
        this.addVisualSection(mappedSection);
      } else {
        this.removeVisualSection(mappedSection);
      }
      return;
    }

    this.visualConfig.update((prev) => ({ ...prev, [key]: value }));
    this.rebuildFromVisualConfig();
  }

  onFormFormatOrStyleChange(): void {
    if (this.editorMode() === 'visual') {
      this.rebuildFromVisualConfig();
    }
  }

  addVisualSection(section: TemplateSectionKey): void {
    this.visualConfig.update((prev) => {
      const nextOrder = [...prev.sectionOrder];
      if (!nextOrder.includes(section)) {
        const footerIdx = nextOrder.indexOf('footer');
        if (footerIdx >= 0 && section !== 'footer') {
          nextOrder.splice(footerIdx, 0, section);
        } else {
          nextOrder.push(section);
        }
      }
      return {
        ...prev,
        sectionOrder: nextOrder,
        ...(section === 'notes' ? { showNotes: true } : {}),
        ...(section === 'customNote' ? { showCustomNote: true } : {}),
        ...(section === 'signatures' ? { showSignatures: true } : {}),
        ...(section === 'kpis' ? { showKpis: true } : {}),
      };
    });
    this.rebuildFromVisualConfig();
  }

  removeVisualSection(section: TemplateSectionKey): void {
    this.visualConfig.update((prev) => {
      if (prev.sectionOrder.length <= 1) {
        return prev;
      }
      const nextOrder = prev.sectionOrder.filter((s) => s !== section);
      return {
        ...prev,
        sectionOrder: nextOrder,
        ...(section === 'notes' ? { showNotes: false } : {}),
        ...(section === 'customNote' ? { showCustomNote: false } : {}),
        ...(section === 'signatures' ? { showSignatures: false } : {}),
        ...(section === 'kpis' ? { showKpis: false } : {}),
      };
    });
    this.rebuildFromVisualConfig();
  }

  moveVisualSection(index: number, delta: -1 | 1): void {
    const targetIndex = index + delta;
    const currentOrder = [...this.visualConfig().sectionOrder];
    if (
      index < 0 ||
      targetIndex < 0 ||
      index >= currentOrder.length ||
      targetIndex >= currentOrder.length
    ) {
      return;
    }
    const [moved] = currentOrder.splice(index, 1);
    currentOrder.splice(targetIndex, 0, moved);
    this.visualConfig.update((prev) => ({ ...prev, sectionOrder: currentOrder }));
    this.rebuildFromVisualConfig();
  }

  rebuildFromVisualConfig(): void {
    const compiled = buildTemplateFromVisualConfig(
      this.formModuleCode(),
      this.formReportType(),
      this.formPaperFormat(),
      this.formStylePreset(),
      this.visualConfig()
    );
    this.formHtmlTemplate.set(compiled.htmlTemplate);
    this.formCssStyles.set(compiled.cssStyles);
  }

  getSectionLabel(key: TemplateSectionKey): string {
    return TEMPLATE_SECTION_LABELS[key] || key;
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
    const visualJson = serializeVisualConfig(this.visualConfig());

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
        visualConfig: visualJson,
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
        visualConfig: visualJson,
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

  toggleTemplateStatus(tpl: ReportTemplate): void {
    if (tpl.isSystemPreset) return;
    if (!tpl.isActive) {
      this.reportingService.toggleTemplateStatus(tpl.id, true).subscribe({
        next: (updated) => {
          if (this.selectedTemplate()?.id === updated.id) {
            this.selectedTemplate.set(updated);
          }
          this.feedbackMessage.set({
            type: 'success',
            text: `Plantilla "${updated.name}" activada.`,
          });
        },
        error: (err) => {
          const msg = err.error?.detail || err.error?.message || 'Error al activar la plantilla.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
      return;
    }
    this.openTemplateLifecycleModal(tpl, 'DISABLE');
  }

  deleteTemplate(tpl: ReportTemplate): void {
    if (tpl.isSystemPreset) return;
    this.openTemplateLifecycleModal(tpl, 'DELETE');
  }

  private openTemplateLifecycleModal(tpl: ReportTemplate, action: LifecycleAction): void {
    this.pendingLifecycleTemplate.set(tpl);
    this.pendingLifecycleAction.set(action);
    this.templateLifecycleImpact.set(null);
    this.isTemplateLifecycleModalOpen.set(true);
    this.isLoadingTemplateImpact.set(true);

    this.reportingService.getTemplateLifecycleImpact(tpl.id, action).subscribe({
      next: (impact) => {
        this.templateLifecycleImpact.set(impact);
        this.isLoadingTemplateImpact.set(false);
      },
      error: (err) => {
        this.isLoadingTemplateImpact.set(false);
        this.closeTemplateLifecycleModal();
        const msg = err.error?.detail || err.error?.message || 'Error al analizar asignaciones de la plantilla.';
        this.feedbackMessage.set({ type: 'error', text: msg });
      },
    });
  }

  confirmTemplateLifecycleExecution(execution: LifecycleExecutionRequest): void {
    const tpl = this.pendingLifecycleTemplate();
    const action = this.pendingLifecycleAction();
    if (!tpl) return;

    this.isSubmittingTemplateLifecycle.set(true);
    if (action === 'DELETE') {
      this.reportingService.deleteTemplate(tpl.id, execution).subscribe({
        next: () => {
          this.closeTemplateLifecycleModal();
          this.reportingService.getAssignments(this.currentBranchId()).subscribe();
          this.feedbackMessage.set({
            type: 'success',
            text: `Plantilla "${tpl.name}" archivada.`,
          });
          const remaining = this.filteredTemplates();
          this.selectedTemplate.set(remaining.length > 0 ? remaining[0] : null);
        },
        error: (err) => {
          this.isSubmittingTemplateLifecycle.set(false);
          const msg = err.error?.detail || err.error?.message || 'Error al archivar la plantilla.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
    } else {
      this.reportingService.toggleTemplateStatus(tpl.id, false, execution).subscribe({
        next: (updated) => {
          this.closeTemplateLifecycleModal();
          this.reportingService.getAssignments(this.currentBranchId()).subscribe();
          if (this.selectedTemplate()?.id === updated.id) {
            this.selectedTemplate.set(updated);
          }
          this.feedbackMessage.set({
            type: 'success',
            text: `Plantilla "${updated.name}" pausada.`,
          });
        },
        error: (err) => {
          this.isSubmittingTemplateLifecycle.set(false);
          const msg = err.error?.detail || err.error?.message || 'Error al pausar la plantilla.';
          this.feedbackMessage.set({ type: 'error', text: msg });
        },
      });
    }
  }

  closeTemplateLifecycleModal(): void {
    this.isTemplateLifecycleModalOpen.set(false);
    this.templateLifecycleImpact.set(null);
    this.pendingLifecycleTemplate.set(null);
    this.isSubmittingTemplateLifecycle.set(false);
  }

  testPrint(tpl: ReportTemplate): void {
    const context = this.buildLiveSampleContext(tpl);
    if (tpl.moduleCode === 'POS' && tpl.reportType === 'SALES_RECEIPT') {
      this.reportPrintService
        .printReceipt(tpl, context as unknown as SalesReceiptPrintData, this.currentBranchId())
        .catch((err: unknown) => {
          const detail =
            err instanceof Error ? err.message : 'No se pudo completar la impresión de prueba.';
          this.feedbackMessage.set({ type: 'error', text: detail });
        });
      return;
    }

    if (typeof this.reportPrintService.printDocument === 'function') {
      this.reportPrintService.printDocument(tpl, context, tpl.name).catch((err: unknown) => {
        const detail =
          err instanceof Error ? err.message : 'No se pudo completar la impresión de prueba.';
        this.feedbackMessage.set({ type: 'error', text: detail });
      });
    }
  }

  private buildSafePreviewDoc(tpl: ReportTemplate): SafeHtml {
    const sampleData = this.buildLiveSampleContext(tpl);
    let rendered: string;
    if (
      tpl.moduleCode === 'POS' &&
      tpl.reportType === 'SALES_RECEIPT'
    ) {
      rendered = this.reportPrintService.interpolateTemplate(
        tpl,
        sampleData as unknown as SalesReceiptPrintData
      );
    } else if (typeof this.reportPrintService.renderDocument === 'function') {
      rendered = this.reportPrintService.renderDocument(tpl, sampleData);
    } else {
      rendered = this.reportPrintService.interpolateTemplate(
        tpl,
        sampleData as unknown as SalesReceiptPrintData
      );
    }

    const pageCss = this.reportPrintService.getExactPageCss(tpl.paperFormat);
    const previewResetCss =
      'html, body { max-width: 100%; box-sizing: border-box; margin: 0 auto; overflow-x: hidden; }';
    const doc = `<!doctype html><html><head><meta charset="utf-8"><style>${pageCss}\n${tpl.cssStyles}\n${previewResetCss}</style></head><body>${rendered}</body></html>`;

    return this.sanitizer.bypassSecurityTrustHtml(doc);
  }

  private buildLiveSampleContext(tpl: ReportTemplate): Record<string, unknown> {
    const company = this.companyService?.currentCompany?.() ?? null;
    const branch =
      typeof this.branchContextService.activeBranch === 'function'
        ? this.branchContextService.activeBranch()
        : null;
    const verticalCode =
      company?.businessVertical ||
      this.verticalProfileService?.verticalCode?.() ||
      'RESTAURANT';

    const legalName = company?.legalName || (verticalCode === 'GYM' ? 'Mi Gimnasio & Club' : 'Mi Empresa Comercial S.R.L.');
    const nit = company?.nitOrTaxId || '1020304050';
    const logoUrl = company?.logoUrl || '';
    const branchName = branch?.name || 'Sucursal Central';
    const branchAddress = branch?.address || 'Av. Principal #420';
    const branchPhone = branch?.phone || '+591 4 4251020';
    const currency = resolveCurrencySymbol(branch?.currency);
    const visualCfg = parseVisualConfig(
      tpl.visualConfig,
      tpl.moduleCode,
      tpl.reportType,
      tpl.stylePreset
    );

    if (tpl.moduleCode === 'FINANCE' || tpl.reportType === 'SHIFT_SUMMARY') {
      const sampleShift: ShiftSummaryPrintData = {
        company: { legalName, nit, logoUrl },
        branch: { name: branchName, address: branchAddress, phone: branchPhone, currency: branch?.currency || 'BOB' },
        currency,
        docTitle: visualCfg.title || 'ACTA DE ARQUEO Y CIERRE DE TURNO',
        footerMessage: visualCfg.footerMessage || 'Comprobante interno de control financiero.',
        shiftCode: 'A4F9C102',
        statusLabel: 'CERRADO',
        cashierName: this.authService.currentUser()?.username || 'María Mendoza',
        openedAt: '09/12/2026 08:00',
        closedAt: '09/12/2026 16:00',
        salesByMethod: [
          { label: 'Efectivo (CASH)', amountFormatted: '950.00' },
          { label: 'Pago QR', amountFormatted: '620.00' },
          { label: 'Tarjeta (CARD)', amountFormatted: '180.00' },
          { label: 'Transferencia', amountFormatted: '100.00' },
        ],
        totalSalesFormatted: '1850.00',
        initialCashFormatted: '200.00',
        totalCashSalesFormatted: '950.00',
        totalCashExpensesFormatted: '50.00',
        totalCashRefundsFormatted: '0.00',
        expectedCashFormatted: '1100.00',
        actualCashFormatted: '1100.00',
        differenceFormatted: '0.00',
        closingNotes: 'Caja cuadrada sin novedades.',
      };
      return sampleShift as unknown as Record<string, unknown>;
    }

    if (tpl.moduleCode === 'REPORTS' || tpl.reportType === 'ANALYTICS_TABLE') {
      const isGym = verticalCode === 'GYM';
      const sampleReport: AnalyticsTablePrintData = {
        company: { legalName, nit, logoUrl },
        branch: { name: branchName, address: branchAddress, phone: branchPhone, currency: branch?.currency || 'BOB' },
        currency,
        reportTitle: isGym ? 'Reporte de Accesos y Afluencia' : 'Reporte Ejecutivo de Operaciones',
        reportSubtitle: `${branchName} · Rango 01/12/2026 al 09/12/2026`,
        generatedAt: new Date().toLocaleString('es-BO'),
        footerMessage: visualCfg.footerMessage || 'Reporte emitido desde el Centro de Reportería.',
        kpis: [
          { label: isGym ? 'Ingresos Totales' : 'Registros', value: '148' },
          { label: 'Autorizados', value: '142' },
          { label: 'En Gracia', value: '4' },
          { label: 'Denegados', value: '2' },
        ],
        columns: isGym
          ? ['Fecha / Hora', 'Socio', 'Credencial', 'Decisión', 'Plan']
          : ['Fecha / Hora', 'Concepto', 'Referencia', 'Estado', 'Total'],
        rows: isGym
          ? [
              ['09/12 08:15', 'Carlos Mendoza', 'QR_CAMERA', 'GRANTED', 'Plan Mensual Full'],
              ['09/12 09:02', 'Lucía Rojas', 'CI_MANUAL', 'GRANTED', 'Pack 12 Sesiones'],
              ['09/12 10:40', 'Jorge Morales', 'KIOSK_USB', 'DENIED', 'Plan Vencido'],
            ]
          : [
              ['09/12 12:20', 'Combo Ejecutivo', 'T-0141', 'PAID', '48.00'],
              ['09/12 13:05', 'Almuerzo Especial', 'T-0142', 'PAID', '65.00'],
            ],
      };
      return sampleReport as unknown as Record<string, unknown>;
    }

    const sampleItems =
      verticalCode === 'GYM'
        ? [
            { name: 'Mensualidad Full Acceso', quantity: 1, unitPrice: 250.0, total: 250.0 },
            { name: 'Botella Agua Mineral 600ml', quantity: 2, unitPrice: 8.0, total: 16.0 },
          ]
        : verticalCode === 'RETAIL'
        ? [
            { name: 'Producto Principal', quantity: 2, unitPrice: 45.0, total: 90.0 },
            { name: 'Accesorio Complementario', quantity: 1, unitPrice: 24.0, total: 24.0 },
          ]
        : [
            { name: 'Menú Ejecutivo Completo', quantity: 1, unitPrice: 48.0, total: 48.0 },
            { name: 'Jugo Natural 500ml', quantity: 2, unitPrice: 12.0, total: 24.0 },
          ];

    const subtotal = sampleItems.reduce((acc, i) => acc + i.total, 0);
    const sampleReceipt: SalesReceiptPrintData = {
      brandName: legalName,
      companyName: legalName,
      branchName,
      company: { legalName, nit, logoUrl },
      branch: { name: branchName, address: branchAddress, phone: branchPhone, currency: branch?.currency || 'BOB' },
      currency,
      docTitle: visualCfg.title || 'COMPROBANTE DE VENTA',
      footerMessage: visualCfg.footerMessage || '¡Gracias por su preferencia!',
      ticketNumber: 'T-00142',
      issuedAt: new Date().toLocaleString('es-BO'),
      cashierName: this.authService.currentUser()?.username || 'María Mendoza',
      modalityLabel: verticalCode === 'GYM' ? 'En Recepción' : 'En Mesa',
      customerName: 'Carlos Mendoza',
      customerDocument: '7845120',
      items: sampleItems,
      subtotal,
      discounts: [{ label: 'Descuento Cliente Frecuente', amount: 10.0 }],
      total: subtotal - 10.0,
      paymentMethod: `MIXTO (QR ${currency} 60.00 + Efectivo ${currency} ${(subtotal - 70).toFixed(2)})`,
      payments: [
        { method: 'QR', label: 'QR', amount: 60.0, amountFormatted: '60.00' },
        {
          method: 'CASH',
          label: 'Efectivo',
          amount: Math.max(0, subtotal - 70),
          amountFormatted: Math.max(0, subtotal - 70).toFixed(2),
        },
      ],
      amountTendered: subtotal,
      changeAmount: 10.0,
      receiptPrintCount: 1,
      isReprint: false,
      notes: 'Ejemplo con datos reales de su empresa y sucursal.',
    };
    return sampleReceipt as unknown as Record<string, unknown>;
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
