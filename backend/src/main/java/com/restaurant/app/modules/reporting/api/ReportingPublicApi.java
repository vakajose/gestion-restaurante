package com.restaurant.app.modules.reporting.api;

import java.util.List;
import java.util.UUID;

public interface ReportingPublicApi {

    /**
     * Resuelve jerárquicamente la plantilla aplicable:
     * 1. Asignación específica por sucursal (branchId)
     * 2. Asignación por defecto de empresa (branchId IS NULL)
     * 3. Preset de sistema activo para el módulo y tipo de reporte
     */
    ReportTemplateDto resolveTemplate(UUID tenantId, UUID branchId, String moduleCode, String reportType);

    /**
     * Obtiene las plantillas disponibles para el tenant (incluyendo presets del sistema).
     */
    List<ReportTemplateDto> getTemplates(UUID tenantId, String moduleCode, String reportType);

    /**
     * Obtiene una plantilla por su ID validando acceso del tenant (o si es preset global).
     */
    ReportTemplateDto getTemplateById(UUID tenantId, UUID templateId);

    /**
     * Lista el catálogo cerrado de tipos de documentos y sus variables disponibles.
     */
    List<ReportDocumentDefinitionDto> getDocumentCatalog();
}
