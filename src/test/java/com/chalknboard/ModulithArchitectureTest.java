package com.chalknboard;

import com.tngtech.archunit.core.domain.JavaClass;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Architectural guardrails: modules must form a DAG (no cycles) and may only touch other
 * modules' explicitly exposed packages. Fails the build on violations — answer each by either
 * fixing the design or declaring a named interface, never by weakening this test.
 *
 * <p>{@code bootstrap} is excluded from detection: the dev-seed composition root wires all
 * contexts by nature and is not a domain module. Note the predicate selects classes to
 * <em>exclude</em> — {@code resideInAPackage("..bootstrap..")} drops bootstrap, nothing else.
 */
class ModulithArchitectureTest {

    @Test
    void applicationModulesAreCycleFreeAndRespectApiBoundaries() {
        ApplicationModules
                .of(ChalknBoardApplication.class,
                        JavaClass.Predicates.resideInAPackage("com.chalknboard.bootstrap.."))
                .verify();
    }
}
