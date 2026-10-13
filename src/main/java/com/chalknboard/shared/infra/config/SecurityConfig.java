package com.chalknboard.shared.infra.config;

import com.chalknboard.shared.domain.MetricsRecorder;
import com.chalknboard.shared.domain.TenantResolver;
import com.chalknboard.shared.domain.TokenVerifier;
import com.chalknboard.shared.infra.HttpErrors;
import com.chalknboard.shared.infra.JwtAuthenticationFilter;
import com.chalknboard.shared.infra.RateLimitFilter;
import com.chalknboard.shared.infra.RequestIdFilter;
import com.chalknboard.shared.infra.TenantFilter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Stateless API security. Request flow: RequestIdFilter (servlet level, before the security
 * chain) → TenantFilter → JwtAuthenticationFilter → RateLimitFilter, all placed before Spring's
 * authorization step. Security-chain filters are instantiated here (not @Component) so Spring
 * Boot does not also register them as servlet filters; RequestIdFilter instead gets one explicit
 * {@link FilterRegistrationBean} below (it must precede TenantFilter, which has no Security
 * order and therefore cannot be used as an addFilterBefore anchor).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_ENDPOINTS = {
            "/api/v1/health/**",
            "/actuator/health/**",
            "/actuator/prometheus",
            "/api/v1/internal/**",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/request-password-reset",
            "/api/v1/auth/reset-password",
            "/api/v1/sessions/verify",
            "/api/v1/sessions/start"
    };

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            TenantResolver tenantResolver,
                                            TokenVerifier tokenVerifier,
                                            StringRedisTemplate redis,
                                            MetricsRecorder metrics,
                                            @Value("${chalknboard.base-domain}") String baseDomain,
                                            @Value("${chalknboard.rate-limit.login-per-minute}") int login,
                                            @Value("${chalknboard.rate-limit.submit-per-minute}") int submit,
                                            @Value("${chalknboard.rate-limit.api-per-minute}") int api)
            throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .headers(h -> h.contentSecurityPolicy(csp ->
                    csp.policyDirectives("default-src 'self'; frame-ancestors 'none'")))
            .authorizeHttpRequests(a -> a
                    .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                    .anyRequest().authenticated())
            .exceptionHandling(e -> e
                    .authenticationEntryPoint((req, res, ex) ->
                            HttpErrors.write(res, 401, "UNAUTHENTICATED", "Authentication required"))
                    .accessDeniedHandler((req, res, ex) ->
                            HttpErrors.write(res, 403, "INSUFFICIENT_ROLE", "Access denied")))
            .addFilterBefore(new TenantFilter(tenantResolver, baseDomain),
                    UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new JwtAuthenticationFilter(tokenVerifier),
                    UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new RateLimitFilter(redis, new RateLimitFilter.Limits(login, submit, api), metrics),
                    UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    FilterRegistrationBean<RequestIdFilter> requestIdFilterRegistration() {
        var registration = new FilterRegistrationBean<>(new RequestIdFilter());
        // One step ahead of Spring Security's chain (order -100) so the trace id exists
        // even for requests the security chain rejects.
        registration.setOrder(-101);
        registration.addUrlPatterns("/*");
        return registration;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${chalknboard.cors.allowed-origins:http://localhost:3000}") List<String> origins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Tenant-Subdomain"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
