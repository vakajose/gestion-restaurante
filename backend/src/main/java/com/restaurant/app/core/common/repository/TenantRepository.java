package com.restaurant.app.core.common.repository;

import com.restaurant.app.core.common.domain.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TenantRepository extends JpaRepository<Tenant, UUID> {
    @Query("SELECT t FROM Tenant t WHERE t.nitOrTaxId = :nitOrTaxId")
    Optional<Tenant> findByNitOrTaxId(@Param("nitOrTaxId") String nitOrTaxId);

    @Query("SELECT t FROM Tenant t WHERE LOWER(t.slug) = LOWER(:slug)")
    Optional<Tenant> findBySlug(@Param("slug") String slug);

    @Query("SELECT t FROM Tenant t WHERE LOWER(t.slug) = LOWER(:identifier) OR t.nitOrTaxId = :identifier")
    Optional<Tenant> findByIdentifier(@Param("identifier") String identifier);

    @Query("SELECT t.id FROM Tenant t WHERE t.businessVertical = :verticalCode")
    List<UUID> findIdsByBusinessVertical(@Param("verticalCode") String verticalCode);
}
