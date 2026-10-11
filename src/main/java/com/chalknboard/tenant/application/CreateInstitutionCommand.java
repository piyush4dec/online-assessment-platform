package com.chalknboard.tenant.application;

public record CreateInstitutionCommand(String name, String subdomain, String contactEmail) {
}
