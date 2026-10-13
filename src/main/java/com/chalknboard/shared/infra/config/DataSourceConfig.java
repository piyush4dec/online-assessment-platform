package com.chalknboard.shared.infra.config;

import com.chalknboard.shared.infra.RoutingDataSource;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Hikari bulkhead: three pools against one database behind a single routing DataSource bean
 * (so Boot's JPA/Flyway/transaction auto-configuration keeps working untouched).
 *
 * <ul>
 *   <li>{@code oap-write} — request-path writes and everything without a read-only transaction.</li>
 *   <li>{@code oap-read} — {@code @Transactional(readOnly = true)} service reads. Same primary
 *       DB today ({@code DB_READ_URL} defaults to {@code DB_URL}); point it at a replica later
 *       for real read scaling.</li>
 *   <li>{@code oap-bg} — schedulers and job handlers (flagged via {@code BackgroundRoute}).</li>
 * </ul>
 */
@Configuration
public class DataSourceConfig {

    @Bean(destroyMethod = "close")
    HikariDataSource writeDataSource(
            @Value("${DB_URL:jdbc:postgresql://localhost:5432/chalknboard}") String url,
            @Value("${DB_USERNAME:chalknboard}") String username,
            @Value("${DB_PASSWORD:chalknboard}") String password,
            @Value("${DB_POOL_WRITE_SIZE:3}") int maxPoolSize) {
        return pool("oap-write", url, username, password, maxPoolSize);
    }

    @Bean(destroyMethod = "close")
    HikariDataSource readDataSource(
            @Value("${DB_READ_URL:${DB_URL:jdbc:postgresql://localhost:5432/chalknboard}}") String url,
            @Value("${DB_USERNAME:chalknboard}") String username,
            @Value("${DB_PASSWORD:chalknboard}") String password,
            @Value("${DB_POOL_READ_SIZE:2}") int maxPoolSize) {
        return pool("oap-read", url, username, password, maxPoolSize);
    }

    @Bean(destroyMethod = "close")
    HikariDataSource backgroundDataSource(
            @Value("${DB_URL:jdbc:postgresql://localhost:5432/chalknboard}") String url,
            @Value("${DB_USERNAME:chalknboard}") String username,
            @Value("${DB_PASSWORD:chalknboard}") String password,
            @Value("${DB_POOL_BG_SIZE:2}") int maxPoolSize) {
        return pool("oap-bg", url, username, password, maxPoolSize);
    }

    @Bean
    @Primary
    DataSource dataSource(HikariDataSource writeDataSource, HikariDataSource readDataSource,
                          HikariDataSource backgroundDataSource) {
        RoutingDataSource routing = new RoutingDataSource(
                writeDataSource, readDataSource, backgroundDataSource);
        routing.afterPropertiesSet();
        return routing;
    }

    private static HikariDataSource pool(String name, String url, String username, String password,
                                         int maxPoolSize) {
        HikariConfig config = new HikariConfig();
        config.setPoolName(name);
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(maxPoolSize);
        config.setMinimumIdle(maxPoolSize);
        return new HikariDataSource(config);
    }
}
