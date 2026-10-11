package com.chalknboard.tenant.domain;

import com.chalknboard.shared.domain.BusinessRuleException;
import java.util.Locale;

/** Institution subdomain, e.g. {@code stxaviers}. Lowercase letters, digits and hyphens, 2–63 chars. */
public record Subdomain(String value) {

    public Subdomain {
        if (value == null || !value.matches("^[a-z0-9-]{2,63}$")) {
            throw new BusinessRuleException("INVALID_SUBDOMAIN");
        }
    }

    public static Subdomain of(String raw) {
        if (raw == null) {
            throw new BusinessRuleException("INVALID_SUBDOMAIN");
        }
        return new Subdomain(raw.toLowerCase(Locale.ROOT).trim());
    }
}
