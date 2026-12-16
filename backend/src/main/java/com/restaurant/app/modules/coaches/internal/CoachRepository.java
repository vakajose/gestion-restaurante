package com.restaurant.app.modules.coaches.internal;

import com.restaurant.app.modules.coaches.api.CoachStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CoachRepository extends JpaRepository<Coach, UUID>, JpaSpecificationExecutor<Coach> {

    Optional<Coach> findByIdAndTenantId(UUID id, UUID tenantId);

    Optional<Coach> findByIdAndTenantIdAndDeletedAtIsNull(UUID id, UUID tenantId);

    List<Coach> findByTenantIdAndDeletedAtIsNotNullOrderByDeletedAtDesc(UUID tenantId);

    default List<Coach> searchCoaches(UUID tenantId, UUID branchId, CoachStatus status) {
        Specification<Coach> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            predicates.add(cb.isNull(root.get("deletedAt")));
            if (branchId != null) {
                predicates.add(cb.or(
                    cb.equal(root.get("branchId"), branchId),
                    cb.isNull(root.get("branchId"))
                ));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return findAll(spec, Sort.by(Sort.Direction.ASC, "fullName"));
    }
}
