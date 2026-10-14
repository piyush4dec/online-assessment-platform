package com.chalknboard.shared.infra;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.TenantContext;
import com.chalknboard.shared.domain.TenantResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resolves the institution from the Host subdomain ({@code stxaviers.chalknboard.com} → stxaviers)
 * and stores its id in {@link TenantContext} for the duration of the request. Bare hosts
 * (e.g. {@code localhost}) fall back to the {@code X-Tenant-Subdomain} header. Unknown tenants → 404.
 */
public class TenantFilter extends OncePerRequestFilter {

    static final String TENANT_HEADER = "X-Tenant-Subdomain";

    private final TenantResolver tenantResolver;
    private final String baseDomain;

    private static final Logger log = LoggerFactory.getLogger(TenantFilter.class);

    public TenantFilter(TenantResolver tenantResolver, String baseDomain) {
        this.tenantResolver = tenantResolver;
        this.baseDomain = baseDomain;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (RequestPaths.isInfrastructure(request.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }

        Optional<UUID> institutionId = resolve(request);
        if (institutionId.isEmpty()) {
            log.warn("Unknown tenant uri={}", request.getRequestURI());
            HttpErrors.write(response, 404, "TENANT_NOT_FOUND", "Unknown institution");
            return;
        }

        // Scoped binding covers the rest of the chain on this thread (filters, MVC,
        // services); it ends when runAs returns, so no explicit clear is needed or possible.
        MDC.put("tenantId", institutionId.get().toString());
        try {
            TenantContext.runAs(institutionId.get(), () -> chain.doFilter(request, response));
        } finally {
            MDC.remove("tenantId");
        }
    }

    Optional<UUID> resolve(HttpServletRequest request) {
        String subdomain = subdomainOf(request);
        if (subdomain == null || subdomain.isBlank()) {
            return Optional.empty();
        }
        try {
            return tenantResolver.resolveInstitutionId(subdomain);
        } catch (BusinessRuleException invalidSubdomain) {
            return Optional.empty();
        }
    }

    private String subdomainOf(HttpServletRequest request) {
        String host = request.getServerName();
        String suffix = "." + baseDomain;
        if (host != null && host.endsWith(suffix) && host.length() > suffix.length()) {
            String prefix = host.substring(0, host.length() - suffix.length());
            int dot = prefix.indexOf('.');
            return dot >= 0 ? prefix.substring(0, dot) : prefix;
        }
        return request.getHeader(TENANT_HEADER);
    }
}
