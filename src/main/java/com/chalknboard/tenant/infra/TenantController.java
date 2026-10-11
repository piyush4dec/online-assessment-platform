package com.chalknboard.tenant.infra;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.tenant.application.CreateInstitutionCommand;
import com.chalknboard.tenant.application.CreateInstitutionUseCase;
import com.chalknboard.tenant.application.InstitutionResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal, dev-seed only (HLD §4 — no UI in MVP1). Disabled unless
 * {@code chalknboard.dev-seed.enabled=true}; every call must present the seed token.
 */
@RestController
@RequestMapping("/api/v1/internal/institutions")
@ConditionalOnProperty(name = "chalknboard.dev-seed.enabled", havingValue = "true")
class TenantController {

    record CreateInstitutionRequest(
            @NotBlank String name,
            @NotBlank String subdomain,
            @Email String contactEmail) {
    }

    private final CreateInstitutionUseCase createInstitution;
    private final String seedToken;

    TenantController(CreateInstitutionUseCase createInstitution,
                     @Value("${chalknboard.dev-seed.token:}") String seedToken) {
        this.createInstitution = createInstitution;
        this.seedToken = seedToken;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    InstitutionResponse create(@RequestHeader("X-Seed-Token") String token,
                               @Valid @RequestBody CreateInstitutionRequest body) {
        if (!tokenMatches(token)) {
            throw new BusinessRuleException("UNAUTHENTICATED", "Invalid seed token");
        }
        return createInstitution.create(
                new CreateInstitutionCommand(body.name(), body.subdomain(), body.contactEmail()));
    }

    boolean tokenMatches(String presented) {
        if (seedToken == null || seedToken.isBlank() || presented == null) {
            return false;
        }
        return MessageDigest.isEqual(
                seedToken.getBytes(StandardCharsets.UTF_8), presented.getBytes(StandardCharsets.UTF_8));
    }
}
