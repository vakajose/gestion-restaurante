package com.restaurant.app.modules.catalog.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "daily_menu_rules")
class DailyMenuRule {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_id", nullable = false)
    private DailyMenu menu;

    @Column(name = "rule_type", nullable = false, length = 30)
    private String ruleType;

    @Column(name = "target_value", nullable = false, length = 64)
    private String targetValue;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    DailyMenuRule() {
    }

    DailyMenuRule(DailyMenu menu, String ruleType, String targetValue, int sortOrder) {
        this.id = UUID.randomUUID();
        this.menu = menu;
        this.ruleType = ruleType;
        this.targetValue = targetValue;
        this.sortOrder = sortOrder;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public DailyMenu getMenu() {
        return menu;
    }

    public void setMenu(DailyMenu menu) {
        this.menu = menu;
    }

    public String getRuleType() {
        return ruleType;
    }

    public void setRuleType(String ruleType) {
        this.ruleType = ruleType;
    }

    public String getTargetValue() {
        return targetValue;
    }

    public void setTargetValue(String targetValue) {
        this.targetValue = targetValue;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }
}
