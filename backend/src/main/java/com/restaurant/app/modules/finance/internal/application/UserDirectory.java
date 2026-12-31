package com.restaurant.app.modules.finance.internal.application;

import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: personas y su PIN de supervisor. */
public interface UserDirectory {

    record Person(UUID id, String name) {}

    /** Nombre completo o, si falta, el usuario. */
    Optional<String> nameOf(UUID userId);

    Optional<Person> supervisorByPin(UUID tenantId, UUID branchId, String pin);

    /** Dueño del PIN solo si supervisa turnos. */
    Optional<Person> shiftSupervisorByPin(UUID tenantId, UUID branchId, String pin);
}
