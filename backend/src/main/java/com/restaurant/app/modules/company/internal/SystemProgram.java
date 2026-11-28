package com.restaurant.app.modules.company.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "system_programs")
class SystemProgram {

    @Id
    @Column(name = "code", length = 64, nullable = false)
    private String code;

    @Column(name = "parent_code", length = 64)
    private String parentCode;

    @Column(name = "route_path", length = 160, nullable = false)
    private String routePath;

    @Column(name = "query_params_json", columnDefinition = "TEXT", nullable = false)
    private String queryParamsJson = "{}";

    @Column(name = "default_label", length = 120, nullable = false)
    private String defaultLabel;

    @Column(name = "default_short_label", length = 40)
    private String defaultShortLabel;

    @Column(name = "default_icon", length = 50, nullable = false)
    private String defaultIcon = "list";

    @Column(name = "test_id", length = 80, nullable = false)
    private String testId;

    @Column(name = "exact_route", nullable = false)
    private boolean exactRoute;

    @Column(name = "module", length = 40, nullable = false)
    private String module;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 100;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected SystemProgram() {
    }

    SystemProgram(
        String code,
        String parentCode,
        String routePath,
        String queryParamsJson,
        String defaultLabel,
        String defaultShortLabel,
        String defaultIcon,
        String testId,
        boolean exactRoute,
        String module,
        int sortOrder,
        boolean active
    ) {
        this.code = code;
        this.parentCode = parentCode;
        this.routePath = routePath;
        this.queryParamsJson = queryParamsJson != null ? queryParamsJson : "{}";
        this.defaultLabel = defaultLabel;
        this.defaultShortLabel = defaultShortLabel;
        this.defaultIcon = defaultIcon != null ? defaultIcon : "list";
        this.testId = testId;
        this.exactRoute = exactRoute;
        this.module = module;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public String getCode() {
        return code;
    }

    public String getParentCode() {
        return parentCode;
    }

    public String getRoutePath() {
        return routePath;
    }

    public String getQueryParamsJson() {
        return queryParamsJson;
    }

    public String getDefaultLabel() {
        return defaultLabel;
    }

    public String getDefaultShortLabel() {
        return defaultShortLabel;
    }

    public String getDefaultIcon() {
        return defaultIcon;
    }

    public String getTestId() {
        return testId;
    }

    public boolean isExactRoute() {
        return exactRoute;
    }

    public String getModule() {
        return module;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }
}
