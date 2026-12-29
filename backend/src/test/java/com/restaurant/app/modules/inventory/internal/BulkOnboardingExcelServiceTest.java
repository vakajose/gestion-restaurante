package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.modules.inventory.api.BulkOnboardingRowRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BulkOnboardingExcelServiceTest {

    private final BulkOnboardingExcelService excelService = new BulkOnboardingExcelService();

    @Test
    @DisplayName("Genera plantilla .xlsx nativa con 2 hojas (Articulos y Referencia_Sistema con categorías reales) y la lee con fastexcel-reader")
    void generatesAndParsesXlsxTemplateWithReferenceSheet() throws Exception {
        UUID tenantId = UUID.randomUUID();
        InventoryCategory cat = new InventoryCategory(tenantId, null, "20-PER", "Perecederos", "/root/child/", 1);
        cat.setDefaultItemNature(InventoryItemNature.RAW_MATERIAL);

        byte[] xlsxBytes = excelService.generateXlsxTemplate(List.of(cat));
        assertThat(xlsxBytes).isNotEmpty();

        try (ReadableWorkbook wb = new ReadableWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            assertThat(wb.getSheets().count()).isEqualTo(2);
        }
        try (ReadableWorkbook wb = new ReadableWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            var refSheet = wb.findSheet("Referencia_Sistema").orElseThrow();
            var rows = refSheet.read();
            assertThat(rows).anyMatch(r -> r.getCellCount() >= 2 && "20-PER".equals(r.getCellText(0)));
        }

        List<BulkOnboardingRowRequest> parsed = excelService.parseXlsx(new ByteArrayInputStream(xlsxBytes));
        assertThat(parsed).hasSize(1);
        assertThat(parsed.get(0).name()).isNotBlank();
    }

    @Test
    @DisplayName("Lee filas personalizadas .xlsx con fechas ISO, booleanos y presentación Caja x N")
    void parsesCustomXlsxRowsAccurately() throws Exception {
        byte[] customBytes;
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             Workbook wb = new Workbook(out, "Test", "1.0")) {
            Worksheet ws = wb.newWorksheet("Articulos");
            List<String> headers = BulkOnboardingExcelService.HEADERS;
            for (int i = 0; i < headers.size(); i++) {
                ws.value(0, i, headers.get(i));
            }
            ws.value(1, 0, "SKU-LECHE");
            ws.value(1, 1, "777000111222");
            ws.value(1, 2, "Leche Deslactosada 1L");
            ws.value(1, 3, "20");
            ws.value(1, 4, "RAW_MATERIAL");
            ws.value(1, 5, "UND");
            ws.value(1, 6, "SI");
            ws.value(1, 7, "SI");
            ws.value(1, 8, 15);
            ws.value(1, 9, 10);
            ws.value(1, 10, 24);
            ws.value(1, 11, 8.50);
            ws.value(1, 12, "LOT-LEC-01");
            ws.value(1, 13, "2027-06-30");
            ws.value(1, 14, "Caja x 12");
            ws.value(1, 15, 12);
            ws.value(1, 16, "777000111222-C");
            wb.finish();
            customBytes = out.toByteArray();
        }

        List<BulkOnboardingRowRequest> parsed = excelService.parseXlsx(new ByteArrayInputStream(customBytes));
        assertThat(parsed).hasSize(1);
        BulkOnboardingRowRequest row = parsed.get(0);
        assertThat(row.code()).isEqualTo("SKU-LECHE");
        assertThat(row.barcode()).isEqualTo("777000111222");
        assertThat(row.name()).isEqualTo("Leche Deslactosada 1L");
        assertThat(row.trackLots()).isTrue();
        assertThat(row.trackExpiration()).isTrue();
        assertThat(row.expiryAlertDays()).isEqualTo(15);
        assertThat(row.initialStock()).isEqualByComparingTo("24");
        assertThat(row.unitCost()).isEqualByComparingTo(new BigDecimal("8.5"));
        assertThat(row.lotCode()).isEqualTo("LOT-LEC-01");
        assertThat(row.expirationDate()).isEqualTo(LocalDate.of(2027, 6, 30));
        assertThat(row.packagingName()).isEqualTo("Caja x 12");
        assertThat(row.packagingFactor()).isEqualByComparingTo("12");
    }

    @Test
    @DisplayName("Genera plantilla CSV con UTF-8 BOM y parsea filas CSV con comillas")
    void generatesAndParsesCsvWithUtf8Bom() {
        byte[] csvBytes = excelService.generateCsvTemplate();
        String text = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(text).startsWith("\uFEFFSKU,");

        String customCsv = "\uFEFF" + String.join(",", BulkOnboardingExcelService.HEADERS) + "\n"
            + "CSV-01,777999,\"Agua Mineral, 500ml\",10,MERCHANDISE,UND,NO,NO,,10,50,3.00,,,Pack x 6,6,777999-P\n";
        List<BulkOnboardingRowRequest> parsed = excelService.parseCsv(
            new ByteArrayInputStream(customCsv.getBytes(StandardCharsets.UTF_8))
        );
        assertThat(parsed).hasSize(1);
        assertThat(parsed.get(0).name()).isEqualTo("Agua Mineral, 500ml");
        assertThat(parsed.get(0).packagingName()).isEqualTo("Pack x 6");
        assertThat(parsed.get(0).packagingFactor()).isEqualByComparingTo("6");
    }
}
