package com.restaurant.app.modules.inventory.internal.countercount.domain;

/** OPEN hasta confirmar el cierre; RETURNED cuando el supervisor pide corregirlo; SETTLED con el ajuste ya aplicado. */
public enum CounterCountStatus { OPEN, CONFIRMED, RETURNED, SETTLED }
