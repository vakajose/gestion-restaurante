package com.restaurant.app.core.audit.internal;

import com.restaurant.app.core.audit.api.AuditCategory;
import com.restaurant.app.core.audit.api.TenantAuditLogDto;
import com.restaurant.app.core.audit.api.TenantAuditPublicApi;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
class TenantAuditServiceImpl implements TenantAuditPublicApi {

    private final TenantAuditLogRepository repository;

    TenantAuditServiceImpl(TenantAuditLogRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TenantAuditLogDto> searchLogs(
        UUID tenantId,
        String action,
        AuditCategory category,
        Instant from,
        Instant to,
        Pageable pageable
    ) {
        Pageable safePageable = pageable != null
            ? pageable
            : PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "createdAt"));

        Specification<TenantAuditLog> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (tenantId != null) {
                predicates.add(cb.equal(root.get("tenantId"), tenantId));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("action")), action.trim().toUpperCase(Locale.ROOT)));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return repository.findAll(spec, safePageable).map(e -> new TenantAuditLogDto(
            e.getId(),
            e.getTenantId(),
            e.getBranchId(),
            e.getActorUserId(),
            e.getActorUsername(),
            e.getAction(),
            e.getCategory(),
            e.getSeverity(),
            e.getTargetType(),
            e.getTargetId(),
            e.getDetailsJson(),
            e.getIpAddress(),
            e.getUserAgent(),
            e.getCreatedAt()
        ));
    }
}
