package com.restaurant.app.modules.compensation.internal.application;

import java.util.UUID;

/**
 * @param admin     administrador de la empresa
 * @param permitted tiene el permiso de ajustar disciplinas
 */
public record Actor(UUID userId, boolean admin, boolean permitted) {
}
