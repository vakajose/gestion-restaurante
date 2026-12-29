package com.restaurant.app.modules.reporting.internal;

import com.restaurant.app.modules.reporting.api.PaperFormat;
import com.restaurant.app.modules.reporting.api.ReportDocumentDefinitionDto;
import com.restaurant.app.modules.reporting.api.ReportVariableDto;

import java.util.List;

final class ReportDocumentCatalog {

    private static final List<ReportVariableDto> COMPANY_AND_BRANCH_VARS = List.of(
        new ReportVariableDto("company.legalName", "Razón Social / Marca", "Empresa", "Mi Negocio S.R.L."),
        new ReportVariableDto("company.nit", "NIT / RUC / ID Tributario", "Empresa", "1020304050"),
        new ReportVariableDto("company.logoUrl", "URL Logo de Empresa", "Empresa", ""),
        new ReportVariableDto("branch.name", "Nombre de Sucursal", "Sucursal", "Sucursal Central"),
        new ReportVariableDto("branch.address", "Dirección de Sucursal", "Sucursal", "Av. Ballivián #420"),
        new ReportVariableDto("branch.phone", "Teléfono de Sucursal", "Sucursal", "+591 4 4251020"),
        new ReportVariableDto("currency", "Símbolo de Moneda", "Sucursal", "Bs.")
    );

    private static final List<ReportDocumentDefinitionDto> CATALOG = List.of(
        new ReportDocumentDefinitionDto(
            "POS",
            "Punto de Venta (POS)",
            "SALES_RECEIPT",
            "Comprobante / Nota de Venta",
            "Ticket térmico o nota formal emitida al confirmar una venta en POS, Control de Caja y Auditoría de Turnos.",
            "POS · Control de Caja · Finanzas",
            List.of(PaperFormat.ROLL_58MM, PaperFormat.ROLL_80MM, PaperFormat.LETTER),
            concat(
                COMPANY_AND_BRANCH_VARS,
                List.of(
                    new ReportVariableDto("docTitle", "Título del Comprobante", "Documento", "COMPROBANTE DE VENTA"),
                    new ReportVariableDto("ticketNumber", "Número de Ticket", "Documento", "T-00142"),
                    new ReportVariableDto("issuedAt", "Fecha y Hora de Emisión", "Documento", "09/12/2026 15:40"),
                    new ReportVariableDto("cashierName", "Nombre del Cajero", "Documento", "María Mendoza"),
                    new ReportVariableDto("modalityLabel", "Modalidad de Venta", "Documento", "En Mesa / Mostrador"),
                    new ReportVariableDto("customerName", "Nombre del Cliente", "Documento", "Carlos Mendoza"),
                    new ReportVariableDto("customerDocument", "CI / NIT del Cliente", "Documento", "7845120"),
                    new ReportVariableDto("isReprint", "Indicador de Reimpresión (booleano)", "Documento", "false"),
                    new ReportVariableDto("receiptPrintCount", "Número de Impresiones", "Documento", "1"),
                    new ReportVariableDto("items", "Lista de Ítems ({{#each items}})", "Detalle", "items"),
                    new ReportVariableDto("subtotalFormatted", "Subtotal Formateado", "Totales", "124.00"),
                    new ReportVariableDto("discounts", "Lista de Descuentos ({{#each discounts}})", "Totales", "discounts"),
                    new ReportVariableDto("totalFormatted", "Total Final Formateado", "Totales", "114.00"),
                    new ReportVariableDto("paymentMethod", "Resumen Método de Pago", "Pagos", "MIXTO (QR + Efectivo)"),
                    new ReportVariableDto("payments", "Desglose de Pagos ({{#each payments}})", "Pagos", "payments"),
                    new ReportVariableDto("amountTenderedFormatted", "Monto Recibido", "Pagos", "120.00"),
                    new ReportVariableDto("changeAmountFormatted", "Vuelto Entregado", "Pagos", "6.00"),
                    new ReportVariableDto("notesText", "Nota / Observación de Venta", "Pie", "Sin observaciones"),
                    new ReportVariableDto("footerMessage", "Mensaje al Pie", "Pie", "¡Gracias por su preferencia!")
                )
            )
        ),
        new ReportDocumentDefinitionDto(
            "FINANCE",
            "Caja y Finanzas",
            "SHIFT_SUMMARY",
            "Resumen / Acta de Cierre de Turno",
            "Arqueo de efectivo y desglose real por método de pago utilizado en Control de Caja y Detalle de Turno.",
            "Control de Caja · Auditoría de Turnos",
            List.of(PaperFormat.ROLL_80MM, PaperFormat.LETTER),
            concat(
                COMPANY_AND_BRANCH_VARS,
                List.of(
                    new ReportVariableDto("docTitle", "Título del Acta / Resumen", "Documento", "CIERRE Y ARQUEO DE CAJA"),
                    new ReportVariableDto("shiftCode", "Código Corto de Turno", "Documento", "A1B2C3D4"),
                    new ReportVariableDto("statusLabel", "Estado del Turno", "Documento", "CERRADO"),
                    new ReportVariableDto("cashierName", "Cajero Responsable", "Documento", "Carlos Pérez"),
                    new ReportVariableDto("openedAt", "Fecha de Apertura", "Documento", "09/12/2026 08:00"),
                    new ReportVariableDto("closedAt", "Fecha de Cierre", "Documento", "09/12/2026 16:00"),
                    new ReportVariableDto("salesByMethod", "Desglose por Método ({{#each salesByMethod}})", "Pagos", "salesByMethod"),
                    new ReportVariableDto("totalSalesFormatted", "Total Vendido en Turno", "Totales", "1850.00"),
                    new ReportVariableDto("initialCashFormatted", "Fondo Inicial de Caja", "Totales", "200.00"),
                    new ReportVariableDto("totalCashSalesFormatted", "Ingresos en Efectivo", "Totales", "950.00"),
                    new ReportVariableDto("totalCashExpensesFormatted", "Gastos en Efectivo", "Totales", "50.00"),
                    new ReportVariableDto("totalCashRefundsFormatted", "Reembolsos en Efectivo", "Totales", "0.00"),
                    new ReportVariableDto("expectedCashFormatted", "Efectivo Esperado en Gaveta", "Totales", "1100.00"),
                    new ReportVariableDto("actualCashFormatted", "Efectivo Contado (Arqueo)", "Totales", "1100.00"),
                    new ReportVariableDto("differenceFormatted", "Diferencia Sobrante / Faltante", "Totales", "0.00"),
                    new ReportVariableDto("closingNotes", "Observaciones de Cierre", "Pie", "Sin novedades"),
                    new ReportVariableDto("footerMessage", "Mensaje al Pie", "Pie", "Comprobante interno de control financiero.")
                )
            )
        ),
        new ReportDocumentDefinitionDto(
            "REPORTS",
            "Centro de Reportería",
            "ANALYTICS_TABLE",
            "Reporte Ejecutivo de Consulta",
            "Impresión formal desde /reports con cabecera de empresa, tarjetas resumen KPI y tabla dinámica de resultados.",
            "Centro de Reportería Interactiva (/reports)",
            List.of(PaperFormat.LETTER),
            concat(
                COMPANY_AND_BRANCH_VARS,
                List.of(
                    new ReportVariableDto("reportTitle", "Título del Reporte", "Documento", "Reporte de Accesos y Afluencia"),
                    new ReportVariableDto("reportSubtitle", "Subtítulo / Periodo", "Documento", "Sucursal Central · 01/12/2026 a 09/12/2026"),
                    new ReportVariableDto("generatedAt", "Fecha y Hora de Generación", "Documento", "09/12/2026 15:45"),
                    new ReportVariableDto("kpis", "Tarjetas Resumen ({{#each kpis}})", "Resumen", "kpis"),
                    new ReportVariableDto("columns", "Encabezados de Tabla ({{#each columns}})", "Tabla", "columns"),
                    new ReportVariableDto("rows", "Filas de Tabla ({{#each rows}})", "Tabla", "rows"),
                    new ReportVariableDto("footerMessage", "Mensaje al Pie", "Pie", "Reporte emitido desde el Centro de Reportería.")
                )
            )
        )
    );

    private ReportDocumentCatalog() {}

    static List<ReportDocumentDefinitionDto> all() {
        return CATALOG;
    }

    private static List<ReportVariableDto> concat(List<ReportVariableDto> base, List<ReportVariableDto> extra) {
        return java.util.stream.Stream.concat(base.stream(), extra.stream()).toList();
    }
}
