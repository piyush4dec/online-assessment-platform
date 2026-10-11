package com.chalknboard.tenant.application;

import com.chalknboard.tenant.domain.Institution;
import java.util.UUID;

public record InstitutionResponse(UUID id, String name, String subdomain, String contactEmail, String status) {

    public static InstitutionResponse from(Institution institution) {
        return new InstitutionResponse(
                institution.getId(),
                institution.getName(),
                institution.getSubdomain().value(),
                institution.getContactEmail(),
                institution.getStatus().name());
    }
}
