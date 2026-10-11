package com.chalknboard.tenant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SubdomainTest {

    @ParameterizedTest
    @ValueSource(strings = {"ab", "stxaviers", "st-xaviers-2026", "a1"})
    void acceptsValidSubdomains(String value) {
        assertThat(new Subdomain(value).value()).isEqualTo(value);
    }

    @Test
    void ofNormalisesCaseAndWhitespace() {
        assertThat(Subdomain.of("  StXaviers ").value()).isEqualTo("stxaviers");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "has_underscore", "dot.name", "with space", ""})
    void rejectsInvalidCharactersOrLength(String value) {
        assertThatThrownBy(() -> new Subdomain(value))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_SUBDOMAIN"));
    }

    @Test
    void rejectsSubdomainLongerThan63Characters() {
        String tooLong = "a".repeat(64);

        assertThatThrownBy(() -> Subdomain.of(tooLong))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> Subdomain.of(null))
                .isInstanceOf(BusinessRuleException.class);
    }
}
