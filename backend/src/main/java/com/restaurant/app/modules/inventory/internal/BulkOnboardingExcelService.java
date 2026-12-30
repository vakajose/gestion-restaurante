package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.inventory.api.BulkOnboardingRowRequest;
import com.restaurant.app.modules.inventory.api.InventoryItemNature;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.dhatim.fastexcel.reader.Sheet;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
class BulkOnboardingExcelService {

    static final List<String> HEADERS = List.of(
        "SKU",
        "Codigo_Barras",
        "Nombre",
        "Categoria_Codigo",
        "Naturaleza",
        "Unidad_Base",
        "Controla_Lotes",
        "Controla_Vencimiento",
        "Dias_Alerta_Vencimiento",
        "Stock_Minimo",
        "Stock_Inicial",
        "Costo_Unitario",
        "Codigo_Lote",
        "Fecha_Vencimiento",
        "Nombre_Presentacion",
        "Factor_Presentacion",
        "Barcode_Presentacion",
        "Publicar_POS",
        "Categoria_POS",
        "Precio_Venta"
    );

    private static final List<String> STANDARD_UNITS = List.of(
        "UND", "GR", "KG", "ML", "LT", "CAJA", "PAQ"
    );

    private static final DateTimeFormatter DMY_SLASH = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    byte[] generateXlsxTemplate(List<InventoryCategory> activeCategories) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             Workbook wb = new Workbook(out, "SistemaInventario", "1.0")) {

            Worksheet articlesSheet = wb.newWorksheet("Articulos");
            for (int col = 0; col < HEADERS.size(); col++) {
                articlesSheet.value(0, col, HEADERS.get(col));
                articlesSheet.style(0, col).bold().set();
            }

            // Fila de ejemplo guiada
            articlesSheet.value(1, 0, "EJ-001");
            articlesSheet.value(1, 1, "777000000001");
            articlesSheet.value(1, 2, "Producto de Ejemplo");
            articlesSheet.value(1, 3, "10");
            articlesSheet.value(1, 4, InventoryItemNature.MERCHANDISE.name());
            articlesSheet.value(1, 5, "UND");
            articlesSheet.value(1, 6, "NO");
            articlesSheet.value(1, 7, "NO");
            articlesSheet.value(1, 8, 30);
            articlesSheet.value(1, 9, 5);
            articlesSheet.value(1, 10, 0);
            articlesSheet.value(1, 11, 10.00);
            articlesSheet.value(1, 12, "");
            articlesSheet.value(1, 13, "");
            articlesSheet.value(1, 14, "Caja x 12");
            articlesSheet.value(1, 15, 12);
            articlesSheet.value(1, 16, "777000000012");
            articlesSheet.value(1, 17, "NO");
            articlesSheet.value(1, 18, "");
            articlesSheet.value(1, 19, "");

            Worksheet refSheet = wb.newWorksheet("Referencia_Sistema");
            refSheet.value(0, 0, "Codigo_Categoria");
            refSheet.value(0, 1, "Nombre_Categoria");
            refSheet.value(0, 2, "Ruta_Jerarquica");
            refSheet.value(0, 3, "Naturaleza_Por_Defecto");
            refSheet.value(0, 5, "Naturalezas_Permitidas");
            refSheet.value(0, 6, "Unidades_Estandar");
            for (int c : new int[]{0, 1, 2, 3, 5, 6}) {
                refSheet.style(0, c).bold().set();
            }

            int row = 1;
            if (activeCategories != null) {
                for (InventoryCategory cat : activeCategories) {
                    refSheet.value(row, 0, cat.getCode());
                    refSheet.value(row, 1, cat.getName());
                    refSheet.value(row, 2, cat.getMaterializedPath());
                    refSheet.value(row, 3, cat.getDefaultItemNature() != null ? cat.getDefaultItemNature().name() : "");
                    row++;
                }
            }

            InventoryItemNature[] natures = InventoryItemNature.values();
            for (int i = 0; i < natures.length; i++) {
                refSheet.value(i + 1, 5, natures[i].name());
            }
            for (int i = 0; i < STANDARD_UNITS.size(); i++) {
                refSheet.value(i + 1, 6, STANDARD_UNITS.get(i));
            }

            wb.finish();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new ValidationException("No se pudo generar la plantilla Excel: " + ex.getMessage());
        }
    }

    byte[] generateCsvTemplate() {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append(String.join(",", HEADERS)).append('\n');
        sb.append("EJ-001,777000000001,Producto de Ejemplo,10,MERCHANDISE,UND,NO,NO,30,5,0,10.00,,,Caja x 12,12,777000000012,NO,,\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    List<BulkOnboardingRowRequest> parseXlsx(InputStream inputStream) {
        if (inputStream == null) {
            throw new ValidationException("El archivo Excel es obligatorio");
        }
        try (ReadableWorkbook wb = new ReadableWorkbook(inputStream)) {
            Sheet sheet = wb.findSheet("Articulos").orElseGet(wb::getFirstSheet);
            if (sheet == null) {
                throw new ValidationException("El archivo Excel no contiene hojas legibles");
            }
            List<Row> rows = sheet.read();
            List<BulkOnboardingRowRequest> result = new ArrayList<>();
            for (int i = 1; i < rows.size(); i++) {
                Row row = rows.get(i);
                if (isXlsxRowBlank(row)) {
                    continue;
                }
                int logicalRowNumber = row.getRowNum();
                result.add(new BulkOnboardingRowRequest(
                    logicalRowNumber,
                    getCellString(row, 0),
                    getCellString(row, 1),
                    getCellString(row, 2),
                    getCellString(row, 3),
                    getCellString(row, 4),
                    getCellString(row, 5),
                    parseBoolean(getCellString(row, 6)),
                    parseBoolean(getCellString(row, 7)),
                    parseInteger(getCellString(row, 8), logicalRowNumber, "Dias_Alerta_Vencimiento"),
                    parseDecimal(getCellString(row, 9), logicalRowNumber, "Stock_Minimo"),
                    parseDecimal(getCellString(row, 10), logicalRowNumber, "Stock_Inicial"),
                    parseDecimal(getCellString(row, 11), logicalRowNumber, "Costo_Unitario"),
                    getCellString(row, 12),
                    parseXlsxDate(row, 13, logicalRowNumber),
                    getCellString(row, 14),
                    parseDecimal(getCellString(row, 15), logicalRowNumber, "Factor_Presentacion"),
                    getCellString(row, 16),
                    Boolean.TRUE.equals(parseBoolean(getCellString(row, 17))),
                    getCellString(row, 18),
                    parseDecimal(getCellString(row, 19), logicalRowNumber, "Precio_Venta")
                ));
            }
            return result;
        } catch (ValidationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ValidationException("No se pudo leer el archivo .xlsx: " + ex.getMessage());
        }
    }

    List<BulkOnboardingRowRequest> parseCsv(InputStream inputStream) {
        if (inputStream == null) {
            throw new ValidationException("El archivo CSV es obligatorio");
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            List<BulkOnboardingRowRequest> result = new ArrayList<>();
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                if (lineNum == 1) {
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1);
                    }
                    continue;
                }
                if (line.isBlank()) {
                    continue;
                }
                List<String> cols = splitCsvLine(line);
                int rowNum = lineNum;
                result.add(new BulkOnboardingRowRequest(
                    rowNum,
                    col(cols, 0),
                    col(cols, 1),
                    col(cols, 2),
                    col(cols, 3),
                    col(cols, 4),
                    col(cols, 5),
                    parseBoolean(col(cols, 6)),
                    parseBoolean(col(cols, 7)),
                    parseInteger(col(cols, 8), rowNum, "Dias_Alerta_Vencimiento"),
                    parseDecimal(col(cols, 9), rowNum, "Stock_Minimo"),
                    parseDecimal(col(cols, 10), rowNum, "Stock_Inicial"),
                    parseDecimal(col(cols, 11), rowNum, "Costo_Unitario"),
                    col(cols, 12),
                    parseDateString(col(cols, 13), rowNum),
                    col(cols, 14),
                    parseDecimal(col(cols, 15), rowNum, "Factor_Presentacion"),
                    col(cols, 16),
                    Boolean.TRUE.equals(parseBoolean(col(cols, 17))),
                    col(cols, 18),
                    parseDecimal(col(cols, 19), rowNum, "Precio_Venta")
                ));
            }
            return result;
        } catch (ValidationException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ValidationException("No se pudo leer el archivo CSV: " + ex.getMessage());
        }
    }

    private boolean isXlsxRowBlank(Row row) {
        if (row == null) {
            return true;
        }
        int limit = Math.min(HEADERS.size(), row.getCellCount());
        for (int i = 0; i < limit; i++) {
            String val = getCellString(row, i);
            if (val != null && !val.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String getCellString(Row row, int colIndex) {
        if (row == null || colIndex >= row.getCellCount()) {
            return null;
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null || cell.getType() == CellType.EMPTY) {
            return null;
        }
        String text = row.getCellText(colIndex);
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private LocalDate parseXlsxDate(Row row, int colIndex, int rowNum) {
        if (row == null || colIndex >= row.getCellCount()) {
            return null;
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null || cell.getType() == CellType.EMPTY) {
            return null;
        }
        if (cell.getType() == CellType.NUMBER) {
            try {
                LocalDateTime dt = cell.asDate();
                return dt != null ? dt.toLocalDate() : null;
            } catch (Exception ignored) {
                // fallback to string parse below
            }
        }
        return parseDateString(getCellString(row, colIndex), rowNum);
    }

    private LocalDate parseDateString(String raw, int rowNum) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            return LocalDate.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDate.parse(trimmed, DMY_SLASH);
            } catch (DateTimeParseException ex) {
                throw new ValidationException(
                    "Fila " + rowNum + ": Fecha_Vencimiento inválida '" + trimmed + "' (use YYYY-MM-DD o dd/MM/yyyy)"
                );
            }
        }
    }

    private Boolean parseBoolean(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("SI".equals(norm) || "SÍ".equals(norm) || "TRUE".equals(norm) || "1".equals(norm) || "YES".equals(norm)) {
            return Boolean.TRUE;
        }
        if ("NO".equals(norm) || "FALSE".equals(norm) || "0".equals(norm)) {
            return Boolean.FALSE;
        }
        return null;
    }

    private Integer parseInteger(String raw, int rowNum, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim()).intValueExact();
        } catch (Exception ex) {
            throw new ValidationException("Fila " + rowNum + ": valor entero inválido en " + field + ": '" + raw + "'");
        }
    }

    private BigDecimal parseDecimal(String raw, int rowNum, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim().replace(",", "."));
        } catch (NumberFormatException ex) {
            throw new ValidationException("Fila " + rowNum + ": número inválido en " + field + ": '" + raw + "'");
        }
    }

    private List<String> splitCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                fields.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        fields.add(current.toString().trim());
        return fields;
    }

    private String col(List<String> cols, int index) {
        if (index >= cols.size()) {
            return null;
        }
        String val = cols.get(index);
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}
