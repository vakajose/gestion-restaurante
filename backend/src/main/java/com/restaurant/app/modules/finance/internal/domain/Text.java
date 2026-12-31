package com.restaurant.app.modules.finance.internal.domain;

import com.restaurant.app.core.common.exception.ValidationException;

final class Text {

    private Text() {}

    static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    static String require(String value, String message) {
        String text = trimToNull(value);
        if (text == null) {
            throw new ValidationException(message);
        }
        return text;
    }
}
