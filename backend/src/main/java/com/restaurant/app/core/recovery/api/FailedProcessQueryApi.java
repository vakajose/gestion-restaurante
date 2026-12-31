package com.restaurant.app.core.recovery.api;

import org.springframework.data.domain.Page;

import java.util.UUID;

public interface FailedProcessQueryApi {

    Page<FailedProcessDto> list(FailedProcessFilter filter, int page, int size);

    /** Reintenta ahora, sin reiniciar el contador de intentos. */
    FailedProcessDto retry(UUID id);
}
