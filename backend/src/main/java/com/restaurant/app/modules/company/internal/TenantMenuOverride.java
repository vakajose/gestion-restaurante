package com.restaurant.app.modules.company.internal;

import com.restaurant.app.modules.company.api.VerticalMenuSectionDto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "tenant_menu_overrides")
class TenantMenuOverride {

    @Id
    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "menu_sections", nullable = false)
    private List<VerticalMenuSectionDto> menuSections = new ArrayList<>();

    @Column(name = "updated_by_admin_id")
    private UUID updatedByAdminId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TenantMenuOverride() {
    }

    TenantMenuOverride(UUID tenantId, List<VerticalMenuSectionDto> menuSections, UUID updatedByAdminId) {
        this.tenantId = tenantId;
        this.menuSections = menuSections != null ? new ArrayList<>(menuSections) : new ArrayList<>();
        this.updatedByAdminId = updatedByAdminId;
    }

    @PrePersist
    @PreUpdate
    void touchUpdatedAt() {
        this.updatedAt = Instant.now();
    }

    public UUID getTenantId() {
        return tenantId;
    }

    public List<VerticalMenuSectionDto> getMenuSections() {
        return menuSections != null ? List.copyOf(menuSections) : List.of();
    }

    public void setMenuSections(List<VerticalMenuSectionDto> menuSections) {
        this.menuSections = menuSections != null ? new ArrayList<>(menuSections) : new ArrayList<>();
    }

    public UUID getUpdatedByAdminId() {
        return updatedByAdminId;
    }

    public void setUpdatedByAdminId(UUID updatedByAdminId) {
        this.updatedByAdminId = updatedByAdminId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
