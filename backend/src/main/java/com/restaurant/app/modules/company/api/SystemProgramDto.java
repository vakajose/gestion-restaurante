package com.restaurant.app.modules.company.api;

import java.util.List;
import java.util.Map;

public record SystemProgramDto(
    String code,
    String parentCode,
    String routePath,
    Map<String, String> queryParams,
    String defaultLabel,
    String defaultShortLabel,
    String defaultIcon,
    String testId,
    boolean exactRoute,
    String module,
    int sortOrder,
    boolean active,
    List<String> permissions
) {
    public SystemProgramDto {
        queryParams = queryParams != null ? Map.copyOf(queryParams) : Map.of();
        permissions = permissions != null ? List.copyOf(permissions) : List.of();
    }
}
