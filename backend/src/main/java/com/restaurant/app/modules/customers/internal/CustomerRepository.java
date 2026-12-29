package com.restaurant.app.modules.customers.internal;

import com.restaurant.app.modules.customers.api.CustomerStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

interface CustomerRepository extends JpaRepository<Customer, UUID>, JpaSpecificationExecutor<Customer> {

    Optional<Customer> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Customer> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<Customer> findByTenantIdAndIdIn(UUID tenantId, Collection<UUID> ids);

    List<Customer> findByTenantIdAndStatusAndDeletedAtIsNullOrderByFullNameAsc(UUID tenantId, CustomerStatus status);

    List<Customer> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    @Query("""
        SELECT c FROM Customer c
        WHERE c.tenantId = :tenantId
          AND c.deletedAt IS NULL
          AND c.documentNumber IS NOT NULL
          AND UPPER(TRIM(c.documentNumber)) = :normalizedDoc
        """)
    Optional<Customer> findByTenantIdAndNormalizedDocument(
        @Param("tenantId") UUID tenantId,
        @Param("normalizedDoc") String normalizedDoc
    );

    default Page<Customer> searchCustomers(
        UUID tenantId,
        String queryText,
        CustomerStatus status,
        UUID branchId,
        Pageable pageable
    ) {
        Specification<Customer> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            predicates.add(cb.isNull(root.get("deletedAt")));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (branchId != null) {
                predicates.add(cb.equal(root.get("homeBranchId"), branchId));
            }
            if (queryText != null && !queryText.isBlank()) {
                String pattern = "%" + queryText.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("fullName")), pattern),
                    cb.and(
                        cb.isNotNull(root.get("documentNumber")),
                        cb.like(cb.lower(root.get("documentNumber")), pattern)
                    ),
                    cb.and(
                        cb.isNotNull(root.get("phone")),
                        cb.like(cb.lower(root.get("phone")), pattern)
                    ),
                    cb.and(
                        cb.isNotNull(root.get("email")),
                        cb.like(cb.lower(root.get("email")), pattern)
                    )
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Pageable sorted = pageable.getSort().isSorted()
            ? pageable
            : PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Direction.ASC, "fullName")
            );
        return findAll(spec, sorted);
    }
}
