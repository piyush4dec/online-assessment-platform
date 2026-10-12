package com.chalknboard.bootstrap;

import com.chalknboard.auth.domain.User;
import com.chalknboard.auth.domain.UserRepository;
import com.chalknboard.shared.domain.AppClock;
import com.chalknboard.shared.domain.Email;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.tenant.domain.Institution;
import com.chalknboard.tenant.domain.InstitutionRepository;
import com.chalknboard.tenant.domain.Subdomain;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Dev-only bootstrap (enabled via {@code chalknboard.dev-seed.enabled=true}, no production value).
 * Provisions a demo institution and institution-admin account on first boot so the frontend can be
 * exercised end-to-end without manual SQL. Idempotent: existing records are left untouched.
 */
@Component
@ConditionalOnProperty(name = "chalknboard.dev-seed.enabled", havingValue = "true")
public class DevSeedRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevSeedRunner.class);

    private final InstitutionRepository institutions;
    private final UserRepository users;
    private final AppClock clock;
    private final String institutionName;
    private final String subdomain;
    private final String contactEmail;
    private final String adminEmail;
    private final String adminPassword;

    public DevSeedRunner(InstitutionRepository institutions,
                         UserRepository users,
                         AppClock clock,
                         @Value("${chalknboard.dev-seed.institution-name}") String institutionName,
                         @Value("${chalknboard.dev-seed.subdomain}") String subdomain,
                         @Value("${chalknboard.dev-seed.contact-email}") String contactEmail,
                         @Value("${chalknboard.dev-seed.admin-email}") String adminEmail,
                         @Value("${chalknboard.dev-seed.admin-password}") String adminPassword) {
        this.institutions = institutions;
        this.users = users;
        this.clock = clock;
        this.institutionName = institutionName;
        this.subdomain = subdomain;
        this.contactEmail = contactEmail;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        Institution institution = institutions.findBySubdomain(Subdomain.of(subdomain))
                .orElseGet(() -> institutions.save(
                        Institution.provision(institutionName, subdomain, contactEmail)));
        if (users.findByEmailAndInstitution(Email.of(adminEmail), institution.getId()).isEmpty()) {
            users.save(User.register(institution.getId(), adminEmail, adminPassword,
                    UserRole.INSTITUTION_ADMIN, clock.now()));
        }
        log.info("Dev seed ready: subdomain '{}', admin '{}'", institution.getSubdomain().value(), adminEmail);
    }
}