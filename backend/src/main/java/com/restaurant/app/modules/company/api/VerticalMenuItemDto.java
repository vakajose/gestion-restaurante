package com.restaurant.app.modules.company.api;

import java.util.List;
import java.util.Map;

public record VerticalMenuItemDto(
    String id,
    String label,
    String shortLabel,
    String icon,
    String route,
    Map<String, String> queryParams,
    String testId,
    Boolean exactRoute,
    Boolean defaultExpanded,
    Boolean visible,
    String requiredCapability,
    List<String> permissions,
    List<String> anyPermissions,
    List<String> roles,
    List<VerticalMenuChildDto> children,
    String programCode
) {
    public VerticalMenuItemDto(
        String id,
        String label,
        String shortLabel,
        String icon,
        String route,
        Map<String, String> queryParams,
        String testId,
        Boolean exactRoute,
        Boolean defaultExpanded,
        Boolean visible,
        String requiredCapability,
        List<String> permissions,
        List<String> anyPermissions,
        List<String> roles,
        List<VerticalMenuChildDto> children
    ) {
        this(
            id,
            label,
            shortLabel,
            icon,
            route,
            queryParams,
            testId,
            exactRoute,
            defaultExpanded,
            visible,
            requiredCapability,
            permissions,
            anyPermissions,
            roles,
            children,
            null
        );
    }

    public VerticalMenuItemDto {
        queryParams = queryParams != null ? Map.copyOf(queryParams) : Map.of();
        exactRoute = exactRoute != null ? exactRoute : Boolean.FALSE;
        defaultExpanded = defaultExpanded != null ? defaultExpanded : Boolean.FALSE;
        visible = visible != null ? visible : Boolean.TRUE;
        permissions = permissions != null ? List.copyOf(permissions) : List.of();
        anyPermissions = anyPermissions != null ? List.copyOf(anyPermissions) : List.of();
        roles = roles != null ? List.copyOf(roles) : List.of();
        children = children != null ? List.copyOf(children) : List.of();
    }
}
