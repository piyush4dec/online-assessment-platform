package com.chalknboard.testsupport;

import com.chalknboard.shared.domain.TenantContext;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;

/**
 * Binds a tenant for the whole test execution so service tests read naturally. Register once:
 *
 * <pre>
 * &#64;RegisterExtension
 * TenantScope tenantScope = new TenantScope(() -&gt; institution);
 * </pre>
 *
 * Cross-tenant cases rebind a nested scope via {@code TenantContext.runAs} (shadowing). Tests
 * asserting <em>unbound</em> behaviour must not use this — bind those calls explicitly instead.
 */
public class TenantScope implements InvocationInterceptor {

    private final Supplier<UUID> tenant;

    public TenantScope(Supplier<UUID> tenant) {
        this.tenant = tenant;
    }

    @Override
    public void interceptTestMethod(Invocation<Void> invocation,
                                    ReflectiveInvocationContext<Method> invocationContext,
                                    ExtensionContext extensionContext) throws Throwable {
        AtomicReference<Throwable> thrown = new AtomicReference<>();
        TenantContext.runAs(tenant.get(), () -> {
            try {
                invocation.proceed();
            } catch (Throwable t) {
                thrown.set(t);
            }
        });
        if (thrown.get() != null) {
            throw thrown.get();
        }
    }
}
