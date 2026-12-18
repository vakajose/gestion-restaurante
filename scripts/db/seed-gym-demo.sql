-- ============================================================================
-- Script idempotente de datos demo para exposición (Vertical GYM)
-- Uso:
--   psql -h <HOST> -U postgres -d <DB> \
--     -v target_tenant_slug='mi-gimnasio' \
--     -f scripts/db/seed-gym-demo.sql
--
-- Opcional: pasar -v target_branch_name='Sede Central' (si se omite o va vacío,
-- toma automáticamente la primera sucursal activa de la empresa).
-- ============================================================================

\set ON_ERROR_STOP on
\if :{?target_tenant_slug}
\else
  \set target_tenant_slug 'gym-demo'
\endif
\if :{?target_branch_name}
\else
  \set target_branch_name ''
\endif

BEGIN;

SET LOCAL app.demo_tenant_slug = :'target_tenant_slug';
SET LOCAL app.demo_branch_name = :'target_branch_name';

DO $$
DECLARE
    v_slug          TEXT := current_setting('app.demo_tenant_slug', true);
    v_branch_name   TEXT := NULLIF(BTRIM(current_setting('app.demo_branch_name', true)), '');
    v_tenant_id     UUID;
    v_branch_id     UUID;

    -- Categorías
    v_cat_mem       UUID;
    v_cat_beb       UUID;
    v_cat_cmb       UUID;

    -- Productos / Servicios / Combo
    v_dish_mem_mes  UUID;
    v_dish_mem_pack UUID;
    v_dish_agua     UUID;
    v_dish_batido   UUID;
    v_combo_inicio  UUID;

    -- Planes
    v_plan_libre    UUID;
    v_plan_pack12   UUID;
    v_plan_prueba   UUID;

    -- Socios
    v_cust_mateo    UUID;
    v_cust_lucia    UUID;
    v_cust_carlos   UUID;
    v_cust_sofia    UUID;
    v_cust_andres   UUID;

    -- Suscripciones
    v_sub_mateo     UUID;
    v_sub_lucia     UUID;
    v_sub_carlos    UUID;
    v_sub_sofia     UUID;
    v_sub_andres    UUID;

    -- Personal, Disciplinas, Salones, Plantillas
    v_staff_valeria UUID;
    v_staff_diego   UUID;
    v_staff_ana     UUID;
    v_staff_limp    UUID;
    v_disc_musc     UUID;
    v_disc_spin     UUID;
    v_space_main    UUID;
    v_space_spin    UUID;
    v_tpl_musc_am   UUID;
BEGIN
    SELECT id INTO v_tenant_id
    FROM tenants
    WHERE slug = v_slug AND is_active = TRUE
    LIMIT 1;

    IF v_tenant_id IS NULL THEN
        RAISE EXCEPTION 'No se encontró ninguna empresa activa con slug "%".', v_slug;
    END IF;

    IF v_branch_name IS NOT NULL THEN
        SELECT id INTO v_branch_id
        FROM branches
        WHERE tenant_id = v_tenant_id AND name = v_branch_name AND is_active = TRUE
        LIMIT 1;
    ELSE
        SELECT id INTO v_branch_id
        FROM branches
        WHERE tenant_id = v_tenant_id AND is_active = TRUE
        ORDER BY created_at ASC
        LIMIT 1;
    END IF;

    IF v_branch_id IS NULL THEN
        RAISE EXCEPTION 'No se encontró sucursal activa para la empresa "%".', v_slug;
    END IF;

    RAISE NOTICE 'Sembrando datos demo GYM para tenant=% (%) en branch=%', v_slug, v_tenant_id, v_branch_id;

    -- 1. Categorías
    SELECT id INTO v_cat_mem FROM categories WHERE tenant_id = v_tenant_id AND name = 'Membresías y Pases' AND deleted_at IS NULL LIMIT 1;
    IF v_cat_mem IS NULL THEN
        INSERT INTO categories (id, tenant_id, name, icon, sort_order, code_prefix, is_active, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, 'Membresías y Pases', 'dumbbell', 1, 'MEM', TRUE, NOW())
        RETURNING id INTO v_cat_mem;
    END IF;

    SELECT id INTO v_cat_beb FROM categories WHERE tenant_id = v_tenant_id AND name = 'Bebidas y Suplementos' AND deleted_at IS NULL LIMIT 1;
    IF v_cat_beb IS NULL THEN
        INSERT INTO categories (id, tenant_id, name, icon, sort_order, code_prefix, is_active, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, 'Bebidas y Suplementos', 'cup', 2, 'BEB', TRUE, NOW())
        RETURNING id INTO v_cat_beb;
    END IF;

    SELECT id INTO v_cat_cmb FROM categories WHERE tenant_id = v_tenant_id AND name = 'Combos' AND deleted_at IS NULL LIMIT 1;
    IF v_cat_cmb IS NULL THEN
        INSERT INTO categories (id, tenant_id, name, icon, sort_order, code_prefix, is_active, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, 'Combos', 'box-minimalistic', 0, 'CMB', TRUE, NOW())
        RETURNING id INTO v_cat_cmb;
    END IF;

    -- 2. Productos / Servicios / Combo
    SELECT id INTO v_dish_mem_mes FROM dishes WHERE tenant_id = v_tenant_id AND code = 'MEM-001' AND deleted_at IS NULL LIMIT 1;
    IF v_dish_mem_mes IS NULL THEN
        INSERT INTO dishes (id, tenant_id, branch_id, category_id, code, name, description, sale_price, is_active, inventory_strategy, allow_negative_stock_override, item_type, sort_order, version, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cat_mem, 'MEM-001', 'Mensualidad Acceso Libre', 'Acceso ilimitado por 30 días en horario completo', 220.00, TRUE, 'COMMERCIAL_NO_INVENTORY', FALSE, 'SERVICE', 10, 0, NOW())
        RETURNING id INTO v_dish_mem_mes;
    END IF;

    SELECT id INTO v_dish_mem_pack FROM dishes WHERE tenant_id = v_tenant_id AND code = 'MEM-002' AND deleted_at IS NULL LIMIT 1;
    IF v_dish_mem_pack IS NULL THEN
        INSERT INTO dishes (id, tenant_id, branch_id, category_id, code, name, description, sale_price, is_active, inventory_strategy, allow_negative_stock_override, item_type, sort_order, version, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cat_mem, 'MEM-002', 'Paquete 12 Sesiones', '12 ingresos válidos durante 45 días', 180.00, TRUE, 'COMMERCIAL_NO_INVENTORY', FALSE, 'SERVICE', 20, 0, NOW())
        RETURNING id INTO v_dish_mem_pack;
    END IF;

    SELECT id INTO v_dish_agua FROM dishes WHERE tenant_id = v_tenant_id AND code = 'BEB-001' AND deleted_at IS NULL LIMIT 1;
    IF v_dish_agua IS NULL THEN
        INSERT INTO dishes (id, tenant_id, branch_id, category_id, code, name, description, sale_price, is_active, inventory_strategy, allow_negative_stock_override, item_type, sort_order, version, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cat_beb, 'BEB-001', 'Agua Mineral 600ml', 'Botella fría de mostrador', 8.00, TRUE, 'COMMERCIAL_NO_INVENTORY', FALSE, 'PHYSICAL_PRODUCT', 100, 0, NOW())
        RETURNING id INTO v_dish_agua;
    END IF;

    SELECT id INTO v_dish_batido FROM dishes WHERE tenant_id = v_tenant_id AND code = 'BEB-002' AND deleted_at IS NULL LIMIT 1;
    IF v_dish_batido IS NULL THEN
        INSERT INTO dishes (id, tenant_id, branch_id, category_id, code, name, description, sale_price, is_active, inventory_strategy, allow_negative_stock_override, item_type, sort_order, version, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cat_beb, 'BEB-002', 'Batido Proteína Whey', 'Batido post-entreno 30g proteína', 25.00, TRUE, 'COMMERCIAL_NO_INVENTORY', FALSE, 'PHYSICAL_PRODUCT', 110, 0, NOW())
        RETURNING id INTO v_dish_batido;
    END IF;

    SELECT id INTO v_combo_inicio FROM combos WHERE tenant_id = v_tenant_id AND code = 'CMB-001' AND deleted_at IS NULL LIMIT 1;
    IF v_combo_inicio IS NULL THEN
        INSERT INTO combos (id, tenant_id, branch_id, category_id, code, name, description, base_price, is_active, sort_order, version, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cat_cmb, 'CMB-001', 'Combo Inicio Fit', 'Mensualidad Acceso Libre + Batido Proteína', 235.00, TRUE, 0, 0, NOW())
        RETURNING id INTO v_combo_inicio;

        INSERT INTO combo_items (id, combo_id, name, selection_mode, is_required, default_dish_id, quantity, sort_order, selection_source, course_type, min_selections, max_selections)
        VALUES
          (gen_random_uuid(), v_combo_inicio, 'Mensualidad', 'FIXED', TRUE, v_dish_mem_mes, 1, 1, 'FIXED', 'MAIN', 1, 1),
          (gen_random_uuid(), v_combo_inicio, 'Batido', 'FIXED', TRUE, v_dish_batido, 1, 2, 'FIXED', 'BEVERAGE', 1, 1);
    END IF;

    -- 3. Planes de Suscripción y Triggers
    SELECT id INTO v_plan_libre FROM membership_plans WHERE tenant_id = v_tenant_id AND name = 'Mensualidad Libre' AND deleted_at IS NULL LIMIT 1;
    IF v_plan_libre IS NULL THEN
        INSERT INTO membership_plans (id, tenant_id, name, description, plan_mode, duration_days, total_sessions, branch_scope, default_branch_id, allow_freeze, max_freeze_days, selection_priority, is_active, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, 'Mensualidad Libre', 'Acceso ilimitado 30 días con hasta 7 días de congelamiento', 'DURATION', 30, NULL, 'ALL_BRANCHES', v_branch_id, TRUE, 7, 1, TRUE, 0, NOW(), NOW())
        RETURNING id INTO v_plan_libre;

        INSERT INTO membership_plan_triggers (id, tenant_id, plan_id, trigger_source, catalog_item_id, catalog_item_kind, quantity_multiplier, is_active, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_plan_libre, 'CATALOG_ITEM', v_dish_mem_mes, 'DISH', 1, TRUE, NOW());
    END IF;

    SELECT id INTO v_plan_pack12 FROM membership_plans WHERE tenant_id = v_tenant_id AND name = 'Paquete 12 Sesiones' AND deleted_at IS NULL LIMIT 1;
    IF v_plan_pack12 IS NULL THEN
        INSERT INTO membership_plans (id, tenant_id, name, description, plan_mode, duration_days, total_sessions, branch_scope, default_branch_id, allow_freeze, max_freeze_days, selection_priority, is_active, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, 'Paquete 12 Sesiones', '12 ingresos válidos en 45 días', 'SESSION_PACK', 45, 12, 'ALL_BRANCHES', v_branch_id, FALSE, 0, 2, TRUE, 0, NOW(), NOW())
        RETURNING id INTO v_plan_pack12;

        INSERT INTO membership_plan_triggers (id, tenant_id, plan_id, trigger_source, catalog_item_id, catalog_item_kind, quantity_multiplier, is_active, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_plan_pack12, 'CATALOG_ITEM', v_dish_mem_pack, 'DISH', 1, TRUE, NOW());
    END IF;

    SELECT id INTO v_plan_prueba FROM membership_plans WHERE tenant_id = v_tenant_id AND name = 'Prueba Gratuita 1 Ingreso' AND deleted_at IS NULL LIMIT 1;
    IF v_plan_prueba IS NULL THEN
        INSERT INTO membership_plans (id, tenant_id, name, description, plan_mode, duration_days, total_sessions, branch_scope, default_branch_id, allow_freeze, max_freeze_days, selection_priority, is_active, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, 'Prueba Gratuita 1 Ingreso', 'Pase de cortesía asignado automáticamente al registrar un nuevo socio', 'SESSION_PACK', 7, 1, 'ALL_BRANCHES', v_branch_id, FALSE, 0, 10, TRUE, 0, NOW(), NOW())
        RETURNING id INTO v_plan_prueba;

        INSERT INTO membership_plan_triggers (id, tenant_id, plan_id, trigger_source, catalog_item_id, catalog_item_kind, quantity_multiplier, is_active, created_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_plan_prueba, 'CUSTOMER_ONBOARDING', NULL, NULL, 1, TRUE, NOW());
    END IF;

    -- 4. Socios, Suscripciones y Asistencias
    SELECT id INTO v_cust_mateo FROM customers WHERE tenant_id = v_tenant_id AND document_number = '8001001' AND deleted_at IS NULL LIMIT 1;
    IF v_cust_mateo IS NULL THEN
        INSERT INTO customers (id, tenant_id, home_branch_id, document_type, document_number, full_name, phone, email, status, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'CI', '8001001', 'Mateo Morales', '70001001', 'mateo.demo@example.com', 'ACTIVE', 0, NOW(), NOW())
        RETURNING id INTO v_cust_mateo;

        INSERT INTO customer_subscriptions (id, tenant_id, branch_id, customer_id, plan_id, status, start_date, end_date, used_count, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_mateo, v_plan_libre, 'ACTIVE', CURRENT_DATE - 10, CURRENT_DATE + 20, 3, 0, NOW(), NOW())
        RETURNING id INTO v_sub_mateo;

        INSERT INTO attendance_logs (id, tenant_id, branch_id, customer_id, subscription_id, credential_type, credential_value_masked, decision, client_event_id, checked_in_at)
        VALUES
          (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_mateo, v_sub_mateo, 'CI', '***1001', 'GRANTED', gen_random_uuid(), NOW() - INTERVAL '2 days'),
          (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_mateo, v_sub_mateo, 'QR_CAMERA', 'QR-MATEO', 'GRANTED', gen_random_uuid(), NOW() - INTERVAL '1 day'),
          (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_mateo, v_sub_mateo, 'CI', '***1001', 'GRANTED', gen_random_uuid(), DATE_TRUNC('day', NOW()) + INTERVAL '8 hours');
    END IF;

    SELECT id INTO v_cust_lucia FROM customers WHERE tenant_id = v_tenant_id AND document_number = '8001002' AND deleted_at IS NULL LIMIT 1;
    IF v_cust_lucia IS NULL THEN
        INSERT INTO customers (id, tenant_id, home_branch_id, document_type, document_number, full_name, phone, email, status, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'CI', '8001002', 'Lucía Fernández', '70001002', 'lucia.demo@example.com', 'ACTIVE', 0, NOW(), NOW())
        RETURNING id INTO v_cust_lucia;

        INSERT INTO customer_subscriptions (id, tenant_id, branch_id, customer_id, plan_id, status, start_date, end_date, used_count, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_lucia, v_plan_libre, 'ACTIVE', CURRENT_DATE - 28, CURRENT_DATE + 2, 12, 0, NOW(), NOW())
        RETURNING id INTO v_sub_lucia;

        INSERT INTO attendance_logs (id, tenant_id, branch_id, customer_id, subscription_id, credential_type, credential_value_masked, decision, client_event_id, checked_in_at)
        VALUES
          (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_lucia, v_sub_lucia, 'CI', '***1002', 'GRANTED', gen_random_uuid(), DATE_TRUNC('day', NOW()) + INTERVAL '18 hours');
    END IF;

    SELECT id INTO v_cust_carlos FROM customers WHERE tenant_id = v_tenant_id AND document_number = '8001003' AND deleted_at IS NULL LIMIT 1;
    IF v_cust_carlos IS NULL THEN
        INSERT INTO customers (id, tenant_id, home_branch_id, document_type, document_number, full_name, phone, status, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'CI', '8001003', 'Carlos Mendoza', '70001003', 'ACTIVE', 0, NOW(), NOW())
        RETURNING id INTO v_cust_carlos;

        INSERT INTO customer_subscriptions (id, tenant_id, branch_id, customer_id, plan_id, status, start_date, end_date, used_count, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_carlos, v_plan_libre, 'FROZEN', CURRENT_DATE - 15, CURRENT_DATE + 15, 5, 0, NOW(), NOW())
        RETURNING id INTO v_sub_carlos;

        INSERT INTO attendance_logs (id, tenant_id, branch_id, customer_id, subscription_id, credential_type, credential_value_masked, decision, denial_reason, client_event_id, checked_in_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_carlos, v_sub_carlos, 'CI', '***1003', 'DENIED', 'SUBSCRIPTION_FROZEN', gen_random_uuid(), NOW() - INTERVAL '3 hours');
    END IF;

    SELECT id INTO v_cust_sofia FROM customers WHERE tenant_id = v_tenant_id AND document_number = '8001004' AND deleted_at IS NULL LIMIT 1;
    IF v_cust_sofia IS NULL THEN
        INSERT INTO customers (id, tenant_id, home_branch_id, document_type, document_number, full_name, phone, status, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'CI', '8001004', 'Sofía Vargas', '70001004', 'ACTIVE', 0, NOW(), NOW())
        RETURNING id INTO v_cust_sofia;

        INSERT INTO customer_subscriptions (id, tenant_id, branch_id, customer_id, plan_id, status, start_date, end_date, used_count, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_sofia, v_plan_libre, 'EXPIRED', CURRENT_DATE - 35, CURRENT_DATE - 5, 18, 0, NOW(), NOW())
        RETURNING id INTO v_sub_sofia;

        INSERT INTO attendance_logs (id, tenant_id, branch_id, customer_id, subscription_id, credential_type, credential_value_masked, decision, denial_reason, client_event_id, checked_in_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_sofia, v_sub_sofia, 'CI', '***1004', 'DENIED', 'SUBSCRIPTION_EXPIRED', gen_random_uuid(), NOW() - INTERVAL '1 hour');
    END IF;

    SELECT id INTO v_cust_andres FROM customers WHERE tenant_id = v_tenant_id AND document_number = '8001005' AND deleted_at IS NULL LIMIT 1;
    IF v_cust_andres IS NULL THEN
        INSERT INTO customers (id, tenant_id, home_branch_id, document_type, document_number, full_name, phone, status, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'CI', '8001005', 'Andrés Rojas', '70001005', 'ACTIVE', 0, NOW(), NOW())
        RETURNING id INTO v_cust_andres;

        INSERT INTO customer_subscriptions (id, tenant_id, branch_id, customer_id, plan_id, status, start_date, end_date, initial_sessions, remaining_sessions, used_count, version, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_cust_andres, v_plan_pack12, 'ACTIVE', CURRENT_DATE - 10, CURRENT_DATE + 35, 12, 7, 5, 0, NOW(), NOW())
        RETURNING id INTO v_sub_andres;
    END IF;

    -- 5. Personal, Disciplinas, Salones, Plantillas y Compensación
    SELECT id INTO v_staff_valeria FROM staff_members WHERE tenant_id = v_tenant_id AND full_name = 'Valeria Rojas' AND deleted_at IS NULL LIMIT 1;
    IF v_staff_valeria IS NULL THEN
        INSERT INTO staff_members (id, tenant_id, branch_id, full_name, document_number, phone, staff_category, engagement_type, specialty_summary, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Valeria Rojas', '9001001', '71001001', 'COACH', 'INTERNAL', 'Musculación y Funcional', 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_staff_valeria;
    END IF;

    SELECT id INTO v_staff_diego FROM staff_members WHERE tenant_id = v_tenant_id AND full_name = 'Diego Castro' AND deleted_at IS NULL LIMIT 1;
    IF v_staff_diego IS NULL THEN
        INSERT INTO staff_members (id, tenant_id, branch_id, full_name, document_number, phone, staff_category, engagement_type, specialty_summary, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Diego Castro', '9001002', '71001002', 'COACH', 'INTERNAL', 'Spinning y Cardio', 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_staff_diego;
    END IF;

    SELECT id INTO v_staff_ana FROM staff_members WHERE tenant_id = v_tenant_id AND full_name = 'Ana Pérez' AND deleted_at IS NULL LIMIT 1;
    IF v_staff_ana IS NULL THEN
        INSERT INTO staff_members (id, tenant_id, branch_id, full_name, document_number, phone, staff_category, engagement_type, specialty_summary, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Ana Pérez', '9001003', '71001003', 'RECEPTIONIST', 'INTERNAL', 'Recepción Turno Tarde', 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_staff_ana;
    END IF;

    SELECT id INTO v_staff_limp FROM staff_members WHERE tenant_id = v_tenant_id AND full_name = 'Servicios Limpieza Express' AND deleted_at IS NULL LIMIT 1;
    IF v_staff_limp IS NULL THEN
        INSERT INTO staff_members (id, tenant_id, branch_id, full_name, staff_category, engagement_type, specialty_summary, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Servicios Limpieza Express', 'CLEANING', 'EXTERNAL_CONTRACTOR', 'Limpieza general nocturna', 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_staff_limp;
    END IF;

    SELECT id INTO v_disc_musc FROM disciplines WHERE tenant_id = v_tenant_id AND name = 'Musculación Abierta' AND deleted_at IS NULL LIMIT 1;
    IF v_disc_musc IS NULL THEN
        INSERT INTO disciplines (id, tenant_id, branch_id, name, code, color_hex, icon, discipline_mode, is_default_open, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Musculación Abierta', 'MUSC', '#2563EB', 'fitness', 'OPEN_AREA', TRUE, 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_disc_musc;
    END IF;

    SELECT id INTO v_disc_spin FROM disciplines WHERE tenant_id = v_tenant_id AND name = 'Spinning' AND deleted_at IS NULL LIMIT 1;
    IF v_disc_spin IS NULL THEN
        INSERT INTO disciplines (id, tenant_id, branch_id, name, code, color_hex, icon, discipline_mode, is_default_open, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Spinning', 'SPIN', '#059669', 'fitness', 'DIRECTED_CLASS', FALSE, 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_disc_spin;
    END IF;

    SELECT id INTO v_space_main FROM schedule_spaces WHERE tenant_id = v_tenant_id AND branch_id = v_branch_id AND name = 'Salón Principal' AND deleted_at IS NULL LIMIT 1;
    IF v_space_main IS NULL THEN
        INSERT INTO schedule_spaces (id, tenant_id, branch_id, name, capacity, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Salón Principal', 40, 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_space_main;
    END IF;

    SELECT id INTO v_space_spin FROM schedule_spaces WHERE tenant_id = v_tenant_id AND branch_id = v_branch_id AND name = 'Sala Spinning' AND deleted_at IS NULL LIMIT 1;
    IF v_space_spin IS NULL THEN
        INSERT INTO schedule_spaces (id, tenant_id, branch_id, name, capacity, status, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, 'Sala Spinning', 20, 'ACTIVE', NOW(), NOW())
        RETURNING id INTO v_space_spin;
    END IF;

    SELECT id INTO v_tpl_musc_am FROM shift_templates WHERE tenant_id = v_tenant_id AND branch_id = v_branch_id AND title = 'Musculación Mañana' AND deleted_at IS NULL LIMIT 1;
    IF v_tpl_musc_am IS NULL THEN
        INSERT INTO shift_templates (id, tenant_id, branch_id, discipline_id, space_id, default_staff_id, title, days_of_week_mask, start_time, end_time, effective_from, is_active, created_at, updated_at)
        VALUES
          (gen_random_uuid(), v_tenant_id, v_branch_id, v_disc_musc, v_space_main, v_staff_valeria, 'Musculación Mañana', 31, '06:00', '10:00', CURRENT_DATE - 30, TRUE, NOW(), NOW()),
          (gen_random_uuid(), v_tenant_id, v_branch_id, v_disc_musc, v_space_main, v_staff_valeria, 'Musculación Tarde', 31, '17:00', '21:00', CURRENT_DATE - 30, TRUE, NOW(), NOW()),
          (gen_random_uuid(), v_tenant_id, v_branch_id, v_disc_spin, v_space_spin, v_staff_diego, 'Spinning Noche', 21, '18:00', '19:00', CURRENT_DATE - 30, TRUE, NOW(), NOW());
    END IF;

    -- Políticas de compensación de ejemplo
    IF NOT EXISTS (SELECT 1 FROM staff_compensation_policies WHERE tenant_id = v_tenant_id AND staff_member_id = v_staff_valeria) THEN
        INSERT INTO staff_compensation_policies (id, tenant_id, branch_id, staff_member_id, compensation_mode, rate_amount, effective_from, is_active, notes, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_staff_valeria, 'PER_ATTENDEE', 10.00, CURRENT_DATE - 30, TRUE, 'Bs. 10 por asistente válido en turno', NOW(), NOW());
    END IF;

    IF NOT EXISTS (SELECT 1 FROM staff_compensation_policies WHERE tenant_id = v_tenant_id AND staff_member_id = v_staff_diego) THEN
        INSERT INTO staff_compensation_policies (id, tenant_id, branch_id, staff_member_id, compensation_mode, rate_amount, effective_from, is_active, notes, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_staff_diego, 'FIXED_PER_SHIFT', 60.00, CURRENT_DATE - 30, TRUE, 'Bs. 60 por clase dictada', NOW(), NOW());
    END IF;

    IF NOT EXISTS (SELECT 1 FROM staff_compensation_policies WHERE tenant_id = v_tenant_id AND staff_member_id = v_staff_ana) THEN
        INSERT INTO staff_compensation_policies (id, tenant_id, branch_id, staff_member_id, compensation_mode, period_unit, rate_amount, effective_from, is_active, notes, created_at, updated_at)
        VALUES (gen_random_uuid(), v_tenant_id, v_branch_id, v_staff_ana, 'FIXED_PERIOD', 'MONTHLY', 2800.00, CURRENT_DATE - 30, TRUE, 'Sueldo fijo mensual recepción', NOW(), NOW());
    END IF;
END $$;

COMMIT;
