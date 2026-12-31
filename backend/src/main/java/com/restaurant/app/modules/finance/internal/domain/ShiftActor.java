package com.restaurant.app.modules.finance.internal.domain;

import java.util.UUID;

/** Quién actúa sobre el turno y si puede supervisar turnos ajenos. */
public record ShiftActor(UUID userId, boolean supervisor) {}
