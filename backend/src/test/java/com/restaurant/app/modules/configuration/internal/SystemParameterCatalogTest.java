package com.restaurant.app.modules.configuration.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.common.exception.ValidationException;
import com.restaurant.app.modules.configuration.api.ParameterCategory;
import com.restaurant.app.modules.configuration.api.ParameterCriticality;
import com.restaurant.app.modules.configuration.api.ParameterOptionDto;
import com.restaurant.app.modules.configuration.api.ParameterScope;
import com.restaurant.app.modules.configuration.api.ParameterType;
import com.restaurant.app.modules.configuration.api.SystemParameter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SystemParameterCatalogTest {

    @Test
    @DisplayName("Validación del recurso JSON parameters-catalog.json y correspondencia exacta con SystemParameter")
    void validateParametersCatalogJson() throws Exception {
        String resourcePath = "/config/parameters-catalog.json";
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            assertThat(is).as("El archivo %s debe existir en el classpath", resourcePath).isNotNull();

            ObjectMapper mapper = new ObjectMapper();
            List<SystemParameterCatalog.ParameterDefinition> catalog = mapper.readValue(
                is,
                new TypeReference<List<SystemParameterCatalog.ParameterDefinition>>() {}
            );

            assertThat(catalog).as("El catálogo debe contener exactamente 50 parámetros").hasSize(50);

            Set<String> catalogKeys = catalog.stream()
                .map(SystemParameterCatalog.ParameterDefinition::key)
                .collect(Collectors.toSet());

            Set<String> enumKeys = Set.of(SystemParameter.values()).stream()
                .map(SystemParameter::getKey)
                .collect(Collectors.toSet());

            assertThat(catalogKeys).as("Las claves del JSON deben coincidir exactamente con el enum SystemParameter")
                .isEqualTo(enumKeys);

            for (SystemParameterCatalog.ParameterDefinition def : catalog) {
                assertThat(def.key()).isNotBlank();
                assertThat(def.name()).isNotBlank();
                assertThat(def.description()).isNotBlank();
                assertThat(def.category()).isNotNull();
                assertThat(def.type()).isNotNull();
                assertThat(def.defaultValue()).isNotNull();
                assertThat(def.allowedScope()).isNotNull();
                assertThat(def.criticality()).isNotNull();
                assertThat(def.help()).as("El parámetro %s debe tener ayuda contextual", def.key()).isNotNull();
                assertThat(def.help().impact()).as("El parámetro %s debe tener impacto operativo", def.key()).isNotBlank();
                assertThat(def.help().example()).as("El parámetro %s debe tener ejemplo práctico", def.key()).isNotBlank();

                if (def.type() == ParameterType.ENUM || def.type() == ParameterType.MULTI_ENUM) {
                    assertThat(def.options()).as("El parámetro %s %s debe tener opciones", def.type(), def.key()).isNotEmpty();
                    for (ParameterOptionDto opt : def.options()) {
                        assertThat(opt.value()).isNotBlank();
                        assertThat(opt.label()).isNotBlank();
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("El catálogo contiene todos los parámetros canónicos de SystemParameter")
    void shouldContainAllCanonicalParameters() {
        for (SystemParameter param : SystemParameter.values()) {
            Optional<SystemParameterCatalog.ParameterDefinition> def = SystemParameterCatalog.getDefinition(param.getKey());
            assertThat(def).isPresent();
            assertThat(def.get().key()).isEqualTo(param.getKey());
            assertThat(def.get().defaultValue()).isNotNull();
            assertThat(def.get().category()).isNotNull();
            assertThat(def.get().type()).isNotNull();
            assertThat(def.get().allowedScope()).isNotNull();
            assertThat(def.get().help()).isNotNull();
        }
    }

    @Test
    @DisplayName("Filtrado por categoría retorna únicamente parámetros correspondientes")
    void shouldFilterByCategory() {
        List<SystemParameterCatalog.ParameterDefinition> posParams = SystemParameterCatalog.getDefinitionsByCategory(ParameterCategory.POS);
        assertThat(posParams).isNotEmpty();
        assertThat(posParams).allMatch(p -> p.category() == ParameterCategory.POS);

        List<SystemParameterCatalog.ParameterDefinition> invParams = SystemParameterCatalog.getDefinitionsByCategory(ParameterCategory.INVENTORY);
        assertThat(invParams).isNotEmpty();
        assertThat(invParams).allMatch(p -> p.category() == ParameterCategory.INVENTORY);
    }

    @Test
    @DisplayName("inventory.deduction_mode está catalogado como HIGH criticality y solo nivel TENANT")
    void verifyInventoryDeductionModeMetadata() {
        SystemParameterCatalog.ParameterDefinition def = SystemParameterCatalog.getDefinition(SystemParameter.INVENTORY_DEDUCTION_MODE.getKey()).orElseThrow();
        assertThat(def.criticality()).isEqualTo(ParameterCriticality.HIGH);
        assertThat(def.allowedScope()).isEqualTo(ParameterScope.TENANT);
        assertThat(def.type()).isEqualTo(ParameterType.ENUM);
        assertThat(def.options()).extracting(ParameterOptionDto::value)
            .contains("MANUAL_ISOLATED", "AUTOMATIC_PERMISSIVE", "AUTOMATIC_STRICT");
        assertThat(def.options()).extracting(ParameterOptionDto::label)
            .contains("Automático permisivo", "Automático estricto", "Aislado / Manual");
        assertThat(def.description()).contains("Kardex");
        assertThat(def.help().impact()).contains("cobrar ventas");
    }

    @Test
    @DisplayName("inventory.auto_sync_from_catalog está catalogado como BOOLEAN default true en ámbito BRANCH/TENANT")
    void verifyInventoryAutoSyncFromCatalogMetadata() {
        SystemParameterCatalog.ParameterDefinition def = SystemParameterCatalog
            .getDefinition(SystemParameter.INVENTORY_AUTO_SYNC_FROM_CATALOG.getKey())
            .orElseThrow();
        assertThat(def.category()).isEqualTo(ParameterCategory.INVENTORY);
        assertThat(def.type()).isEqualTo(ParameterType.BOOLEAN);
        assertThat(def.defaultValue()).isEqualTo("true");
        assertThat(def.allowedScope()).isEqualTo(ParameterScope.BRANCH);
        SystemParameterCatalog.validate(def, ParameterScope.TENANT, "false");
        SystemParameterCatalog.validate(def, ParameterScope.BRANCH, "true");
    }

    @Test
    @DisplayName("Validación rechaza valores vacíos o nulos")
    void validateRejectsEmptyValues() {
        SystemParameterCatalog.ParameterDefinition def = SystemParameterCatalog.getDefinition(SystemParameter.POS_DISPLAY_DISH_IMAGES.getKey()).orElseThrow();
        assertThatThrownBy(() -> SystemParameterCatalog.validate(def, ParameterScope.BRANCH, null))
            .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> SystemParameterCatalog.validate(def, ParameterScope.BRANCH, "   "))
            .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("Validación de tipos: BOOLEAN, INTEGER, DOUBLE, ENUM")
    void validateTypes() {
        SystemParameterCatalog.ParameterDefinition boolDef = SystemParameterCatalog.getDefinition(SystemParameter.POS_DISPLAY_DISH_IMAGES.getKey()).orElseThrow();
        SystemParameterCatalog.validate(boolDef, ParameterScope.BRANCH, "true");
        SystemParameterCatalog.validate(boolDef, ParameterScope.BRANCH, "false");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(boolDef, ParameterScope.BRANCH, "not_a_bool"))
            .isInstanceOf(ValidationException.class);

        SystemParameterCatalog.ParameterDefinition intDef = SystemParameterCatalog.getDefinition(SystemParameter.SECURITY_SESSION_INACTIVITY_TIMEOUT_MINUTES.getKey()).orElseThrow();
        SystemParameterCatalog.validate(intDef, ParameterScope.TENANT, "30");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(intDef, ParameterScope.TENANT, "abc"))
            .isInstanceOf(ValidationException.class);

        SystemParameterCatalog.ParameterDefinition doubleDef = SystemParameterCatalog.getDefinition(SystemParameter.FINANCE_MAX_PETTY_CASH_EXPENSE.getKey()).orElseThrow();
        SystemParameterCatalog.validate(doubleDef, ParameterScope.BRANCH, "250.50");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(doubleDef, ParameterScope.BRANCH, "invalid_num"))
            .isInstanceOf(ValidationException.class);

        SystemParameterCatalog.ParameterDefinition enumDef = SystemParameterCatalog.getDefinition(SystemParameter.INVENTORY_DEDUCTION_MODE.getKey()).orElseThrow();
        SystemParameterCatalog.validate(enumDef, ParameterScope.TENANT, "AUTOMATIC_STRICT");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(enumDef, ParameterScope.TENANT, "UNKNOWN_MODE"))
            .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("Validación de jerarquía de ámbito: BRANCH no puede sobreescribir parámetro exclusivo de TENANT")
    void validateScopeHierarchy() {
        SystemParameterCatalog.ParameterDefinition tenantOnlyDef = SystemParameterCatalog.getDefinition(SystemParameter.INVENTORY_DEDUCTION_MODE.getKey()).orElseThrow();
        assertThatThrownBy(() -> SystemParameterCatalog.validate(tenantOnlyDef, ParameterScope.BRANCH, "AUTOMATIC_STRICT"))
            .isInstanceOf(BusinessRuleException.class)
            .hasMessageContaining("no permite sobreescrituras a nivel de sucursal");
    }

    @Test
    @DisplayName("Validación y normalización de MULTI_ENUM para pos.enabled_order_modes y pos.enabled_payment_methods")
    void validateAndNormalizeMultiEnum() {
        SystemParameterCatalog.ParameterDefinition orderModesDef = SystemParameterCatalog
            .getDefinition(SystemParameter.POS_ENABLED_ORDER_MODES.getKey())
            .orElseThrow();
        assertThat(orderModesDef.type()).isEqualTo(ParameterType.MULTI_ENUM);
        assertThat(orderModesDef.options()).hasSize(4);
        assertThat(orderModesDef.options()).extracting(ParameterOptionDto::label)
            .containsExactly("En Sala / Mesa", "Para Llevar", "Encargo Programado", "Delivery");

        SystemParameterCatalog.ParameterDefinition paymentMethodsDef = SystemParameterCatalog
            .getDefinition(SystemParameter.POS_ENABLED_PAYMENT_METHODS.getKey())
            .orElseThrow();
        assertThat(paymentMethodsDef.type()).isEqualTo(ParameterType.MULTI_ENUM);
        assertThat(paymentMethodsDef.defaultValue()).isEqualTo("CASH,QR,CARD,TRANSFER");
        assertThat(paymentMethodsDef.allowedScope()).isEqualTo(ParameterScope.BRANCH);
        assertThat(paymentMethodsDef.options()).hasSize(4);

        SystemParameterCatalog.ParameterDefinition mixedEnabledDef = SystemParameterCatalog
            .getDefinition(SystemParameter.POS_MIXED_PAYMENT_ENABLED.getKey())
            .orElseThrow();
        assertThat(mixedEnabledDef.type()).isEqualTo(ParameterType.BOOLEAN);
        assertThat(mixedEnabledDef.defaultValue()).isEqualTo("true");
        assertThat(mixedEnabledDef.allowedScope()).isEqualTo(ParameterScope.BRANCH);

        SystemParameterCatalog.validate(paymentMethodsDef, ParameterScope.BRANCH, "CASH");
        SystemParameterCatalog.validate(paymentMethodsDef, ParameterScope.BRANCH, "CASH,QR");
        assertThat(SystemParameterCatalog.normalizeValue(paymentMethodsDef, " qr , cash , QR "))
            .isEqualTo("QR,CASH");

        assertThatThrownBy(() -> SystemParameterCatalog.validate(paymentMethodsDef, ParameterScope.BRANCH, " , , "))
            .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> SystemParameterCatalog.validate(paymentMethodsDef, ParameterScope.BRANCH, "CASH,CRYPTO"))
            .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("Parámetros de voz y audio para control de accesos (TASK-1003)")
    void validateGymAccessAudioParameters() {
        SystemParameterCatalog.ParameterDefinition modeDef = SystemParameterCatalog
            .getDefinition(SystemParameter.GYM_ACCESS_AUDIO_MODE.getKey())
            .orElseThrow();
        assertThat(modeDef.category()).isEqualTo(ParameterCategory.GYM);
        assertThat(modeDef.type()).isEqualTo(ParameterType.ENUM);
        assertThat(modeDef.defaultValue()).isEqualTo("BEEP_AND_SPEECH");
        assertThat(modeDef.allowedScope()).isEqualTo(ParameterScope.BRANCH);
        assertThat(modeDef.options()).extracting(ParameterOptionDto::value)
            .containsExactly("SILENT", "BEEP_ONLY", "SPEECH_ONLY", "BEEP_AND_SPEECH");
        SystemParameterCatalog.validate(modeDef, ParameterScope.BRANCH, "SPEECH_ONLY");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(modeDef, ParameterScope.BRANCH, "INVALID_AUDIO"))
            .isInstanceOf(ValidationException.class);

        SystemParameterCatalog.ParameterDefinition grantedTpl = SystemParameterCatalog
            .getDefinition(SystemParameter.GYM_ACCESS_SPEECH_GRANTED_TEMPLATE.getKey())
            .orElseThrow();
        assertThat(grantedTpl.category()).isEqualTo(ParameterCategory.GYM);
        assertThat(grantedTpl.type()).isEqualTo(ParameterType.STRING);
        assertThat(grantedTpl.defaultValue()).isEqualTo("Bienvenido {nombre}");
        assertThat(grantedTpl.allowedScope()).isEqualTo(ParameterScope.BRANCH);

        SystemParameterCatalog.ParameterDefinition graceTpl = SystemParameterCatalog
            .getDefinition(SystemParameter.GYM_ACCESS_SPEECH_GRACE_TEMPLATE.getKey())
            .orElseThrow();
        assertThat(graceTpl.type()).isEqualTo(ParameterType.STRING);
        assertThat(graceTpl.defaultValue()).isEqualTo("Bienvenido {nombre}, tu plan está en período de gracia");

        SystemParameterCatalog.ParameterDefinition deniedTpl = SystemParameterCatalog
            .getDefinition(SystemParameter.GYM_ACCESS_SPEECH_DENIED_TEMPLATE.getKey())
            .orElseThrow();
        assertThat(deniedTpl.type()).isEqualTo(ParameterType.STRING);
        assertThat(deniedTpl.defaultValue()).isEqualTo("Acceso denegado, pase por recepción");

        SystemParameterCatalog.ParameterDefinition receptionEnabled = SystemParameterCatalog
            .getDefinition(SystemParameter.GYM_ACCESS_RECEPTION_AUDIO_ENABLED.getKey())
            .orElseThrow();
        assertThat(receptionEnabled.category()).isEqualTo(ParameterCategory.GYM);
        assertThat(receptionEnabled.type()).isEqualTo(ParameterType.BOOLEAN);
        assertThat(receptionEnabled.defaultValue()).isEqualTo("false");
        assertThat(receptionEnabled.allowedScope()).isEqualTo(ParameterScope.BRANCH);
        SystemParameterCatalog.validate(receptionEnabled, ParameterScope.BRANCH, "true");
    }

    @Test
    @DisplayName("Parámetros de estrategia de lectura independiente en Kiosco (TASK-1004)")
    void validateGymKioskInputParameters() {
        SystemParameterCatalog.ParameterDefinition strategyDef = SystemParameterCatalog
            .getDefinition(SystemParameter.GYM_KIOSK_INPUT_STRATEGY.getKey())
            .orElseThrow();
        assertThat(strategyDef.category()).isEqualTo(ParameterCategory.GYM);
        assertThat(strategyDef.type()).isEqualTo(ParameterType.ENUM);
        assertThat(strategyDef.defaultValue()).isEqualTo("STANDARD_FOCUS");
        assertThat(strategyDef.allowedScope()).isEqualTo(ParameterScope.BRANCH);
        assertThat(strategyDef.options()).extracting(ParameterOptionDto::value)
            .containsExactly("STANDARD_FOCUS", "WEB_SERIAL", "LOCAL_BRIDGE_WS");
        SystemParameterCatalog.validate(strategyDef, ParameterScope.BRANCH, "LOCAL_BRIDGE_WS");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(strategyDef, ParameterScope.BRANCH, "UNKNOWN_STRATEGY"))
            .isInstanceOf(ValidationException.class);

        SystemParameterCatalog.ParameterDefinition wsUrlDef = SystemParameterCatalog
            .getDefinition(SystemParameter.GYM_KIOSK_BRIDGE_WS_URL.getKey())
            .orElseThrow();
        assertThat(wsUrlDef.category()).isEqualTo(ParameterCategory.GYM);
        assertThat(wsUrlDef.type()).isEqualTo(ParameterType.STRING);
        assertThat(wsUrlDef.defaultValue()).isEqualTo("ws://127.0.0.1:18765/ws");
        assertThat(wsUrlDef.allowedScope()).isEqualTo(ParameterScope.BRANCH);
    }

    @Test
    @DisplayName("Parámetros estandarizados de inventario: valuation_method, expired_lot_policy y default_expiry_alert_days >= 0")
    void validateStandardizedInventoryParameters() {
        SystemParameterCatalog.ParameterDefinition valuationDef = SystemParameterCatalog
            .getDefinition(SystemParameter.INVENTORY_VALUATION_METHOD.getKey())
            .orElseThrow();
        assertThat(valuationDef.category()).isEqualTo(ParameterCategory.INVENTORY);
        assertThat(valuationDef.type()).isEqualTo(ParameterType.ENUM);
        assertThat(valuationDef.defaultValue()).isEqualTo("WEIGHTED_AVERAGE");
        assertThat(valuationDef.allowedScope()).isEqualTo(ParameterScope.TENANT);
        assertThat(valuationDef.criticality()).isEqualTo(ParameterCriticality.HIGH);
        assertThat(valuationDef.options()).extracting(ParameterOptionDto::value)
            .containsExactly("WEIGHTED_AVERAGE", "LOT_ACTUAL_COST");
        SystemParameterCatalog.validate(valuationDef, ParameterScope.TENANT, "LOT_ACTUAL_COST");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(valuationDef, ParameterScope.BRANCH, "WEIGHTED_AVERAGE"))
            .isInstanceOf(BusinessRuleException.class);

        SystemParameterCatalog.ParameterDefinition expiredPolicyDef = SystemParameterCatalog
            .getDefinition(SystemParameter.INVENTORY_EXPIRED_LOT_POLICY.getKey())
            .orElseThrow();
        assertThat(expiredPolicyDef.category()).isEqualTo(ParameterCategory.INVENTORY);
        assertThat(expiredPolicyDef.type()).isEqualTo(ParameterType.ENUM);
        assertThat(expiredPolicyDef.defaultValue()).isEqualTo("BLOCK_AUTO_DISPATCH");
        assertThat(expiredPolicyDef.allowedScope()).isEqualTo(ParameterScope.BRANCH);
        assertThat(expiredPolicyDef.criticality()).isEqualTo(ParameterCriticality.HIGH);
        assertThat(expiredPolicyDef.options()).extracting(ParameterOptionDto::value)
            .containsExactly("BLOCK_AUTO_DISPATCH", "WARN_ONLY");
        SystemParameterCatalog.validate(expiredPolicyDef, ParameterScope.BRANCH, "WARN_ONLY");

        SystemParameterCatalog.ParameterDefinition alertDaysDef = SystemParameterCatalog
            .getDefinition(SystemParameter.INVENTORY_DEFAULT_EXPIRY_ALERT_DAYS.getKey())
            .orElseThrow();
        assertThat(alertDaysDef.category()).isEqualTo(ParameterCategory.INVENTORY);
        assertThat(alertDaysDef.type()).isEqualTo(ParameterType.INTEGER);
        assertThat(alertDaysDef.defaultValue()).isEqualTo("30");
        assertThat(alertDaysDef.allowedScope()).isEqualTo(ParameterScope.BRANCH);
        SystemParameterCatalog.validate(alertDaysDef, ParameterScope.BRANCH, "0");
        SystemParameterCatalog.validate(alertDaysDef, ParameterScope.BRANCH, "45");
        assertThatThrownBy(() -> SystemParameterCatalog.validate(alertDaysDef, ParameterScope.BRANCH, "-1"))
            .isInstanceOf(ValidationException.class)
            .hasMessageContaining("negativos");
    }
}
