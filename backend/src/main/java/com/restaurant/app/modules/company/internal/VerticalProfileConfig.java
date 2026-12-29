package com.restaurant.app.modules.company.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "vertical_profiles")
class VerticalProfileConfig {

    @Id
    @Column(name = "code", length = 40, nullable = false)
    private String code;

    @Column(name = "display_name", length = 120, nullable = false)
    private String displayName;

    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "coming_soon", nullable = false)
    private boolean comingSoon;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 1;

    @Column(name = "default_cancellation_policy", length = 64, nullable = false)
    private String defaultCancellationPolicy;

    @Column(name = "capabilities_json", columnDefinition = "TEXT", nullable = false)
    private String capabilitiesJson;

    @Column(name = "labels_json", columnDefinition = "TEXT", nullable = false)
    private String labelsJson;

    @Column(name = "menu_sections_json", columnDefinition = "TEXT", nullable = false)
    private String menuSectionsJson;

    @Column(name = "default_pinned_apps_json", columnDefinition = "TEXT")
    private String defaultPinnedAppsJson;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VerticalProfileConfig() {
    }

    VerticalProfileConfig(String code, int sortOrder) {
        this.code = code;
        this.sortOrder = sortOrder;
    }

    @PrePersist
    @PreUpdate
    void touchUpdatedAt() {
        this.updatedAt = Instant.now();
    }

    public String getCode() {
        return code;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isComingSoon() {
        return comingSoon;
    }

    public void setComingSoon(boolean comingSoon) {
        this.comingSoon = comingSoon;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getDefaultCancellationPolicy() {
        return defaultCancellationPolicy;
    }

    public void setDefaultCancellationPolicy(String defaultCancellationPolicy) {
        this.defaultCancellationPolicy = defaultCancellationPolicy;
    }

    public String getCapabilitiesJson() {
        return capabilitiesJson;
    }

    public void setCapabilitiesJson(String capabilitiesJson) {
        this.capabilitiesJson = capabilitiesJson;
    }

    public String getLabelsJson() {
        return labelsJson;
    }

    public void setLabelsJson(String labelsJson) {
        this.labelsJson = labelsJson;
    }

    public String getMenuSectionsJson() {
        return menuSectionsJson;
    }

    public void setMenuSectionsJson(String menuSectionsJson) {
        this.menuSectionsJson = menuSectionsJson;
    }

    public String getDefaultPinnedAppsJson() {
        return defaultPinnedAppsJson;
    }

    public void setDefaultPinnedAppsJson(String defaultPinnedAppsJson) {
        this.defaultPinnedAppsJson = defaultPinnedAppsJson;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
