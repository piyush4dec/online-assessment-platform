package com.chalknboard;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.auth.domain.JwtPort;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.infra.query.ExamQueryAdapter;
import com.chalknboard.session.application.SessionApplicationService;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Boots the full application context against real Postgres and Redis containers.
 *
 * <p>Its purpose is a guard against bean-wiring regressions — in particular the cross-context
 * circular dependency that used to require {@code @Lazy} (see HANDOFF.md §4). Any reintroduced cycle,
 * missing {@code @Bean}, or JPA mapping mismatch ({@code ddl-auto: validate} runs the Flyway schema)
 * makes this test fail at context refresh. Skipped automatically when Docker is unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ChalknBoardApplicationContextTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"));

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    @Autowired
    private ApplicationContext context;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws Exception {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);

        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));

        KeyPair keys = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        registry.add("chalknboard.jwt.private-key",
                () -> Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded()));
        registry.add("chalknboard.jwt.public-key",
                () -> Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()));
    }

    @Test
    void contextLoadsWithoutCircularDependencies() {
        assertThat(context.getBean(ExamQueryPort.class)).isInstanceOf(ExamQueryAdapter.class);
        assertThat(context.getBean(SessionApplicationService.class)).isNotNull();
        assertThat(context.getBean(JwtPort.class)).isNotNull();
    }
}
