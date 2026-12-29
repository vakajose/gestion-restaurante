package com.restaurant.app.modules.inventory.internal;

import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.inventory.api.BulkOnboardingCommitRequest;
import com.restaurant.app.modules.inventory.api.BulkOnboardingCommitResponse;
import com.restaurant.app.modules.inventory.api.BulkOnboardingRowRequest;
import com.restaurant.app.modules.inventory.api.BulkOnboardingValidateRequest;
import com.restaurant.app.modules.inventory.api.BulkOnboardingValidateResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/bulk-onboarding")
class BulkOnboardingController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final BulkOnboardingExcelService excelService;
    private final BulkOnboardingService bulkOnboardingService;

    BulkOnboardingController(
        BulkOnboardingExcelService excelService,
        BulkOnboardingService bulkOnboardingService
    ) {
        this.excelService = excelService;
        this.bulkOnboardingService = bulkOnboardingService;
    }

    @GetMapping("/template")
    @PreAuthorize("hasAuthority('inventory:read') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<byte[]> downloadTemplate(
        @RequestParam(value = "format", defaultValue = "xlsx") String format
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        String norm = format != null ? format.trim().toLowerCase(Locale.ROOT) : "xlsx";
        if ("csv".equals(norm)) {
            byte[] csv = excelService.generateCsvTemplate();
            return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"plantilla_inventario.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
        }

        List<InventoryCategory> activeCategories = bulkOnboardingService.loadActiveCategoriesForTemplate(tenantId);
        byte[] xlsx = excelService.generateXlsxTemplate(activeCategories);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"plantilla_inventario.xlsx\"")
            .contentType(XLSX_MEDIA_TYPE)
            .body(xlsx);
    }

    @PostMapping(value = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('inventory:stock_initial', 'inventory:adjust', 'inventory:purchase') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<BulkOnboardingValidateResponse> validateFile(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestPart("file") MultipartFile file
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = branchId != null ? branchId : TenantContextHolder.getBranchId();
        if (file == null || file.isEmpty()) {
            throw new ValidationException("Debe adjuntar un archivo .xlsx o .csv");
        }

        String originalName = file.getOriginalFilename() != null
            ? file.getOriginalFilename().toLowerCase(Locale.ROOT)
            : "";

        List<BulkOnboardingRowRequest> rows;
        try (InputStream in = file.getInputStream()) {
            if (originalName.endsWith(".csv")) {
                rows = excelService.parseCsv(in);
            } else {
                rows = excelService.parseXlsx(in);
            }
        } catch (IOException ex) {
            throw new ValidationException("Error leyendo el archivo adjunto: " + ex.getMessage());
        }

        return ResponseEntity.ok(bulkOnboardingService.validate(tenantId, effectiveBranchId, rows));
    }

    @PostMapping(value = "/validate", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('inventory:stock_initial', 'inventory:adjust', 'inventory:purchase') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<BulkOnboardingValidateResponse> validateJson(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody BulkOnboardingValidateRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = request.branchId() != null
            ? request.branchId()
            : (branchId != null ? branchId : TenantContextHolder.getBranchId());
        return ResponseEntity.ok(bulkOnboardingService.validate(tenantId, effectiveBranchId, request.rows()));
    }

    @PostMapping("/commit")
    @PreAuthorize("hasAnyAuthority('inventory:stock_initial', 'inventory:adjust', 'inventory:purchase') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN', 'BRANCH_MANAGER')")
    public ResponseEntity<BulkOnboardingCommitResponse> commit(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @Valid @RequestBody BulkOnboardingCommitRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        UUID effectiveBranchId = request.branchId() != null
            ? request.branchId()
            : (branchId != null ? branchId : TenantContextHolder.getBranchId());
        UUID userId = TenantContextHolder.getUserId();

        BulkOnboardingCommitResponse response = bulkOnboardingService.commit(
            tenantId, effectiveBranchId, userId, request
        );
        return ResponseEntity.status(response.alreadyProcessed() ? HttpStatus.OK : HttpStatus.CREATED)
            .body(response);
    }
}
