package com.restaurant.app.modules.catalog.internal;

import com.restaurant.app.core.lifecycle.api.ArchivedEntityDto;
import com.restaurant.app.core.lifecycle.api.LifecycleAction;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.LifecycleExecutionRequest;
import com.restaurant.app.core.lifecycle.api.LifecycleImpactDto;
import com.restaurant.app.core.lifecycle.api.LifecycleStatusUpdateRequest;
import com.restaurant.app.core.security.TenantContextHolder;
import com.restaurant.app.modules.catalog.api.BranchOverrideRequest;
import com.restaurant.app.modules.catalog.api.CategoryDto;
import com.restaurant.app.modules.catalog.api.CloneDishRequest;
import com.restaurant.app.modules.catalog.api.ComboDto;
import com.restaurant.app.modules.catalog.api.CreateCategoryRequest;
import com.restaurant.app.modules.catalog.api.CreateComboRequest;
import com.restaurant.app.modules.catalog.api.CreateDishRequest;
import com.restaurant.app.modules.catalog.api.CreateIngredientRequest;
import com.restaurant.app.modules.catalog.api.CreateModifierGroupRequest;
import com.restaurant.app.modules.catalog.api.DishDto;
import com.restaurant.app.modules.catalog.api.DishRecipeDto;
import com.restaurant.app.modules.catalog.api.DishRecipeItemRequest;
import com.restaurant.app.modules.catalog.api.IngredientDto;
import com.restaurant.app.modules.catalog.api.LinkIngredientInventoryRequest;
import com.restaurant.app.modules.catalog.api.ModifierGroupDto;
import com.restaurant.app.modules.catalog.api.NextDishCodeResponse;
import com.restaurant.app.modules.catalog.api.UpdateDishInventoryStrategyRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/catalog")
class CatalogController {

    private final CatalogServiceImpl catalogService;
    private final CatalogLifecycleService catalogLifecycleService;

    CatalogController(CatalogServiceImpl catalogService, CatalogLifecycleService catalogLifecycleService) {
        this.catalogService = catalogService;
        this.catalogLifecycleService = catalogLifecycleService;
    }

    // -------------------------------------------------------------------------
    // Categories
    // -------------------------------------------------------------------------

    @GetMapping("/categories")
    public ResponseEntity<List<CategoryDto>> getCategories() {
        return ResponseEntity.ok(catalogService.getCategories());
    }

    @PostMapping("/categories")
    public ResponseEntity<CategoryDto> createCategory(@Valid @RequestBody CreateCategoryRequest request) {
        CategoryDto created = catalogService.createCategory(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/categories/{categoryId}")
    public ResponseEntity<CategoryDto> updateCategory(
        @PathVariable UUID categoryId,
        @Valid @RequestBody CreateCategoryRequest request
    ) {
        return ResponseEntity.ok(catalogService.updateCategory(categoryId, request));
    }

    @GetMapping("/categories/{categoryId}/lifecycle-impact")
    public ResponseEntity<LifecycleImpactDto> getCategoryLifecycleImpact(
        @PathVariable UUID categoryId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogLifecycleService.evaluateImpact(tenantId, LifecycleEntityType.CATEGORY, categoryId, action));
    }

    @DeleteMapping("/categories/{categoryId}")
    @PreAuthorize("hasAnyAuthority('catalog:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Void> deleteCategory(
        @PathVariable UUID categoryId,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        catalogLifecycleService.executeDelete(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.CATEGORY,
            categoryId,
            request
        );
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/categories/{categoryId}/status")
    public ResponseEntity<Object> updateCategoryStatus(
        @PathVariable UUID categoryId,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(catalogLifecycleService.updateStatus(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.CATEGORY,
            categoryId,
            Boolean.TRUE.equals(request.isActive()),
            request.execution()
        ));
    }

    @PostMapping("/categories/{categoryId}/restore")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Object> restoreCategory(@PathVariable UUID categoryId) {
        return ResponseEntity.ok(catalogLifecycleService.restore(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.CATEGORY,
            categoryId
        ));
    }

    // -------------------------------------------------------------------------
    // Ingredients
    // -------------------------------------------------------------------------

    @GetMapping("/ingredients")
    public ResponseEntity<List<IngredientDto>> getIngredients() {
        return ResponseEntity.ok(catalogService.getIngredients());
    }

    @PostMapping("/ingredients")
    public ResponseEntity<IngredientDto> createIngredient(@Valid @RequestBody CreateIngredientRequest request) {
        IngredientDto created = catalogService.createIngredient(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/ingredients/{ingredientId}")
    public ResponseEntity<IngredientDto> updateIngredient(
        @PathVariable UUID ingredientId,
        @Valid @RequestBody CreateIngredientRequest request
    ) {
        return ResponseEntity.ok(catalogService.updateIngredient(ingredientId, request));
    }

    @GetMapping("/ingredients/{ingredientId}/lifecycle-impact")
    public ResponseEntity<LifecycleImpactDto> getIngredientLifecycleImpact(
        @PathVariable UUID ingredientId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogLifecycleService.evaluateImpact(tenantId, LifecycleEntityType.INGREDIENT, ingredientId, action));
    }

    @DeleteMapping("/ingredients/{ingredientId}")
    @PreAuthorize("hasAnyAuthority('catalog:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Void> deleteIngredient(
        @PathVariable UUID ingredientId,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        catalogLifecycleService.executeDelete(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.INGREDIENT,
            ingredientId,
            request
        );
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/ingredients/{ingredientId}/status")
    public ResponseEntity<Object> updateIngredientStatus(
        @PathVariable UUID ingredientId,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(catalogLifecycleService.updateStatus(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.INGREDIENT,
            ingredientId,
            Boolean.TRUE.equals(request.isActive()),
            request.execution()
        ));
    }

    @PostMapping("/ingredients/{ingredientId}/restore")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Object> restoreIngredient(@PathVariable UUID ingredientId) {
        return ResponseEntity.ok(catalogLifecycleService.restore(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.INGREDIENT,
            ingredientId
        ));
    }

    @PostMapping("/ingredients/{ingredientId}/link-inventory")
    @PreAuthorize("hasAuthority('catalog:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<IngredientDto> linkIngredientToInventory(
        @PathVariable UUID ingredientId,
        @Valid @RequestBody(required = false) LinkIngredientInventoryRequest request
    ) {
        return ResponseEntity.ok(catalogService.linkIngredientToInventory(ingredientId, request));
    }

    // -------------------------------------------------------------------------
    // Dishes
    // -------------------------------------------------------------------------

    @GetMapping("/dishes")
    public ResponseEntity<?> getDishes(
        @RequestParam(required = false) UUID branchId,
        @RequestParam(defaultValue = "false") boolean includeInactive,
        @RequestParam(defaultValue = "false") boolean activeMenuOnly
    ) {
        if (branchId != null) {
            UUID tenantId = TenantContextHolder.getTenantId();
            if (activeMenuOnly) {
                return ResponseEntity.ok(catalogService.getActiveMenuForBranch(tenantId, branchId));
            }
            return ResponseEntity.ok(catalogService.getCatalogDishesForBranch(tenantId, branchId, includeInactive));
        }
        return ResponseEntity.ok(catalogService.getDishes());
    }

    @PostMapping("/dishes")
    public ResponseEntity<DishDto> createDish(@Valid @RequestBody CreateDishRequest request) {
        DishDto created = catalogService.createDishForScopeDefault(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/dishes/next-code")
    public ResponseEntity<NextDishCodeResponse> suggestNextDishCode(@RequestParam UUID categoryId) {
        NextDishCodeResponse response = catalogService.suggestNextDishCode(categoryId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/dishes/{dishId}/lifecycle-impact")
    public ResponseEntity<LifecycleImpactDto> getDishLifecycleImpact(
        @PathVariable UUID dishId,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogLifecycleService.evaluateImpact(tenantId, LifecycleEntityType.DISH, dishId, action));
    }

    @GetMapping("/dishes/{dishId}")
    public ResponseEntity<DishDto> getDishById(@PathVariable UUID dishId) {
        return ResponseEntity.ok(catalogService.getDishById(dishId));
    }

    @DeleteMapping("/dishes/{dishId}")
    @PreAuthorize("hasAnyAuthority('catalog:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Void> deleteDish(
        @PathVariable UUID dishId,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        catalogLifecycleService.executeDelete(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.DISH,
            dishId,
            request
        );
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/dishes/{dishId}/status")
    public ResponseEntity<Object> updateDishStatus(
        @PathVariable UUID dishId,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(catalogLifecycleService.updateStatus(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.DISH,
            dishId,
            Boolean.TRUE.equals(request.isActive()),
            request.execution()
        ));
    }

    @PostMapping("/dishes/{dishId}/restore")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Object> restoreDish(@PathVariable UUID dishId) {
        return ResponseEntity.ok(catalogLifecycleService.restore(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.DISH,
            dishId
        ));
    }

    @PutMapping("/dishes/{dishId}")
    public ResponseEntity<DishDto> updateDish(
        @PathVariable UUID dishId,
        @Valid @RequestBody CreateDishRequest request
    ) {
        DishDto updated = catalogService.updateDish(dishId, request);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/dishes/{dishId}/inventory-strategy")
    @PreAuthorize("hasAuthority('catalog:write') or hasAnyRole('ADMIN_TENANT', 'SUPERADMIN')")
    public ResponseEntity<DishDto> updateDishInventoryStrategy(
        @PathVariable UUID dishId,
        @Valid @RequestBody UpdateDishInventoryStrategyRequest request
    ) {
        DishDto updated = catalogService.updateDishInventoryStrategy(dishId, request.inventoryStrategy());
        return ResponseEntity.ok(updated);
    }

    @PostMapping(value = "/dishes/{dishId}/image", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DishDto> uploadDishImage(
        @PathVariable UUID dishId,
        @RequestParam("file") org.springframework.web.multipart.MultipartFile file
    ) {
        DishDto updated = catalogService.uploadDishImage(dishId, file);
        return ResponseEntity.ok(updated);
    }

    // -------------------------------------------------------------------------
    // Recipes
    // -------------------------------------------------------------------------

    @GetMapping("/dishes/{dishId}/recipe")
    public ResponseEntity<DishRecipeDto> getDishRecipe(@PathVariable UUID dishId) {
        return ResponseEntity.ok(catalogService.getDishRecipe(dishId));
    }

    @PutMapping("/dishes/{dishId}/recipe")
    public ResponseEntity<DishRecipeDto> updateDishRecipe(
        @PathVariable UUID dishId,
        @RequestBody List<@Valid DishRecipeItemRequest> items
    ) {
        DishRecipeDto updated = catalogService.setDishRecipe(dishId, items);
        return ResponseEntity.ok(updated);
    }

    // -------------------------------------------------------------------------
    // Branch Overrides
    // -------------------------------------------------------------------------

    @PostMapping("/dishes/{dishId}/branch-override")
    public ResponseEntity<?> setBranchOverride(
        @PathVariable UUID dishId,
        @Valid @RequestBody BranchOverrideRequest request
    ) {
        return ResponseEntity.ok(catalogService.setBranchOverride(dishId, request));
    }

    // -------------------------------------------------------------------------
    // Dish Cloning
    // -------------------------------------------------------------------------

    @PostMapping("/dishes/{dishId}/clone")
    public ResponseEntity<DishDto> cloneDish(
        @PathVariable UUID dishId,
        @Valid @RequestBody CloneDishRequest request
    ) {
        DishDto cloned = catalogService.cloneDish(dishId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(cloned);
    }

    // -------------------------------------------------------------------------
    // Combos (Packs)
    // -------------------------------------------------------------------------

    @GetMapping("/combos")
    public ResponseEntity<List<ComboDto>> getCombos(
        @RequestParam(value = "branchId", required = false) UUID branchId,
        @RequestParam(value = "includeInactive", defaultValue = "false") boolean includeInactive
    ) {
        return ResponseEntity.ok(catalogService.getCombos(branchId, includeInactive));
    }

    @GetMapping("/combos/next-code")
    public ResponseEntity<NextDishCodeResponse> suggestNextComboCode(@RequestParam UUID categoryId) {
        return ResponseEntity.ok(catalogService.suggestNextComboCode(categoryId));
    }

    @PostMapping("/combos")
    public ResponseEntity<ComboDto> createCombo(@Valid @RequestBody CreateComboRequest request) {
        ComboDto created = catalogService.createCombo(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/combos/{id}")
    public ResponseEntity<ComboDto> getComboById(@PathVariable UUID id) {
        return catalogService.findComboById(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/combos/{id}")
    public ResponseEntity<ComboDto> updateCombo(
        @PathVariable UUID id,
        @Valid @RequestBody CreateComboRequest request
    ) {
        return ResponseEntity.ok(catalogService.updateCombo(id, request));
    }

    @GetMapping("/combos/{id}/lifecycle-impact")
    public ResponseEntity<LifecycleImpactDto> getComboLifecycleImpact(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogLifecycleService.evaluateImpact(tenantId, LifecycleEntityType.COMBO, id, action));
    }

    @DeleteMapping("/combos/{id}")
    @PreAuthorize("hasAnyAuthority('catalog:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Void> deleteCombo(
        @PathVariable UUID id,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        catalogLifecycleService.executeDelete(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.COMBO,
            id,
            request
        );
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/combos/{id}/status")
    public ResponseEntity<Object> updateComboStatus(
        @PathVariable UUID id,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(catalogLifecycleService.updateStatus(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.COMBO,
            id,
            Boolean.TRUE.equals(request.isActive()),
            request.execution()
        ));
    }

    @PostMapping("/combos/{id}/restore")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Object> restoreCombo(@PathVariable UUID id) {
        return ResponseEntity.ok(catalogLifecycleService.restore(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.COMBO,
            id
        ));
    }

    // -------------------------------------------------------------------------
    // Modifier Groups (TASK-210)
    // -------------------------------------------------------------------------

    @GetMapping("/modifier-groups")
    public ResponseEntity<List<ModifierGroupDto>> getModifierGroups() {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogService.getModifierGroups(tenantId));
    }

    @PostMapping("/modifier-groups")
    public ResponseEntity<ModifierGroupDto> createModifierGroup(@Valid @RequestBody CreateModifierGroupRequest request) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        ModifierGroupDto created = catalogService.createModifierGroup(tenantId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/modifier-groups/{id}")
    public ResponseEntity<ModifierGroupDto> updateModifierGroup(
        @PathVariable UUID id,
        @Valid @RequestBody CreateModifierGroupRequest request
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogService.updateModifierGroup(tenantId, id, request));
    }

    @GetMapping("/modifier-groups/{id}/lifecycle-impact")
    public ResponseEntity<LifecycleImpactDto> getModifierGroupLifecycleImpact(
        @PathVariable UUID id,
        @RequestParam(defaultValue = "DELETE") LifecycleAction action
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogLifecycleService.evaluateImpact(tenantId, LifecycleEntityType.MODIFIER_GROUP, id, action));
    }

    @DeleteMapping("/modifier-groups/{id}")
    @PreAuthorize("hasAnyAuthority('catalog:delete', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Void> deleteModifierGroup(
        @PathVariable UUID id,
        @RequestBody(required = false) LifecycleExecutionRequest request
    ) {
        catalogLifecycleService.executeDelete(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.MODIFIER_GROUP,
            id,
            request
        );
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/modifier-groups/{id}/status")
    public ResponseEntity<Object> updateModifierGroupStatus(
        @PathVariable UUID id,
        @Valid @RequestBody LifecycleStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(catalogLifecycleService.updateStatus(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.MODIFIER_GROUP,
            id,
            Boolean.TRUE.equals(request.isActive()),
            request.execution()
        ));
    }

    @PostMapping("/modifier-groups/{id}/restore")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<Object> restoreModifierGroup(@PathVariable UUID id) {
        return ResponseEntity.ok(catalogLifecycleService.restore(
            TenantContextHolder.getRequiredTenantId(),
            TenantContextHolder.getUserId(),
            TenantContextHolder.getUsername(),
            LifecycleEntityType.MODIFIER_GROUP,
            id
        ));
    }

    // -------------------------------------------------------------------------
    // Archived & Restore (TASK-1027 / ADR-0039)
    // -------------------------------------------------------------------------

    @GetMapping("/archived")
    @PreAuthorize("hasAnyAuthority('company:recycle_bin', 'ROLE_ADMIN_TENANT', 'ROLE_SUPERADMIN')")
    public ResponseEntity<List<ArchivedEntityDto>> listArchived(
        @RequestParam(required = false) LifecycleEntityType type,
        @RequestParam(required = false) String q
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        return ResponseEntity.ok(catalogLifecycleService.listArchived(tenantId, type, q));
    }

    @GetMapping("/dishes/{dishId}/modifier-groups")
    public ResponseEntity<List<ModifierGroupDto>> getModifierGroupsForDish(@PathVariable UUID dishId) {
        return ResponseEntity.ok(catalogService.getModifierGroupsForDish(dishId));
    }

    @PostMapping("/dishes/{dishId}/modifier-groups")
    public ResponseEntity<Void> assignModifierGroupsToDishPost(
        @PathVariable UUID dishId,
        @RequestBody List<UUID> groupIds
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        catalogService.assignModifierGroupsToDish(tenantId, dishId, groupIds);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/dishes/{dishId}/modifier-groups")
    public ResponseEntity<Void> assignModifierGroupsToDish(
        @PathVariable UUID dishId,
        @RequestBody List<UUID> groupIds
    ) {
        UUID tenantId = TenantContextHolder.getRequiredTenantId();
        catalogService.assignModifierGroupsToDish(tenantId, dishId, groupIds);
        return ResponseEntity.ok().build();
    }

    // -------------------------------------------------------------------------
    // Exception Handlers (RFC 7807 ProblemDetail)
    // -------------------------------------------------------------------------

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(NoSuchElementException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Resource Not Found");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<ProblemDetail> handleBadRequest(RuntimeException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Bad Request");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .reduce((a, b) -> a + "; " + b)
            .orElse("Error de validación en la solicitud");

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        problem.setTitle("Validation Failed");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }
}
