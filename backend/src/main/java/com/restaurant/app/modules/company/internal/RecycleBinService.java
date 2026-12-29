package com.restaurant.app.modules.company.internal;

import com.restaurant.app.core.common.exception.BusinessRuleException;
import com.restaurant.app.core.lifecycle.api.LifecycleEntityType;
import com.restaurant.app.core.lifecycle.api.RecycleBinContributor;
import com.restaurant.app.core.lifecycle.api.RecycleBinItemDto;
import com.restaurant.app.core.lifecycle.api.RecycleBinModule;
import com.restaurant.app.core.lifecycle.api.RecycleBinRestoreResponse;
import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class RecycleBinService {

    private final List<RecycleBinContributor> contributors;
    private final UserPublicApi userPublicApi;

    RecycleBinService(List<RecycleBinContributor> contributors, UserPublicApi userPublicApi) {
        this.contributors = contributors;
        this.userPublicApi = userPublicApi;
    }

    @Transactional(readOnly = true)
    List<RecycleBinItemDto> listItems(
        UUID tenantId,
        RecycleBinModule moduleFilter,
        LifecycleEntityType entityTypeFilter,
        String query
    ) {
        Map<UUID, String> userNameMap = buildUserDisplayNameMap(tenantId);

        return contributors.stream()
            .filter(c -> moduleFilter == null || c.module() == moduleFilter)
            .filter(c -> entityTypeFilter == null || c.supportedTypes().contains(entityTypeFilter))
            .flatMap(c -> c.listArchived(tenantId, entityTypeFilter, query).stream())
            .map(item -> item.withDeletedByName(resolveActorName(userNameMap, item.deletedBy())))
            .sorted(Comparator.comparing(RecycleBinItemDto::deletedAt, Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
    }

    @Transactional
    RecycleBinRestoreResponse restoreItem(
        UUID tenantId,
        UUID actorId,
        String actorUsername,
        LifecycleEntityType entityType,
        UUID entityId
    ) {
        RecycleBinContributor contributor = contributors.stream()
            .filter(c -> c.supportedTypes().contains(entityType))
            .findFirst()
            .orElseThrow(() -> new BusinessRuleException("Tipo de entidad no soportado en Papelera: " + entityType));

        contributor.restore(tenantId, actorId, actorUsername, entityType, entityId);
        return new RecycleBinRestoreResponse(
            entityType,
            entityId,
            true,
            "Registro restaurado en estado pausado. Revísalo antes de reactivarlo."
        );
    }

    private Map<UUID, String> buildUserDisplayNameMap(UUID tenantId) {
        Map<UUID, String> names = new HashMap<>();
        List<UserSummaryDto> users = userPublicApi.getUsersByTenant(tenantId);
        if (users == null) {
            return names;
        }
        for (UserSummaryDto user : users) {
            String displayName = (user.fullName() != null && !user.fullName().isBlank())
                ? user.fullName().trim()
                : user.username();
            if (user.id() != null && displayName != null) {
                names.put(user.id(), displayName);
            }
        }
        return names;
    }

    private String resolveActorName(Map<UUID, String> userNameMap, UUID deletedBy) {
        if (deletedBy == null) {
            return "Sistema";
        }
        return userNameMap.getOrDefault(deletedBy, "Usuario archivado");
    }
}
