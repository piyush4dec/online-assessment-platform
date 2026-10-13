package com.chalknboard.shared.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/** Email address value object. Stored, trimmed, and lowercased. Pure domain type — no framework coupling. */
public record Email(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public Email {
        if (value == null || !FORMAT.matcher(value.trim()).matches()) {
            throw new BusinessRuleException("INVALID_EMAIL_FORMAT");
        }
        value = value.trim().toLowerCase(Locale.ROOT);
    }

    public static Email of(String raw) {
        return new Email(raw);
    }
}
