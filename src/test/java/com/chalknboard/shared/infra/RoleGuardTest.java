package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.UserRole;
import java.util.UUID;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class RoleGuardTest {

    private final RoleGuard guard = new RoleGuard();

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void allowsCallerWithPermittedRole() {
        authenticateAs(UserRole.INSTITUTION_ADMIN);

        guard.check(requiresRole(UserRole.INSTITUTION_ADMIN));
    }

    @Test
    void deniesCallerWithDifferentRole() {
        authenticateAs(UserRole.CANDIDATE);

        assertThatThrownBy(() -> guard.check(requiresRole(UserRole.INSTITUTION_ADMIN)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("CANDIDATE");
    }

    @Test
    void deniesAnonymousCaller() {
        assertThatThrownBy(() -> guard.check(requiresRole(UserRole.CANDIDATE)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Authentication required");
    }

    @Test
    void multipleRolesAreAllAccepted() {
        authenticateAs(UserRole.SUPER_ADMIN);

        guard.check(requiresRole(UserRole.INSTITUTION_ADMIN, UserRole.SUPER_ADMIN));
    }

    @Test
    void allowedMatchesOnlyListedRoles() {
        var annotation = requiresRole(UserRole.CANDIDATE);

        assertThat(RoleGuard.allowed(annotation, UserRole.CANDIDATE)).isTrue();
        assertThat(RoleGuard.allowed(annotation, UserRole.INVIGILATOR)).isFalse();
    }

    @Test
    void classLevelAnnotationAppliesToEveryMethod() throws Exception {
        authenticateAs(UserRole.CANDIDATE);

        assertThatThrownBy(() -> guard.enforce(joinPointFor(AdminOnlyController.class, "list")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void methodLevelAnnotationOverridesClassLevel() throws Exception {
        authenticateAs(UserRole.CANDIDATE);

        guard.enforce(joinPointFor(AdminOnlyController.class, "candidateEndpoint"));
    }

    @Test
    void resolvesClassLevelRequirementWhenMethodHasNone() throws Exception {
        var requirement = RoleGuard.resolve(joinPointFor(AdminOnlyController.class, "list"));

        assertThat(requirement.value()).containsExactly(UserRole.INSTITUTION_ADMIN);
    }

    @RequiresRole(UserRole.INSTITUTION_ADMIN)
    static class AdminOnlyController {

        public void list() {
        }

        @RequiresRole(UserRole.CANDIDATE)
        public void candidateEndpoint() {
        }
    }

    private static JoinPoint joinPointFor(Class<?> type, String method) throws NoSuchMethodException {
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(type.getMethod(method));
        when(signature.getDeclaringType()).thenReturn(type);
        JoinPoint joinPoint = mock(JoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        return joinPoint;
    }

    private static void authenticateAs(UserRole role) {
        var principal = new AuthPrincipal(UUID.randomUUID(), role, UUID.randomUUID(), "j", null, null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null));
    }

    private static RequiresRole requiresRole(UserRole... roles) {
        return new RequiresRole() {
            @Override
            public UserRole[] value() {
                return roles.clone();
            }

            @Override
            public Class<? extends java.lang.annotation.Annotation> annotationType() {
                return RequiresRole.class;
            }
        };
    }
}
