package com.restaurant.app.modules.company.api;

import java.util.List;
import java.util.Map;

public record VerticalMenuChildDto(
    String id,
    String label,
    String route,
    Map<String, String> queryParams,
    String testId,
    Boolean exactRoute,
    Boolean visible,
    String requiredCapability,
    List<String> permissions,
    List<String> anyPermissions,
    List<String> roles,
    String programCode
) {
    public VerticalMenuChildDto(
        String id,
        String label,
        String route,
        Map<String, String> queryParams,
        String testId,
        Boolean exactRoute,
        Boolean visible,
        String requiredCapability,
        List<String> permissions,
        List<String> anyPermissions,
        List<String> roles
    ) {
        this(id, label, route, queryParams, testId, exactRoute, visible, requiredCapability, permissions, anyPermissions, roles, null);
    }

    public VerticalMenuChildDto {
        queryParams = queryParams != null ? Map.copyOf(queryParams) : Map.of();
        exactRoute = exactRoute != null ? exactRoute : Boolean.FALSE;
        visible = visible != null ? visible : Boolean.TRUE;
        permissions = permissions != null ? List.copyOf(permissions) : List.of();
        anyPermissions = anyPermissions != null ? List.copyOf(anyPermissions) : List.of();
        roles = roles != null ? List.copyOf(roles) : List.of();
    }
}
