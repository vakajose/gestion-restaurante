package com.restaurant.app;

import com.restaurant.app.core.recovery.internal.domain.ProcessStatus;
import com.restaurant.app.modules.finance.internal.domain.ShiftStatus;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.ItemOutcome;
import com.restaurant.app.modules.inventory.internal.orderstock.domain.StockOperation;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class FlywayMigrationTest {

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("Flyway should discover and recognize V1__init_schema.sql")
    void flywayShouldRecognizeInitialMigration() {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo[] migrations = flyway.info().all();
        assertThat(migrations).isNotEmpty();

        MigrationInfo v1 = Arrays.stream(migrations)
                .filter(m -> "1".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v1).isNotNull();
        assertThat(v1.getScript()).isEqualTo("V1__init_schema.sql");
        assertThat(v1.getDescription()).isEqualTo("init schema");
        assertThat(v1.getChecksum()).isNotNull();

        MigrationInfo v2 = Arrays.stream(migrations)
                .filter(m -> "2".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v2).isNotNull();
        assertThat(v2.getScript()).isEqualTo("V2__spring_modulith_events.sql");
        assertThat(v2.getDescription()).isEqualTo("spring modulith events");
        assertThat(v2.getChecksum()).isNotNull();

        MigrationInfo v3 = Arrays.stream(migrations)
                .filter(m -> "3".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v3).isNotNull();
        assertThat(v3.getScript()).isEqualTo("V3__tenant_slug_and_rbac.sql");
        assertThat(v3.getDescription()).isEqualTo("tenant slug and rbac");
        assertThat(v3.getChecksum()).isNotNull();

        MigrationInfo v6 = Arrays.stream(migrations)
                .filter(m -> "6".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v6).isNotNull();
        assertThat(v6.getScript()).isEqualTo("V6__onboarding_and_tax_info.sql");
        assertThat(v6.getDescription()).isEqualTo("onboarding and tax info");
        assertThat(v6.getChecksum()).isNotNull();

        MigrationInfo v7 = Arrays.stream(migrations)
                .filter(m -> "7".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v7).isNotNull();
        assertThat(v7.getScript()).isEqualTo("V7__rbac_dynamic_roles_and_privileges.sql");
        assertThat(v7.getDescription()).isEqualTo("rbac dynamic roles and privileges");
        assertThat(v7.getChecksum()).isNotNull();

        MigrationInfo v8 = Arrays.stream(migrations)
                .filter(m -> "8".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v8).isNotNull();
        assertThat(v8.getScript()).isEqualTo("V8__session_refresh_tokens.sql");
        assertThat(v8.getDescription()).isEqualTo("session refresh tokens");
        assertThat(v8.getChecksum()).isNotNull();

        MigrationInfo v9 = Arrays.stream(migrations)
                .filter(m -> "9".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v9).isNotNull();
        assertThat(v9.getScript()).isEqualTo("V9__daily_menus_and_flexible_inventory.sql");
        assertThat(v9.getDescription()).isEqualTo("daily menus and flexible inventory");
        assertThat(v9.getChecksum()).isNotNull();
    }


    @Test
    @DisplayName("V1__init_schema.sql should contain all required multi-tenant tables and composite indexes")
    void v1ScriptShouldContainAllRequiredTablesAndIndexes() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V1__init_schema.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        // 1. Verify all 18 tables defined in docs/sdd/04_database_schema.md
        List<String> requiredTables = List.of(
                "tenants",
                "tenant_settings",
                "branches",
                "branch_settings",
                "app_users",
                "user_preferences",
                "categories",
                "ingredients",
                "dishes",
                "dish_recipes",
                "branch_dishes",
                "branch_stock",
                "purchases",
                "purchase_items",
                "kardex_movements",
                "orders",
                "order_items",
                "cash_shifts",
                "expenses",
                "audit_logs"
        );

        for (String table : requiredTables) {
            assertThat(sql).containsIgnoringCase("CREATE TABLE " + table);
        }

        // 2. Verify all high-performance composite indexes
        List<String> requiredIndexes = List.of(
                "idx_tenant_settings_lookup",
                "idx_branches_tenant",
                "idx_branch_settings_lookup",
                "idx_users_tenant_branch",
                "idx_users_email",
                "idx_categories_tenant",
                "idx_ingredients_tenant",
                "idx_dishes_tenant_cat",
                "idx_dishes_branch",
                "idx_recipes_dish",
                "idx_branch_dishes_lookup",
                "idx_stock_tenant_branch",
                "idx_purchases_tenant_branch",
                "idx_purchase_items_purchase",
                "idx_purchase_items_tenant_branch",
                "idx_kardex_lookup",
                "idx_orders_tenant_branch_status",
                "idx_orders_client_tx",
                "idx_order_items_order",
                "idx_order_items_tenant_branch",
                "idx_shifts_tenant_branch",
                "idx_orders_cash_shift",
                "idx_expenses_tenant_branch_date",
                "idx_expenses_shift_approval",
                "idx_audit_tenant_entity"
        );

        for (String index : requiredIndexes) {
            assertThat(sql).containsIgnoringCase(index);
        }

        // 3. Verify specific column requirements from TASK-002
        assertThat(sql).contains("timezone VARCHAR(50) NOT NULL DEFAULT 'America/La_Paz'");
        assertThat(sql).contains("uq_user_tenant_username UNIQUE (tenant_id, username)");
        assertThat(sql).contains("email VARCHAR(120)");
        assertThat(sql).contains("email_verified BOOLEAN NOT NULL DEFAULT FALSE");
        assertThat(sql).contains("cloned_from_id UUID REFERENCES dishes(id) ON DELETE SET NULL");
        assertThat(sql).contains("branch_id UUID REFERENCES branches(id) ON DELETE CASCADE");
        assertThat(sql).contains("client_transaction_id UUID NOT NULL UNIQUE");
        assertThat(sql).contains("cash_shift_id UUID");
        assertThat(sql).contains("paid_from_cash_drawer BOOLEAN NOT NULL DEFAULT FALSE");
        assertThat(sql).contains("approval_status VARCHAR(20) NOT NULL DEFAULT 'APPROVED'");
        assertThat(sql).contains("old_values JSONB");
        assertThat(sql).contains("new_values JSONB");

        // 4. Verify balanced parentheses
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens)
                .as("Parentheses must be balanced")
                .isEqualTo(closeParens);

        // 5. Verify domain check constraints
        assertThat(sql).contains("CHECK (value_type IN ('STRING', 'BOOLEAN', 'NUMBER', 'JSON'))");
        assertThat(sql).contains("CHECK (role IN ('SUPERADMIN', 'ADMIN_TENANT', 'BRANCH_MANAGER', 'CASHIER', 'KITCHEN'))");
        assertThat(sql).contains("CHECK (theme IN ('LIGHT', 'DARK'))");
        assertThat(sql).contains("CHECK (unit_of_measure IN ('KG', 'GRAM', 'LITER', 'ML', 'UNIT'))");
        assertThat(sql).contains("CHECK (status IN ('OPEN', 'CLOSED'))");
        assertThat(sql).contains("CHECK (expense_type IN ('DAILY_OPERATIONAL', 'MONTHLY_FIXED_PRORATED'))");

        // 6. Verify unique constraints
        assertThat(sql).contains("CONSTRAINT uq_tenant_setting_key UNIQUE (tenant_id, setting_key)");
        assertThat(sql).contains("CONSTRAINT uq_branch_setting_key UNIQUE (branch_id, setting_key)");
        assertThat(sql).contains("CONSTRAINT uq_dish_code_scope UNIQUE (tenant_id, branch_id, code)");
        assertThat(sql).contains("CONSTRAINT uq_dish_ingredient UNIQUE (dish_id, ingredient_id)");
        assertThat(sql).contains("CONSTRAINT uq_branch_dish UNIQUE (branch_id, dish_id)");
        assertThat(sql).contains("CONSTRAINT uq_branch_ingredient UNIQUE (branch_id, ingredient_id)");

        // 7. Verify foreign key rules
        assertThat(sql).contains("ALTER TABLE orders ADD CONSTRAINT fk_orders_cash_shift FOREIGN KEY (cash_shift_id) REFERENCES cash_shifts(id) ON DELETE SET NULL;");
        assertThat(sql).contains("ON DELETE RESTRICT");
        assertThat(sql).contains("ON DELETE SET NULL");
        assertThat(sql).contains("ON DELETE CASCADE");
    }

    @Test
    @DisplayName("V9__daily_menus_and_flexible_inventory.sql should contain daily menu tables and flexible inventory columns")
    void v9ScriptShouldContainDailyMenusAndFlexibleInventory() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V9__daily_menus_and_flexible_inventory.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS daily_menus");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS daily_menu_items");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS shift_menu_assignments");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS shift_menu_items");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS shift_menu_quota_adjustments");
        assertThat(sql).contains("inventory_strategy VARCHAR(30) NOT NULL DEFAULT 'RECIPE_BOM_STRICT'");
        assertThat(sql).contains("chk_branch_stock_target");
        assertThat(sql).contains("chk_kardex_target");
    }

    @Test
    @DisplayName("V26__catalog_dynamic_combos_categories_and_full_menu.sql should be discovered by Flyway and contain required DDL")
    void v26ScriptShouldContainDynamicCombosAndFullMenuSchema() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v26 = Arrays.stream(flyway.info().all())
                .filter(m -> "26".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v26).isNotNull();
        assertThat(v26.getScript()).isEqualTo("V26__catalog_dynamic_combos_categories_and_full_menu.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V26__catalog_dynamic_combos_categories_and_full_menu.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("category_id UUID REFERENCES categories(id)");
        assertThat(sql).containsIgnoringCase("min_selections INT NOT NULL DEFAULT 1");
        assertThat(sql).containsIgnoringCase("max_selections INT NOT NULL DEFAULT 1");
        assertThat(sql).contains("'CATEGORY'");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS combo_modifier_groups");
        assertThat(sql).containsIgnoringCase("is_full_catalog BOOLEAN NOT NULL DEFAULT FALSE");
        assertThat(sql).containsIgnoringCase("default_day_of_week VARCHAR(20)");
        assertThat(sql).containsIgnoringCase("uq_daily_menus_default_day");
        assertThat(sql).containsIgnoringCase("override_price NUMERIC(12,2)");
        assertThat(sql).containsIgnoringCase("ALTER COLUMN course_type DROP NOT NULL");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V27__decoupled_inventory_items_sync_and_batch_loads.sql should be discovered by Flyway and contain required DDL")
    void v27ScriptShouldContainDecoupledInventoryAndBatchLoads() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v27 = Arrays.stream(flyway.info().all())
                .filter(m -> "27".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v27).isNotNull();
        assertThat(v27.getScript()).isEqualTo("V27__decoupled_inventory_items_sync_and_batch_loads.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V27__decoupled_inventory_items_sync_and_batch_loads.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_items");
        assertThat(sql).containsIgnoringCase("uq_inventory_item_code UNIQUE (tenant_id, code)");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_batch_loads");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_batch_load_items");
        assertThat(sql).containsIgnoringCase("ADD COLUMN IF NOT EXISTS inventory_item_id UUID");
        assertThat(sql).contains("chk_branch_stock_target");
        assertThat(sql).contains("chk_kardex_target");
        assertThat(sql).contains("idx_inventory_items_search");
        assertThat(sql).contains("idx_inventory_batch_loads_history");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V28__pricing_rules_and_order_granular_discounts.sql should be discovered by Flyway and contain required DDL")
    void v28ScriptShouldContainPricingRulesAndDiscountsSchema() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v28 = Arrays.stream(flyway.info().all())
                .filter(m -> "28".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v28).isNotNull();
        assertThat(v28.getScript()).isEqualTo("V28__pricing_rules_and_order_granular_discounts.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V28__pricing_rules_and_order_granular_discounts.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS pricing_rules");
        assertThat(sql).containsIgnoringCase("discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0");
        assertThat(sql).containsIgnoringCase("item_discounts_total NUMERIC(12, 2) NOT NULL DEFAULT 0");
        assertThat(sql).containsIgnoringCase("order_discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0");
        assertThat(sql).containsIgnoringCase("pos:price_override");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V29__reporting_templates_and_assignments.sql should be discovered by Flyway and contain required DDL")
    void v29ScriptShouldContainReportingTemplatesAndAssignments() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v29 = Arrays.stream(flyway.info().all())
                .filter(m -> "29".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v29).isNotNull();
        assertThat(v29.getScript()).isEqualTo("V29__reporting_templates_and_assignments.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V29__reporting_templates_and_assignments.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS report_templates");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS report_template_assignments");
        assertThat(sql).contains("POS_RECEIPT_80MM_MINIMAL");
        assertThat(sql).contains("POS_RECEIPT_58MM_MINIMAL");
        assertThat(sql).contains("POS_RECEIPT_80MM_DETAILED");
        assertThat(sql).contains("POS_RECEIPT_LETTER");
        assertThat(sql).contains("ROLL_58MM");
        assertThat(sql).contains("ROLL_80MM");
        assertThat(sql).contains("LETTER");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V32__default_general_category_and_multi_menu_sessions.sql should be discovered by Flyway and contain required DDL")
    void v32ScriptShouldContainGeneralCategoryAndMultiMenuSessions() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v32 = Arrays.stream(flyway.info().all())
                .filter(m -> "32".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v32).isNotNull();
        assertThat(v32.getScript()).isEqualTo("V32__default_general_category_and_multi_menu_sessions.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V32__default_general_category_and_multi_menu_sessions.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS daily_menu_default_days");
        assertThat(sql).containsIgnoringCase("uq_daily_menu_default_days_scope");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS branch_service_session_menus");
        assertThat(sql).contains("'General'");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V33__rate_limiting_platform_settings.sql should be discovered and seed all security.rate_limit.* keys")
    void v33ScriptShouldSeedRateLimitSettings() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v33 = Arrays.stream(flyway.info().all())
                .filter(m -> "33".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v33).isNotNull();
        assertThat(v33.getScript()).isEqualTo("V33__rate_limiting_platform_settings.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V33__rate_limiting_platform_settings.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("security.rate_limit.enabled");
        assertThat(sql).contains("security.rate_limit.login_per_account_per_minute");
        assertThat(sql).contains("security.rate_limit.login_per_ip_per_minute");
        assertThat(sql).contains("security.rate_limit.refresh_per_ip_per_minute");
        assertThat(sql).contains("security.rate_limit.onboarding_per_ip_per_hour");
        assertThat(sql).contains("security.rate_limit.check_slug_per_ip_per_minute");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V34__tenant_audit_logs_partitioned.sql should define declarative monthly range partitioning")
    void v34ScriptShouldDefinePartitionedTenantAuditLogs() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v34 = Arrays.stream(flyway.info().all())
                .filter(m -> "34".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v34).isNotNull();
        assertThat(v34.getScript()).isEqualTo("V34__tenant_audit_logs_partitioned.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V34__tenant_audit_logs_partitioned.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS tenant_audit_logs");
        assertThat(sql).containsIgnoringCase("PARTITION BY RANGE (created_at)");
        assertThat(sql).containsIgnoringCase("PRIMARY KEY (id, created_at)");
        assertThat(sql).containsIgnoringCase("idx_tenant_audit_logs_tenant_created");
        assertThat(sql).containsIgnoringCase("idx_tenant_audit_logs_tenant_action");
        assertThat(sql).containsIgnoringCase("ensure_tenant_audit_log_partition");
        assertThat(sql).containsIgnoringCase("tenant_audit_logs_default");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V35__agnostic_pos_item_type_and_order_customer.sql should add item_type on dishes and customer_id on orders")
    void v35ScriptShouldAddAgnosticPosColumns() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v35 = Arrays.stream(flyway.info().all())
                .filter(m -> "35".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v35).isNotNull();
        assertThat(v35.getScript()).isEqualTo("V35__agnostic_pos_item_type_and_order_customer.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V35__agnostic_pos_item_type_and_order_customer.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("ALTER TABLE dishes");
        assertThat(sql).containsIgnoringCase("item_type");
        assertThat(sql).containsIgnoringCase("PHYSICAL_PRODUCT");
        assertThat(sql).containsIgnoringCase("SERVICE");
        assertThat(sql).containsIgnoringCase("ALTER TABLE orders");
        assertThat(sql).containsIgnoringCase("customer_id");
    }

    @Test
    @DisplayName("V36__customers_and_fitness_profiles.sql should define customers and 1:1 fitness profile without anthropometric columns")
    void v36ScriptShouldDefineCustomersAndFitnessProfiles() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v36 = Arrays.stream(flyway.info().all())
                .filter(m -> "36".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v36).isNotNull();
        assertThat(v36.getScript()).isEqualTo("V36__customers_and_fitness_profiles.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V36__customers_and_fitness_profiles.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS customers");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS customer_fitness_profiles");
        assertThat(sql).containsIgnoringCase("uq_customers_tenant_document");
        assertThat(sql).doesNotContainIgnoringCase("weight_kg");
        assertThat(sql).doesNotContainIgnoringCase("height_cm");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V37__subscriptions_access_credentials_and_attendance.sql should define decoupled subscriptions, triggers, credentials and attendance logs")
    void v37ScriptShouldDefineSubscriptionsAndAccessTables() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v37 = Arrays.stream(flyway.info().all())
                .filter(m -> "37".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v37).isNotNull();
        assertThat(v37.getScript()).isEqualTo("V37__subscriptions_access_credentials_and_attendance.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V37__subscriptions_access_credentials_and_attendance.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS membership_plans");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS membership_plan_triggers");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS customer_subscriptions");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS subscription_freezes");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS access_credentials");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS attendance_logs");
        assertThat(sql).containsIgnoringCase("client_event_id UUID NULL UNIQUE");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V40__sales_lists_acl_and_batch_rules.sql should add selection_mode and daily_menu_rules")
    void v40ScriptShouldDefineSalesListSelectionModeAndRules() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v40 = Arrays.stream(flyway.info().all())
                .filter(m -> "40".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v40).isNotNull();
        assertThat(v40.getScript()).isEqualTo("V40__sales_lists_acl_and_batch_rules.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V40__sales_lists_acl_and_batch_rules.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("ALTER TABLE daily_menus");
        assertThat(sql).containsIgnoringCase("selection_mode");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS daily_menu_rules");
        assertThat(sql).containsIgnoringCase("rule_type");
        assertThat(sql).containsIgnoringCase("target_value");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V41__agnostic_seeders_and_full_catalog_naming.sql should clean system seeders and standardize Catálogo Completo")
    void v41ScriptShouldCleanSeedersAndFullCatalogNaming() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v41 = Arrays.stream(flyway.info().all())
                .filter(m -> "41".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v41).isNotNull();
        assertThat(v41.getScript()).isEqualTo("V41__agnostic_seeders_and_full_catalog_naming.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V41__agnostic_seeders_and_full_catalog_naming.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("Catálogo Completo");
        assertThat(sql).containsIgnoringCase("DELETE FROM roles");
        assertThat(sql).containsIgnoringCase("UPDATE permissions");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V42__order_payments_and_mixed_payment_support.sql should create order_payments and backfill single-method orders")
    void v42ScriptShouldCreateOrderPaymentsAndBackfill() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v42 = Arrays.stream(flyway.info().all())
                .filter(m -> "42".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v42).isNotNull();
        assertThat(v42.getScript()).isEqualTo("V42__order_payments_and_mixed_payment_support.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V42__order_payments_and_mixed_payment_support.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS order_payments");
        assertThat(sql).containsIgnoringCase("idx_order_payments_tenant_order");
        assertThat(sql).containsIgnoringCase("idx_order_payments_tenant_method");
        assertThat(sql).containsIgnoringCase("INSERT INTO order_payments");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V43__coaches_commissions_and_reports_programs.sql should create coaches, coach_commission_entries and seed programs")
    void v43ScriptShouldCreateCoachesCommissionsAndPrograms() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v43 = Arrays.stream(flyway.info().all())
                .filter(m -> "43".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v43).isNotNull();
        assertThat(v43.getScript()).isEqualTo("V43__coaches_commissions_and_reports_programs.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V43__coaches_commissions_and_reports_programs.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS coaches");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS coach_commission_entries");
        assertThat(sql).contains("COACHES_MANAGEMENT");
        assertThat(sql).contains("REPORTS_CENTER");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V44__subscription_unpaid_authorization_and_permission.sql should allow SUBSCRIPTION_UNPAID and seed permission")
    void v44ScriptShouldSupportSubscriptionUnpaidAuthorizationAndPermission() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v44 = Arrays.stream(flyway.info().all())
                .filter(m -> "44".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v44).isNotNull();
        assertThat(v44.getScript()).isEqualTo("V44__subscription_unpaid_authorization_and_permission.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V44__subscription_unpaid_authorization_and_permission.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("SUBSCRIPTION_UNPAID");
        assertThat(sql).contains("subscriptions:assign_without_payment");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V45__allow_mixed_payment_method_on_orders.sql should allow MIXED in orders_payment_method_check")
    void v45ScriptShouldAllowMixedPaymentMethodOnOrders() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v45 = Arrays.stream(flyway.info().all())
                .filter(m -> "45".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v45).isNotNull();
        assertThat(v45.getScript()).isEqualTo("V45__allow_mixed_payment_method_on_orders.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V45__allow_mixed_payment_method_on_orders.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("orders_payment_method_check");
        assertThat(sql).contains("'MIXED'");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V46__add_order_receipt_print_tracking.sql should add print counter and audit columns on orders")
    void v46ScriptShouldAddOrderReceiptPrintTrackingColumns() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v46 = Arrays.stream(flyway.info().all())
                .filter(m -> "46".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v46).isNotNull();
        assertThat(v46.getScript()).isEqualTo("V46__add_order_receipt_print_tracking.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V46__add_order_receipt_print_tracking.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("ALTER TABLE orders");
        assertThat(sql).contains("receipt_print_count INTEGER NOT NULL DEFAULT 0");
        assertThat(sql).contains("last_printed_at TIMESTAMPTZ");
        assertThat(sql).contains("last_printed_by UUID");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V47__upgrade_production_report_templates.sql should add visual_config and production presets for POS, FINANCE and REPORTS")
    void v47ScriptShouldUpgradeReportTemplatesAndSeedFinanceReports() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v47 = Arrays.stream(flyway.info().all())
                .filter(m -> "47".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v47).isNotNull();
        assertThat(v47.getScript()).isEqualTo("V47__upgrade_production_report_templates.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V47__upgrade_production_report_templates.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("ALTER TABLE report_templates");
        assertThat(sql).containsIgnoringCase("ADD COLUMN IF NOT EXISTS visual_config");
        assertThat(sql).contains("company.nit");
        assertThat(sql).contains("isReprint");
        assertThat(sql).contains("FINANCE_SHIFT_80MM");
        assertThat(sql).contains("FINANCE_SHIFT_LETTER");
        assertThat(sql).contains("REPORTS_ANALYTICS_LETTER");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V48__wave1_catalog_inventory_soft_delete.sql should add soft-delete and lifecycle columns on Wave 1 tables")
    void v48ScriptShouldAddSoftDeleteAndLifecycleColumns() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v48 = Arrays.stream(flyway.info().all())
                .filter(m -> "48".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v48).isNotNull();
        assertThat(v48.getScript()).isEqualTo("V48__wave1_catalog_inventory_soft_delete.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V48__wave1_catalog_inventory_soft_delete.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("ALTER TABLE dishes");
        assertThat(sql).contains("ALTER TABLE combos");
        assertThat(sql).contains("ALTER TABLE categories");
        assertThat(sql).contains("ALTER TABLE ingredients");
        assertThat(sql).contains("ALTER TABLE modifier_groups");
        assertThat(sql).contains("ALTER TABLE daily_menus");
        assertThat(sql).contains("ALTER TABLE inventory_items");
        assertThat(sql).contains("deleted_at TIMESTAMPTZ");
        assertThat(sql).contains("deleted_by UUID");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V49__menu_redesign_icons_permissions_and_company_tabs.sql should sanitize icons, permissions and register COMPANY_RECYCLE_BIN")
    void v49ScriptShouldSanitizeMenuAndAddCompanyRecycleBinProgram() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v49 = Arrays.stream(flyway.info().all())
                .filter(m -> "49".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v49).isNotNull();
        assertThat(v49.getScript()).isEqualTo("V49__menu_redesign_icons_permissions_and_company_tabs.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V49__menu_redesign_icons_permissions_and_company_tabs.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("COMPANY_RECYCLE_BIN");
        assertThat(sql).contains("company:recycle_bin");
        assertThat(sql).contains("chart-square");
        assertThat(sql).contains("box-minimalistic");
        assertThat(sql).contains("buildings-2");
        assertThat(sql).contains("users-group");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V50__granular_delete_permissions_and_category_prefix_partial_index.sql should seed *:delete permissions and partial unique index")
    void v50ScriptShouldSeedGranularDeletePermissionsAndPartialCategoryPrefixIndex() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v50 = Arrays.stream(flyway.info().all())
                .filter(m -> "50".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v50).isNotNull();
        assertThat(v50.getScript()).isEqualTo("V50__granular_delete_permissions_and_category_prefix_partial_index.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V50__granular_delete_permissions_and_category_prefix_partial_index.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("catalog:delete");
        assertThat(sql).contains("inventory:delete");
        assertThat(sql).contains("customers:delete");
        assertThat(sql).contains("subscriptions:delete");
        assertThat(sql).contains("coaches:delete");
        assertThat(sql).contains("pricing:delete");
        assertThat(sql).contains("users:delete");
        assertThat(sql).contains("roles:delete");
        assertThat(sql).contains("reporting:delete");
        assertThat(sql).contains("WHERE r.code IN ('ADMIN_TENANT', 'SUPERADMIN')");
        assertThat(sql).contains("uq_categories_tenant_prefix");
        assertThat(sql).contains("WHERE deleted_at IS NULL");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V51__wave2_soft_delete_and_delete_program_permissions.sql should add Wave 2 soft delete columns, partial document index and program delete permissions")
    void v51ScriptShouldAddWave2SoftDeleteColumnsAndPartialCustomerDocumentIndex() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v51 = Arrays.stream(flyway.info().all())
                .filter(m -> "51".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v51).isNotNull();
        assertThat(v51.getScript()).isEqualTo("V51__wave2_soft_delete_and_delete_program_permissions.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V51__wave2_soft_delete_and_delete_program_permissions.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("ALTER TABLE membership_plans");
        assertThat(sql).contains("ALTER TABLE customers");
        assertThat(sql).contains("ALTER TABLE coaches");
        assertThat(sql).contains("ALTER TABLE pricing_rules");
        assertThat(sql).contains("ALTER TABLE promotions");
        assertThat(sql).contains("uq_customers_tenant_document");
        assertThat(sql).contains("AND deleted_at IS NULL");
        assertThat(sql).contains("('CATALOG_ITEMS', 'catalog:delete')");
        assertThat(sql).contains("('CRM_CUSTOMERS', 'customers:delete')");
        assertThat(sql).contains("('SUBSCRIPTIONS_PLANS', 'subscriptions:delete')");
        assertThat(sql).contains("('COACHES_MANAGEMENT', 'coaches:delete')");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V52__wave3_security_and_reporting_soft_delete.sql should add soft delete columns and partial unique indexes on app_users, roles, and report_templates without altering branches")
    void v52ScriptShouldAddWave3SoftDeleteColumnsAndPartialUniqueIndexes() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v52 = Arrays.stream(flyway.info().all())
                .filter(m -> "52".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v52).isNotNull();
        assertThat(v52.getScript()).isEqualTo("V52__wave3_security_and_reporting_soft_delete.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V52__wave3_security_and_reporting_soft_delete.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("ALTER TABLE app_users");
        assertThat(sql).contains("ALTER TABLE roles");
        assertThat(sql).contains("ALTER TABLE report_templates");
        assertThat(sql).doesNotContain("ALTER TABLE branches");
        assertThat(sql).contains("uq_user_tenant_username_active");
        assertThat(sql).contains("uq_user_tenant_email_active");
        assertThat(sql).contains("uq_role_tenant_code_active");
        assertThat(sql).contains("uq_report_template_code_active");
        assertThat(sql).contains("WHERE deleted_at IS NULL");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V53__gym_full_catalog_and_default_pinned_apps.sql should enable full catalog for GYM and add default_pinned_apps_json")
    void v53ScriptShouldEnableFullCatalogForGymAndAddDefaultPinnedAppsColumn() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v53 = Arrays.stream(flyway.info().all())
                .filter(m -> "53".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v53).isNotNull();
        assertThat(v53.getScript()).isEqualTo("V53__gym_full_catalog_and_default_pinned_apps.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V53__gym_full_catalog_and_default_pinned_apps.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("CATALOG_MENUS");
        assertThat(sql).contains("CATALOG_MODIFIERS");
        assertThat(sql).contains("CATALOG_RECIPES");
        assertThat(sql).contains("default_pinned_apps_json");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V54__catalog_sort_order_and_pos_indexes.sql should add sort_order columns and partial POS indexes")
    void v54ScriptShouldAddSortOrderAndPartialPosIndexes() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v54 = Arrays.stream(flyway.info().all())
                .filter(m -> "54".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v54).isNotNull();
        assertThat(v54.getScript()).isEqualTo("V54__catalog_sort_order_and_pos_indexes.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V54__catalog_sort_order_and_pos_indexes.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("ALTER TABLE dishes ADD COLUMN IF NOT EXISTS sort_order");
        assertThat(sql).contains("ALTER TABLE combos ADD COLUMN IF NOT EXISTS sort_order");
        assertThat(sql).contains("idx_dishes_tenant_pos_order");
        assertThat(sql).contains("idx_dishes_tenant_cat_pos_order");
        assertThat(sql).contains("idx_combos_tenant_pos_order");
        assertThat(sql).contains("idx_combos_tenant_cat_pos_order");
        assertThat(sql).contains("WHERE deleted_at IS NULL");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V57__transactional_mail_engine_and_housekeeping.sql should create mail engine tables and housekeeping settings")
    void v57ScriptShouldCreateMailEngineTablesAndHousekeepingSettings() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v57 = Arrays.stream(flyway.info().all())
                .filter(m -> "57".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v57).isNotNull();
        assertThat(v57.getScript()).isEqualTo("V57__transactional_mail_engine_and_housekeeping.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V57__transactional_mail_engine_and_housekeeping.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("mail_provider_config");
        assertThat(sql).contains("mail_templates");
        assertThat(sql).contains("mail_messages");
        assertThat(sql).contains("mail_delivery_attempts");
        assertThat(sql).contains("housekeeping.mail_messages_retention_days");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V58__customers_address_column.sql should add optional address column to customers")
    void v58ScriptShouldAddAddressColumnToCustomers() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v58 = Arrays.stream(flyway.info().all())
                .filter(m -> "58".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v58).isNotNull();
        assertThat(v58.getScript()).isEqualTo("V58__customers_address_column.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V58__customers_address_column.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("ALTER TABLE customers");
        assertThat(sql).containsIgnoringCase("ADD COLUMN IF NOT EXISTS address VARCHAR(255) NULL");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V59__password_reset_tokens.sql should create password_reset_tokens table with housekeeping-compatible columns")
    void v59ScriptShouldCreatePasswordResetTokensTable() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v59 = Arrays.stream(flyway.info().all())
                .filter(m -> "59".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v59).isNotNull();
        assertThat(v59.getScript()).isEqualTo("V59__password_reset_tokens.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V59__password_reset_tokens.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("CREATE TABLE IF NOT EXISTS password_reset_tokens");
        assertThat(sql).contains("token_hash VARCHAR(64) NOT NULL UNIQUE");
        assertThat(sql).contains("expires_at TIMESTAMPTZ NOT NULL");
        assertThat(sql).contains("used_at TIMESTAMPTZ");
        assertThat(sql).contains("idx_password_reset_tokens_user_active");
        assertThat(sql).contains("idx_password_reset_tokens_expires_at");
        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V60__compensation_policies_and_subscription_session_share.sql should create reusable policies, historical assignments, paid_amount and partial index")
    void v60ScriptShouldCreateCompensationPoliciesAndSubscriptionPaidAmount() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v60 = Arrays.stream(flyway.info().all())
                .filter(m -> "60".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v60).isNotNull();
        assertThat(v60.getScript()).isEqualTo("V60__compensation_policies_and_subscription_session_share.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V60__compensation_policies_and_subscription_session_share.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("ALTER TABLE customer_subscriptions");
        assertThat(sql).containsIgnoringCase("ADD COLUMN IF NOT EXISTS paid_amount NUMERIC(12,2)");
        assertThat(sql).containsIgnoringCase("idx_attendance_logs_granted_branch_time");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS compensation_policies");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS staff_policy_assignments");
        assertThat(sql).containsIgnoringCase("uq_staff_policy_assignment_open");
        assertThat(sql).containsIgnoringCase("evidence_snapshot_json JSONB");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("V61__standardized_inventory_categories_lots_and_counts.sql should create categories, packagings, lots, counts and unify inventory")
    void v61ScriptShouldCreateCategoriesLotsCountsAndUnifyInventory() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load();

        MigrationInfo v61 = Arrays.stream(flyway.info().all())
                .filter(m -> "61".equals(m.getVersion().getVersion()))
                .findFirst()
                .orElse(null);

        assertThat(v61).isNotNull();
        assertThat(v61.getScript()).isEqualTo("V61__standardized_inventory_categories_lots_and_counts.sql");

        ClassPathResource resource = new ClassPathResource("db/migration/V61__standardized_inventory_categories_lots_and_counts.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_categories");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_item_packagings");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_lots");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_count_sessions");
        assertThat(sql).containsIgnoringCase("CREATE TABLE IF NOT EXISTS inventory_count_lines");
        assertThat(sql).containsIgnoringCase("materialized_path");
        assertThat(sql).containsIgnoringCase("uq_branch_stock_tenant_branch_item");
        assertThat(sql).containsIgnoringCase("uq_dish_recipe_item");
        assertThat(sql).containsIgnoringCase("DROP TABLE IF EXISTS ingredients");
        assertThat(sql).doesNotContain("DO $$");

        long openParens = sql.chars().filter(ch -> ch == '(').count();
        long closeParens = sql.chars().filter(ch -> ch == ')').count();
        assertThat(openParens).isEqualTo(closeParens);
    }

    @Test
    @DisplayName("Valida la migración V64: estados del turno, modalidad, cuadres, participantes e historial (TASK-1137)")
    void shouldValidateV64ShiftStatesMigration() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V64__shift_states_and_blind_close.sql");
        assertThat(resource.exists()).isTrue();

        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertThat(sql).contains("SET status = 'IN_REVIEW' WHERE status = 'CLOSED'");
        for (ShiftStatus status : ShiftStatus.values()) {
            assertThat(sql).contains("'" + status.name() + "'");
        }
        assertThat(sql.indexOf("DROP CONSTRAINT IF EXISTS cash_shifts_status_check"))
            .isLessThan(sql.indexOf("SET status = 'IN_REVIEW'"));
        for (String table : List.of("shift_reconciliations", "shift_participants", "shift_events")) {
            assertThat(sql).contains("CREATE TABLE IF NOT EXISTS " + table);
        }
        assertThat(sql).doesNotContain("DO $$");
    }

    @Test
    @DisplayName("Valida la migración V65: estados y resultados coinciden con el dominio (TASK-1138)")
    void shouldValidateV65FailedEventRecovery() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V65__failed_event_recovery.sql");
        String sql;
        try (InputStream is = resource.getInputStream()) {
            sql = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        for (Enum<?>[] values : List.of(ProcessStatus.values(), StockOperation.values(), ItemOutcome.values())) {
            for (Enum<?> value : values) {
                assertThat(sql).contains("'" + value.name() + "'");
            }
        }
        assertThat(sql)
            .contains("UNIQUE (tenant_id, reference_id, process)")
            .contains("UNIQUE (tenant_id, order_id, operation)")
            .doesNotContain("DO $$");
    }
}
