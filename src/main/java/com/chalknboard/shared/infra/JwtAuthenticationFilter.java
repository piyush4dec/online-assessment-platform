package com.chalknboard.shared.infra;

import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.TenantContext;
import com.chalknboard.shared.domain.TokenVerifier;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Verifies the Bearer token via {@link TokenVerifier}, enforces that the token's tenant matches the
 * request tenant, and places the {@link AuthPrincipal} into the Spring Security context.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final TokenVerifier tokenVerifier;

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    public JwtAuthenticationFilter(TokenVerifier tokenVerifier) {
        this.tokenVerifier = tokenVerifier;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (RequestPaths.isAnonymous(request.getRequestURI()) || header == null || !header.startsWith(BEARER)) {
            chain.doFilter(request, response);
            return;
        }

        AuthPrincipal principal;
        try {
            principal = tokenVerifier.authenticate(header.substring(BEARER.length()).trim());
        } catch (BusinessRuleException ex) {
            log.debug("Bearer token rejected code={}", ex.code());
            HttpErrors.write(response, 401, ex.code(), Objects.toString(ex.getMessage(), ex.code()));
            return;
        }

        UUID requestTenant = TenantContext.get();
        if (requestTenant != null && !requestTenant.equals(principal.institutionId())) {
            log.warn("Cross-tenant token use role={}", principal.role());
            HttpErrors.write(response, 403, "CROSS_TENANT_ACCESS", "Token does not belong to this institution");
            return;
        }

        var authority = new SimpleGrantedAuthority("ROLE_" + principal.role().name());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of(authority)));
        chain.doFilter(request, response);
    }
}
