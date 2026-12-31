package com.restaurant.app.modules.inventory.internal.orderstock.infrastructure;

import com.restaurant.app.modules.inventory.api.PendingDeductionDto;
import com.restaurant.app.modules.inventory.api.PendingDeductionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Productos vendidos que no se descontaron porque un conteo posterior ya corrigió su stock. */
@Component
public class CoveredSales {

    private final OrderStockApplicationRepository repository;

    CoveredSales(OrderStockApplicationRepository repository) {
        this.repository = repository;
    }

    public Page<PendingDeductionDto> list(UUID tenantId, UUID branchId, int page, int size) {
        return repository.findCoveredDeductions(
            tenantId, branchId, PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 100))
        ).map(row -> new PendingDeductionDto(
            row.getTicketNumber(),
            row.getSoldAt(),
            row.getQuantity().stripTrailingZeros().toPlainString() + " × " + row.getItemName(),
            PendingDeductionStatus.COVERED_BY_COUNT,
            row.getCountedAt()
        ));
    }
}
