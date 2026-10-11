package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.TenantContext;
import com.chalknboard.shared.domain.TenantResolver;
import jakarta.servlet.FilterChain;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TenantFilterTest {

    private final UUID institutionId = UUID.randomUUID();
    private final TenantResolver resolver = mock(TenantResolver.class);
    private final FilterChain chain = mock(FilterChain.class);
    private final TenantFilter filter = new TenantFilter(resolver, "chalknboard.com");

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    void resolvesInstitutionFromSubdomainAndSetsContextDuringChain() throws Exception {
        when(resolver.resolveInstitutionId("stxaviers")).thenReturn(Optional.of(institutionId));
        var request = requestFor("stxaviers.chalknboard.com", "/api/v1/exams");
        var response = new MockHttpServletResponse();
        UUID[] seenInChain = new UUID[1];
        FilterChain capturing = (req, res) -> seenInChain[0] = TenantContext.get();

        filter.doFilter(request, response, capturing);

        assertThat(seenInChain[0]).isEqualTo(institutionId);
        assertThat(TenantContext.get()).as("context cleared after request").isNull();
    }

    @Test
    void unknownSubdomainReturns404AndStopsChain() throws Exception {
        when(resolver.resolveInstitutionId("ghost")).thenReturn(Optional.empty());
        var response = new MockHttpServletResponse();

        filter.doFilter(requestFor("ghost.chalknboard.com", "/api/v1/exams"), response, chain);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentAsString()).contains("TENANT_NOT_FOUND");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void invalidSubdomainIsTreatedAsUnknownTenant() throws Exception {
        when(resolver.resolveInstitutionId("BAD_NAME")).thenThrow(new BusinessRuleException("INVALID_SUBDOMAIN"));
        var response = new MockHttpServletResponse();

        filter.doFilter(requestFor("BAD_NAME.chalknboard.com", "/api/v1/exams"), response, chain);

        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void bareHostFallsBackToTenantHeader() throws Exception {
        when(resolver.resolveInstitutionId("stxaviers")).thenReturn(Optional.of(institutionId));
        var request = requestFor("localhost", "/api/v1/exams");
        request.addHeader("X-Tenant-Subdomain", "stxaviers");

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        verify(chain).doFilter(eq(request), any());
    }

    @Test
    void missingSubdomainReturns404() throws Exception {
        var response = new MockHttpServletResponse();

        filter.doFilter(requestFor("localhost", "/api/v1/exams"), response, chain);

        assertThat(response.getStatus()).isEqualTo(404);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void healthEndpointsBypassTenantResolution() throws Exception {
        var request = requestFor("localhost", "/api/v1/health");

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        verify(chain).doFilter(eq(request), any());
    }

    @Test
    void clearsContextEvenWhenChainThrows() throws Exception {
        when(resolver.resolveInstitutionId("stxaviers")).thenReturn(Optional.of(institutionId));
        FilterChain failing = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        try {
            filter.doFilter(requestFor("stxaviers.chalknboard.com", "/x"), new MockHttpServletResponse(), failing);
        } catch (IllegalStateException expected) {
            // expected
        }

        assertThat(TenantContext.get()).isNull();
    }

    private static MockHttpServletRequest requestFor(String host, String uri) {
        var request = new MockHttpServletRequest("GET", uri);
        request.setServerName(host);
        request.setRequestURI(uri);
        return request;
    }
}
