package com.chalknboard.tenant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import org.junit.jupiter.api.Test;

class InstitutionTest {

    @Test
    void provisionCreatesActiveInstitutionWithNormalisedFields() {
        Institution institution = Institution.provision("  St Xavier's  ", "StXaviers", "admin@sx.edu");

        assertThat(institution.getId()).isNotNull();
        assertThat(institution.getName()).isEqualTo("St Xavier's");
        assertThat(institution.getSubdomain().value()).isEqualTo("stxaviers");
        assertThat(institution.getContactEmail()).isEqualTo("admin@sx.edu");
        assertThat(institution.getStatus()).isEqualTo(InstitutionStatus.ACTIVE);
        assertThat(institution.isActive()).isTrue();
        assertThat(institution.getCreatedAt()).isNotNull();
    }

    @Test
    void provisionGeneratesDistinctIds() {
        Institution a = Institution.provision("A", "alpha", null);
        Institution b = Institution.provision("B", "beta", null);

        assertThat(a.getId()).isNotEqualTo(b.getId());
    }

    @Test
    void provisionRejectsInvalidSubdomain() {
        assertThatThrownBy(() -> Institution.provision("A", "x", null))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_SUBDOMAIN"));
    }

    @Test
    void provisionRejectsMissingName() {
        assertThatThrownBy(() -> Institution.provision(null, "alpha", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void deactivateMakesInstitutionInactive() {
        Institution institution = Institution.provision("A", "alpha", null);

        institution.deactivate();

        assertThat(institution.getStatus()).isEqualTo(InstitutionStatus.INACTIVE);
        assertThat(institution.isActive()).isFalse();
    }
}
