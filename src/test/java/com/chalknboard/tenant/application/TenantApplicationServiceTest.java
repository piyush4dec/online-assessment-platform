package com.chalknboard.tenant.application;

import com.chalknboard.tenant.application.internal.TenantApplicationService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.tenant.domain.Institution;
import com.chalknboard.tenant.domain.InstitutionRepository;
import com.chalknboard.tenant.domain.Subdomain;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TenantApplicationServiceTest {

    private InMemoryInstitutions repository;
    private TenantApplicationService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryInstitutions();
        service = new TenantApplicationService(repository);
    }

    @Test
    void createPersistsAndReturnsInstitution() {
        InstitutionResponse response = service.create(
                new CreateInstitutionCommand("St Xavier's", "StXaviers", "admin@sx.edu"));

        assertThat(response.subdomain()).isEqualTo("stxaviers");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void createRejectsDuplicateSubdomain() {
        service.create(new CreateInstitutionCommand("One", "shared", null));

        assertThatThrownBy(() -> service.create(new CreateInstitutionCommand("Two", "SHARED", null)))
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("SUBDOMAIN_TAKEN"));
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void createRejectsInvalidSubdomainWithoutPersisting() {
        assertThatThrownBy(() -> service.create(new CreateInstitutionCommand("Bad", "no good", null)))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(repository.count()).isZero();
    }

    @Test
    void resolveReturnsIdOfActiveInstitution() {
        Institution active = Institution.provision("A", "alpha", null);
        repository.save(active);

        Optional<UUID> resolved = service.resolveInstitutionId("alpha");

        assertThat(resolved).contains(active.getId());
    }

    @Test
    void resolveIgnoresInactiveInstitution() {
        Institution inactive = Institution.provision("B", "beta", null);
        inactive.deactivate();
        repository.save(inactive);

        assertThat(service.resolveInstitutionId("beta")).isEmpty();
    }

    @Test
    void resolveReturnsEmptyForUnknownSubdomain() {
        assertThat(service.resolveInstitutionId("ghost")).isEmpty();
    }

    @Test
    void resolveRejectsMalformedSubdomain() {
        assertThatThrownBy(() -> service.resolveInstitutionId("bad_name"))
                .isInstanceOf(BusinessRuleException.class);
    }

    /** In-memory fake of the outbound port — behaviour, not mock interactions, is under test. */
    static class InMemoryInstitutions implements InstitutionRepository {

        private final Map<UUID, Institution> byId = new HashMap<>();

        @Override
        public Optional<Institution> findBySubdomain(Subdomain subdomain) {
            return byId.values().stream()
                    .filter(i -> i.getSubdomain().equals(subdomain))
                    .findFirst();
        }

        @Override
        public Optional<Institution> findById(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Institution save(Institution institution) {
            byId.put(institution.getId(), institution);
            return institution;
        }

        int count() {
            return byId.size();
        }
    }
}
