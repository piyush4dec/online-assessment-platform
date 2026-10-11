package com.chalknboard.tenant.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.tenant.domain.Institution;
import com.chalknboard.tenant.domain.InstitutionStatus;
import com.chalknboard.tenant.domain.Subdomain;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InstitutionMapperTest {

    private static final Instant CREATED = Instant.parse("2026-10-11T09:00:00Z");

    @Test
    void toEntityFlattensSubdomainToItsValue() {
        Institution institution = Institution.provision("  St Xavier's  ", "StXaviers", "admin@sx.edu");

        InstitutionEntity entity = InstitutionMapper.toEntity(institution);

        assertThat(entity.getId()).isEqualTo(institution.getId());
        assertThat(entity.getSubdomain()).isEqualTo("stxaviers");
        assertThat(entity.getName()).isEqualTo("St Xavier's");
        assertThat(entity.getContactEmail()).isEqualTo("admin@sx.edu");
        assertThat(entity.getStatus()).isEqualTo(InstitutionStatus.ACTIVE);
        assertThat(entity.getCreatedAt()).isEqualTo(institution.getCreatedAt());
    }

    @Test
    void roundTripPreservesEveryField() {
        Institution original = Institution.provision("Alpha Academy", "alpha", "contact@alpha.edu");
        original.deactivate();

        Institution mapped = InstitutionMapper.toDomain(InstitutionMapper.toEntity(original));

        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getSubdomain()).isEqualTo(original.getSubdomain());
        assertThat(mapped.getName()).isEqualTo(original.getName());
        assertThat(mapped.getContactEmail()).isEqualTo(original.getContactEmail());
        assertThat(mapped.getStatus()).isEqualTo(InstitutionStatus.INACTIVE);
        assertThat(mapped.getCreatedAt()).isEqualTo(original.getCreatedAt());
    }

    @Test
    void toDomainRebuildsAggregateFromPersistedState() {
        UUID id = UUID.randomUUID();
        InstitutionEntity entity = new InstitutionEntity(
                id, "beta", "Beta College", null, InstitutionStatus.INACTIVE, CREATED);

        Institution institution = InstitutionMapper.toDomain(entity);

        assertThat(institution.getId()).isEqualTo(id);
        assertThat(institution.getSubdomain()).isEqualTo(new Subdomain("beta"));
        assertThat(institution.getName()).isEqualTo("Beta College");
        assertThat(institution.getContactEmail()).isNull();
        assertThat(institution.isActive()).isFalse();
        assertThat(institution.getCreatedAt()).isEqualTo(CREATED);
    }

    @Test
    void toDomainRejectsCorruptSubdomainRatherThanTrustingTheDatabase() {
        InstitutionEntity corrupt = new InstitutionEntity(
                UUID.randomUUID(), "UPPER CASE", "Bad", null, InstitutionStatus.ACTIVE, CREATED);

        assertThatThrownBy(() -> InstitutionMapper.toDomain(corrupt))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_SUBDOMAIN"));
    }
}
