package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.TenantContext;
import com.chalknboard.shared.domain.TokenVerifier;
import com.chalknboard.shared.domain.UserRole;
import jakarta.servlet.FilterChain;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    private final UUID institutionId = UUID.randomUUID();
    private final TokenVerifier verifier = mock(TokenVerifier.class);
    private final FilterChain chain = mock(FilterChain.class);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(verifier);

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void requestWithoutBearerPassesThroughAnonymously() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/v1/exams");

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        verify(chain).doFilter(any(), any());
        verify(verifier, never()).authenticate(anyString());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void anonymousEndpointsSkipVerificationEvenWithToken() throws Exception {
        var request = new MockHttpServletRequest("POST", "/api/v1/auth/refresh");
        request.addHeader("Authorization", "Bearer opaque-refresh-token");

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        verify(verifier, never()).authenticate(anyString());
        verify(chain).doFilter(any(), any());
    }

    @Test
    void validTokenSetsPrincipalInSecurityContext() throws Exception {
        var principal = new AuthPrincipal(UUID.randomUUID(), UserRole.INSTITUTION_ADMIN,
                institutionId, "jti-1", null, null);
        when(verifier.authenticate("good-token")).thenReturn(principal);
        var request = new MockHttpServletRequest("GET", "/api/v1/exams");
        request.addHeader("Authorization", "Bearer good-token");
        AuthPrincipal[] seen = new AuthPrincipal[1];
        FilterChain capturing = (req, res) ->
                seen[0] = (AuthPrincipal) SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        TenantContext.runAs(institutionId,
                () -> filter.doFilter(request, new MockHttpServletResponse(), capturing));

        assertThat(seen[0]).isEqualTo(principal);
    }

    @Test
    void grantsRoleAuthority() throws Exception {
        var principal = new AuthPrincipal(UUID.randomUUID(), UserRole.CANDIDATE,
                institutionId, "jti-2", UUID.randomUUID(), UUID.randomUUID());
        when(verifier.authenticate("candidate-token")).thenReturn(principal);
        var request = new MockHttpServletRequest("POST", "/api/v1/sessions/x/answers");
        request.addHeader("Authorization", "Bearer candidate-token");
        String[] authorities = new String[1];
        FilterChain capturing = (req, res) -> authorities[0] = SecurityContextHolder.getContext()
                .getAuthentication().getAuthorities().iterator().next().getAuthority();

        TenantContext.runAs(institutionId,
                () -> filter.doFilter(request, new MockHttpServletResponse(), capturing));

        assertThat(authorities[0]).isEqualTo("ROLE_CANDIDATE");
    }

    @Test
    void invalidTokenReturns401WithDomainCode() throws Exception {
        when(verifier.authenticate("bad")).thenThrow(new BusinessRuleException("TOKEN_EXPIRED", "expired"));
        var request = new MockHttpServletRequest("GET", "/api/v1/exams");
        request.addHeader("Authorization", "Bearer bad");
        var response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("\"code\":\"TOKEN_EXPIRED\"");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void tokenFromAnotherTenantReturns403() throws Exception {
        var foreign = new AuthPrincipal(UUID.randomUUID(), UserRole.INSTITUTION_ADMIN,
                UUID.randomUUID(), "jti-3", null, null);
        when(verifier.authenticate("foreign")).thenReturn(foreign);
        var request = new MockHttpServletRequest("GET", "/api/v1/exams");
        request.addHeader("Authorization", "Bearer foreign");
        var response = new MockHttpServletResponse();

        TenantContext.runAs(institutionId, () -> filter.doFilter(request, response, chain));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("CROSS_TENANT_ACCESS");
        verify(chain, never()).doFilter(any(), any());
    }
}
