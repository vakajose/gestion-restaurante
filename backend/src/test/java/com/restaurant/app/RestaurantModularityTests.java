package com.restaurant.app;

import com.restaurant.app.core.common.exception.DomainException;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class RestaurantModularityTests {

    @Test
    void verifyModularity() {
        ApplicationModules modules = ApplicationModules.of(RestaurantApplication.class);
        modules.verify();
    }

    @Test
    void businessModulesShouldNotDependOnCoreRepositories() {
        JavaClasses productionClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.restaurant.app");

        ArchRule rule = noClasses()
            .that().resideInAnyPackage(
                "com.restaurant.app.modules.pos..",
                "com.restaurant.app.modules.catalog..",
                "com.restaurant.app.modules.inventory..",
                "com.restaurant.app.modules.finance..",
                "com.restaurant.app.modules.customers..",
                "com.restaurant.app.modules.subscriptions..",
                "com.restaurant.app.modules.coaches..",
                "com.restaurant.app.modules.analytics.."
            )
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.restaurant.app.core.common.repository.."
            )
            .orShould().dependOnClassesThat().haveFullyQualifiedName(
                "com.restaurant.app.core.security.AppUserRepository"
            )
            .because("Business modules must interact with core entities via public APIs (.api), never directly with core repositories");

        rule.check(productionClasses);
    }

    @Test
    void catalogShouldOnlyAccessInventoryViaCoreBridgePort() {
        JavaClasses productionClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.restaurant.app");

        ArchRule rule = noClasses()
            .that().resideInAPackage("com.restaurant.app.modules.catalog..")
            .should().dependOnClassesThat().resideInAPackage("com.restaurant.app.modules.inventory..")
            .because("Catalog must stay decoupled from Inventory and communicate strictly via core.inventory.api.InventoryBridgePort");

        rule.check(productionClasses);
    }

    @Test
    void inventoryShouldNotDependOnCatalogDirectly() {
        JavaClasses productionClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.restaurant.app");

        ArchRule rule = noClasses()
            .that().resideInAPackage("com.restaurant.app.modules.inventory..")
            .should().dependOnClassesThat().resideInAPackage("com.restaurant.app.modules.catalog..")
            .because("Inventory must stay agnostic and resolve catalog consumption strictly via core.inventory.api.ConsumptionResolverPort");

        rule.check(productionClasses);
    }

    @Test
    void posShouldNotDependOnInventoryDirectly() {
        JavaClasses productionClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.restaurant.app");

        ArchRule rule = noClasses()
            .that().resideInAPackage("com.restaurant.app.modules.pos..")
            .should().dependOnClassesThat().resideInAPackage("com.restaurant.app.modules.inventory..")
            .because("POS must stay decoupled from Inventory and communicate strictly via core.inventory.api.StockAvailabilityPort and domain events");

        rule.check(productionClasses);
    }

    /** El dominio lanza estas excepciones: HTTP se decide solo en GlobalExceptionHandler. */
    @Test
    void typedExceptionsShouldBePureJava() {
        JavaClasses productionClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.restaurant.app");

        classes()
            .that().areAssignableTo(DomainException.class)
            .or().resideInAPackage("com.restaurant.app.core.common.exception..")
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                "java..", "com.restaurant.app.core.common.exception..", "com.restaurant.app.core.entitlements.api.."
            )
            .because("El dominio no conoce Spring ni HTTP (architectural-governance §12)")
            .check(productionClasses);
    }

    /** Flujos hexagonales (architectural-governance §12): infrastructure → application → domain. */
    @Test
    void hexagonalFlowsShouldPointInwards() {
        JavaClasses productionClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.restaurant.app");

        for (String flow : List.of(
            "com.restaurant.app.core.recovery.internal",
            "com.restaurant.app.modules.finance.internal",
            "com.restaurant.app.modules.inventory.internal.orderstock",
            "com.restaurant.app.modules.inventory.internal.stockout",
            "com.restaurant.app.modules.inventory.internal.warehouse",
            "com.restaurant.app.modules.inventory.internal.countercount",
            "com.restaurant.app.modules.inventory.internal.extraction", "com.restaurant.app.modules.inventory.internal.replenishment",
            "com.restaurant.app.modules.compensation.internal",
            "com.restaurant.app.modules.subscriptions.internal.disciplines"
        )) {
            classes()
                .that().resideInAPackage(flow + ".domain..")
                .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", flow + ".domain..", "com.restaurant.app.core.common.exception.."
                )
                .because("El dominio es Java puro; solo usa las excepciones tipadas del proyecto")
                .check(productionClasses);

            noClasses()
                .that().resideInAPackage(flow + ".application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                    flow, flow + ".infrastructure..", "jakarta.persistence..", "org.hibernate..",
                    "org.springframework.data..", "org.springframework.jdbc..", "org.springframework.web..",
                    "org.springframework.http.."
                )
                .because("Los casos de uso llegan a la base de datos, HTTP y otros módulos por sus puertos")
                .check(productionClasses);
        }
    }
}
