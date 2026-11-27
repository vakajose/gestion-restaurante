package com.restaurant.app.modules.customers.internal;

import com.restaurant.app.modules.customers.api.CustomerStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByIdAndTenantId(UUID id, UUID tenantId);

    List<Customer> findByTenantIdAndIdIn(UUID tenantId, Collection<UUID> ids);

    List<Customer> findByTenantIdAndStatusOrderByFullNameAsc(UUID tenantId, CustomerStatus status);

    @Query("""
        SELECT c FROM Customer c
        WHERE c.tenantId = :tenantId
          AND c.documentNumber IS NOT NULL
          AND UPPER(TRIM(c.documentNumber)) = :normalizedDoc
        """)
    Optional<Customer> findByTenantIdAndNormalizedDocument(
        @Param("tenantId") UUID tenantId,
        @Param("normalizedDoc") String normalizedDoc
    );

    @Query("""
        SELECT c FROM Customer c
        WHERE c.tenantId = :tenantId
          AND (:status IS NULL OR c.status = :status)
          AND (:branchId IS NULL OR c.homeBranchId = :branchId)
          AND (
            :query IS NULL OR :query = ''
            OR LOWER(c.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR (c.documentNumber IS NOT NULL AND LOWER(c.documentNumber) LIKE LOWER(CONCAT('%', :query, '%')))
            OR (c.phone IS NOT NULL AND LOWER(c.phone) LIKE LOWER(CONCAT('%', :query, '%')))
            OR (c.email IS NOT NULL AND LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%')))
          )
        ORDER BY c.fullName ASC
        """)
    Page<Customer> searchCustomers(
        @Param("tenantId") UUID tenantId,
        @Param("query") String query,
        @Param("status") CustomerStatus status,
        @Param("branchId") UUID branchId,
        Pageable pageable
    );
}
