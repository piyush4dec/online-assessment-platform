package com.chalknboard.tenant.application.internal;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.tenant.application.CreateInstitutionCommand;
import com.chalknboard.tenant.application.CreateInstitutionUseCase;
import com.chalknboard.tenant.application.InstitutionResponse;
import com.chalknboard.tenant.application.ResolveTenantUseCase;
import com.chalknboard.tenant.domain.Institution;
import com.chalknboard.tenant.domain.InstitutionRepository;
import com.chalknboard.tenant.domain.Subdomain;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TenantApplicationService implements CreateInstitutionUseCase, ResolveTenantUseCase {

    private final InstitutionRepository institutionRepository;

    public TenantApplicationService(InstitutionRepository institutionRepository) {
        this.institutionRepository = institutionRepository;
    }

    @Override
    public InstitutionResponse create(CreateInstitutionCommand command) {
        Subdomain subdomain = Subdomain.of(command.subdomain());
        if (institutionRepository.findBySubdomain(subdomain).isPresent()) {
            throw new BusinessRuleException("SUBDOMAIN_TAKEN", "Subdomain already in use: " + subdomain.value());
        }
        Institution saved = institutionRepository.save(
                Institution.provision(command.name(), command.subdomain(), command.contactEmail()));
        return InstitutionResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> resolveInstitutionId(String subdomain) {
        return institutionRepository.findBySubdomain(Subdomain.of(subdomain))
                .filter(Institution::isActive)
                .map(Institution::getId);
    }
}
