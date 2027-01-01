package com.restaurant.app.modules.configuration.api;

import java.util.Arrays;
import java.util.Optional;

public enum SystemParameter {
    INVENTORY_STOCKOUT_POLICY("inventory.stockout_policy"),
    INVENTORY_COUNTER_INITIAL_STOCK("inventory.counter_initial_stock"),
    INVENTORY_REPLENISHMENT_SUMMARY_THRESHOLD("inventory.replenishment_summary_threshold"),
    INVENTORY_VALUATION_METHOD("inventory.valuation_method"),
    INVENTORY_EXPIRED_LOT_POLICY("inventory.expired_lot_policy"),
    INVENTORY_DEFAULT_EXPIRY_ALERT_DAYS("inventory.default_expiry_alert_days"),
    POS_DISPLAY_DISH_IMAGES("pos.display_dish_images"),
    POS_DEFAULT_ORDER_MODE("pos.default_order_mode"),
    POS_ALLOW_SCHEDULED_PICKUP("pos.allow_scheduled_pickup"),
    FINANCE_MAX_PETTY_CASH_EXPENSE("finance.max_petty_cash_expense"),
    FINANCE_REQUIRE_SUPERVISOR_PIN_CANCEL("finance.require_supervisor_pin_cancel"),
    FINANCE_SHIFT_OPENING_POLICY("finance.shift_opening_policy"),
    FINANCE_SHIFT_CONCURRENCY_MODE("finance.shift_concurrency_mode"),
    FINANCE_EXPENSE_ALLOW_SELF_APPROVAL("finance.expense_allow_self_approval"),
    SECURITY_REQUIRE_USER_EMAIL("security.require_user_email"),
    SECURITY_ENFORCE_PASSWORD_CHANGE_ON_RESET("security.enforce_password_change_on_reset"),
    SECURITY_SESSION_INACTIVITY_TIMEOUT_MINUTES("security.session_inactivity_timeout_minutes"),
    COMPANY_CURRENCY("company.currency"),
    COMPANY_TIMEZONE("company.timezone"),
    COMPANY_DEFAULT_THEME("company.default_theme"),
    POS_CANCELLATION_PREPARED_WASTE_POLICY("pos.cancellation_prepared_waste_policy"),
    POS_DELIVERY_FEE_ENABLED("pos.delivery_fee_enabled"),
    POS_DELIVERY_FEE_DEFAULT("pos.delivery_fee_default"),
    CATALOG_SCOPE_MODE("catalog.scope_mode"),
    FINANCE_AUTO_OPEN_FULL_CATALOG_SESSION("finance.auto_open_full_catalog_session"),
    POS_ALLOW_MANUAL_PRICE_OVERRIDE("pos.allow_manual_price_override"),
    POS_ORDER_MODE_VISIBILITY("pos.order_mode_visibility"),
    POS_ENABLED_ORDER_MODES("pos.enabled_order_modes"),
    POS_ENABLED_PAYMENT_METHODS("pos.enabled_payment_methods"),
    POS_MIXED_PAYMENT_ENABLED("pos.mixed_payment_enabled"),
    REPORTING_TCP_PRINTING_ENABLED("reporting.tcp_printing_enabled"),
    REPORTING_DEFAULT_PRINTER_MODE("reporting.default_printer_mode"),
    GYM_SUBSCRIPTION_DEFAULT_START_STRATEGY("gym.subscription_default_start_strategy"),
    GYM_RECOVERED_SUBSCRIPTION_START("gym.recovered_subscription_start"),
    GYM_SUBSCRIPTION_CANCEL_USED_POLICY("gym.subscription_cancel_used_policy"),
    GYM_ACCESS_GRACE_DAYS("gym.access_grace_days"),
    GYM_SUBSCRIPTION_EXPIRING_WARNING_DAYS("gym.subscription_expiring_warning_days"),
    GYM_ACCESS_ANTIPASSBACK_MINUTES("gym.access_antipassback_minutes"),
    GYM_ACCESS_ANTIPASSBACK_MODE("gym.access_antipassback_mode"),
    GYM_ACCESS_MULTIPLAN_SELECTION_STRATEGY("gym.access_multiplan_selection_strategy"),
    GYM_ACCESS_OFFLINE_MODE("gym.access_offline_mode"),
    GYM_KIOSK_AUTO_RESET_SECONDS("gym.kiosk_auto_reset_seconds"),
    GYM_ACCESS_AUDIO_MODE("gym.access_audio_mode"),
    GYM_ACCESS_SPEECH_GRANTED_TEMPLATE("gym.access_speech_granted_template"),
    GYM_ACCESS_SPEECH_GRACE_TEMPLATE("gym.access_speech_grace_template"),
    GYM_ACCESS_SPEECH_DENIED_TEMPLATE("gym.access_speech_denied_template"),
    GYM_ACCESS_RECEPTION_AUDIO_ENABLED("gym.access_reception_audio_enabled"),
    GYM_KIOSK_INPUT_STRATEGY("gym.kiosk_input_strategy"),
    GYM_KIOSK_BRIDGE_WS_URL("gym.kiosk_bridge_ws_url"),
    SCHEDULING_ATTENDANCE_DEDUP_MINUTES("scheduling.attendance_dedup_minutes"),
    STAFF_ATTENDANCE_ENFORCEMENT_MODE("staff.attendance_enforcement_mode");

    private final String key;

    SystemParameter(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public static Optional<SystemParameter> fromKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        return Arrays.stream(values())
            .filter(p -> p.key.equalsIgnoreCase(key.trim()))
            .findFirst();
    }
}
