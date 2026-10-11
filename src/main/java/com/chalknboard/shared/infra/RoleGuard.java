package com.chalknboard.shared.infra;

import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.UserRole;
import java.util.Arrays;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * AOP guard enforcing {@link RequiresRole}. A method-level annotation takes precedence over a
 * class-level one, so a controller can set a default and override it per endpoint.
 */
@Aspect
@Component
public class RoleGuard {

    @Before("@within(com.chalknboard.shared.infra.RequiresRole) "
            + "|| @annotation(com.chalknboard.shared.infra.RequiresRole)")
    public void enforce(JoinPoint joinPoint) {
        check(resolve(joinPoint));
    }

    public void check(RequiresRole requiresRole) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new AccessDeniedException("Authentication required");
        }
        if (!allowed(requiresRole, principal.role())) {
            throw new AccessDeniedException("Role " + principal.role() + " is not permitted");
        }
    }

    static RequiresRole resolve(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        RequiresRole onMethod = signature.getMethod().getAnnotation(RequiresRole.class);
        if (onMethod != null) {
            return onMethod;
        }
        Class<?> declaringType = signature.getDeclaringType();
        return declaringType.getAnnotation(RequiresRole.class);
    }

    static boolean allowed(RequiresRole requiresRole, UserRole role) {
        return Arrays.asList(requiresRole.value()).contains(role);
    }
}
