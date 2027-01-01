---
title: "Actividad de Estrategias de Deducción y Reversión de Inventario Kardex"
category: "behavior-flow"
module: "inventory"
tags: ["activity", "inventory", "kardex", "strategy-pattern", "bom", "modifiers", "buffer", "waste"]
last_updated: "2026-12-31"
status: "verified"
---

# Actividad de Estrategias de Deducción y Reversión de Inventario Kardex

Flujo de decisión ejecutado por `InventoryEventListener` y `KardexService` al procesar asíncronamente los eventos `OrderPaidEvent` (consumo de venta) y `OrderCancelledEvent` (reversión, vitrina de rescate `PreparedDishBuffer` o merma `WASTE_ADJUSTMENT`).

> [!NOTE]
> Este diagrama unifica la política al agotarse (`inventory.stockout_policy`, con el ajuste del producto por encima), el patrón Strategy por plato (`InventoryStrategyFactory`, `ADR-0015`) y el consumo de modificadores (`SALE_CONSUMPTION`). El descuento sale del mostrador (`ADR-0045`).

## Diagrama de Flujo de Decisión (Mermaid)

```mermaid
flowchart TD
    StartPaid(["Evento Asíncrono: OrderPaidEvent\n(@ApplicationModuleListener)"]) --> ResolvePolicy["Política general:\ninventory.stockout_policy\n(sucursal o empresa)"]

    ResolvePolicy --> LoopItems["Iterar OrderItemSummary en evento"]
    LoopItems --> LoadDish["Política del producto:\najuste propio ?? política general"]
    LoadDish --> Controls{"¿NOT_CONTROLLED?"}
    Controls -->|"Sí"| NextItem
    Controls -->|"No"| SwitchStrategy{"InventoryStrategyFactory\ngetStrategy(dish.inventoryStrategy)"}

    SwitchStrategy -->|"RECIPE_BOM_STRICT"| BomLogic["Resolver recipe para dishId\no cada componentDishIds[] (combos)\ny calcular neededQty = recipeQty * itemQty"]
    SwitchStrategy -->|"DISH_AS_INVENTORY_UNIT"| UnitLogic["Descontar 1 unidad por cantidad\nen branch_stock.dish_id directo\n(sin desglosar receta)"]
    SwitchStrategy -->|"COMMERCIAL_NO_INVENTORY"| ModCheck{"¿Tiene selectedModifiers\ncon ingredientId?"}

    BomLogic --> CheckStockIng{"Stock suficiente o\nallowNegative == true?"}
    UnitLogic --> CheckStockDish{"Stock suficiente o\nallowNegative == true?"}

    CheckStockIng -->|"No"| ThrowErr["Throw InsufficientStockException\n(Outbox registra fallo / reintento)"]
    CheckStockDish -->|"No"| ThrowErr

    CheckStockIng -->|"Sí"| ApplyIng["Actualizar branch_stock (ingredient_id)\n+ Kardex SALE_OUT\n(Log STOCK_DEFICIT_WARNING si negativo)"]
    CheckStockDish -->|"Sí"| ApplyDish["Actualizar branch_stock (dish_id)\n+ Kardex SALE_OUT"]

    ApplyIng --> ModCheck
    ApplyDish --> ModCheck

    ModCheck -->|"Sí"| DeductMod["KardexService.deductModifierStock:\nDescontar ingredientId de cada extra\n(Kardex SALE_CONSUMPTION)"]
    ModCheck -->|"No"| NextItem{"¿Más ítems?"}
    DeductMod --> NextItem

    NextItem -->|"Sí"| LoopItems
    NextItem -->|"No"| DonePaid(["Fin Deducción Venta"])

    %% Flujo de Cancelación
    StartCancel(["Evento Asíncrono: OrderCancelledEvent"]) --> WasPrepared{"¿wasPrepared == true?"}
    WasPrepared -->|"No"| Restitute["Restituir ingredientes de receta y modificadores\n(Kardex CANCELLATION_REVERSAL)"]
    WasPrepared -->|"Sí"| WastePolicy{"wastePolicyApplied ==\nSTRICT_WASTE?"}
    WastePolicy -->|"Sí"| RecordWaste["Registrar pérdida económica\n(Kardex WASTE_ADJUSTMENT)"]
    WastePolicy -->|"No (ALLOW_AUTO_BUFFER_REUSE)"| SaveBuffer["Insertar plato en prepared_dish_buffer\n(expira en 8 horas, isConsumed = false)"]
```

## Estrategias Activas en `modules.inventory`

| Estrategia / Modo | Alcance | Comportamiento Real en `KardexService` |
| :--- | :--- | :--- |
| **`NOT_CONTROLLED`** (`inventory.stockout_policy`) | Empresa, sucursal o producto | No descuenta nada; las existencias se corrigen con conteos. |
| **`RECIPE_BOM_STRICT`** (`InventoryStrategy`) | Por plato / componente | Lee `dish_recipes` vía `CatalogPublicApi.getRecipeForDish` para el `dishId` o cada `componentDishIds` (combos y menús del día) y descuenta insumos de `branch_stock`. |
| **`DISH_AS_INVENTORY_UNIT`** (`InventoryStrategy`) | Por plato | Descuenta unidades terminadas directamente en `branch_stock` usando `dish_id` (`V9` constraint `chk_branch_stock_target`), útil para bebidas embotelladas o postres comprados listos. |
| **`COMMERCIAL_NO_INVENTORY`** (`InventoryStrategy`) | Por plato | Omite validación y deducción de stock para servicios o artículos sin control de inventario (aun manteniendo el descuento si tuviera modificadores con insumo). |
| **Modificadores (`SALE_CONSUMPTION`)** | Por extra en orden | Si el modificador seleccionado define `ingredientId` y `quantityConsumed > 0`, descuenta del almacén con tipo `SALE_CONSUMPTION` (`V11`). |
| **`BLOCK` / `WARN_ALLOW`** | Producto → sucursal → empresa | `dish.allowNegativeStockOverride` gana. Con `BLOCK` y saldo insuficiente lanza `InsufficientStockException`; con `WARN_ALLOW` deja el saldo en negativo. Lo vencido lo gobierna `inventory.expired_lot_policy`. |

## Enlaces Relacionados

- [Flujo de Venta POS y Deducción](./sequence_pos_order_deduction.md)
- [Cancelación de Pedidos y Autorizaciones](./sequence_pos_order_cancellation_and_authorizations.md)
- [C4 Nivel 3: Backend Spring Modulith](../01-c4-system/c4_level3_backend_modulith.md)
- [ADR-0015: Menús Diarios e Inventario Flexible](../../../adr/0015_daily_menus_and_flexible_dish_inventory.md)
- [ADR-0019: Cancelaciones y Política de Merma](../../../adr/0019_order_cancellation_workflow_authorizations_and_waste_treatment.md)
