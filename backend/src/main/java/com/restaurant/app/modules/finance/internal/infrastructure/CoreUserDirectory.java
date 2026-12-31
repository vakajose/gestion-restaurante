package com.restaurant.app.modules.finance.internal.infrastructure;

import com.restaurant.app.core.security.api.UserPublicApi;
import com.restaurant.app.core.security.api.UserSummaryDto;
import com.restaurant.app.modules.finance.internal.application.UserDirectory;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
class CoreUserDirectory implements UserDirectory {

    private final UserPublicApi users;

    CoreUserDirectory(UserPublicApi users) {
        this.users = users;
    }

    @Override
    public Optional<String> nameOf(UUID userId) {
        return users.findUserSummary(userId).map(CoreUserDirectory::displayName);
    }

    @Override
    public Optional<Person> supervisorByPin(UUID tenantId, UUID branchId, String pin) {
        return users.validateSupervisorPin(tenantId, branchId, pin)
            .map(supervisor -> new Person(supervisor.id(), displayName(supervisor)));
    }

    @Override
    public Optional<Person> shiftSupervisorByPin(UUID tenantId, UUID branchId, String pin) {
        return users.validateShiftSupervisorPin(tenantId, branchId, pin)
            .map(supervisor -> new Person(supervisor.id(), displayName(supervisor)));
    }

    private static String displayName(UserSummaryDto user) {
        return user.fullName() != null && !user.fullName().isBlank() ? user.fullName() : user.username();
    }
}
