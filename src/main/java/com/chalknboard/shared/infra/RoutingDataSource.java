package com.chalknboard.shared.infra;

import javax.sql.DataSource;
import java.util.Map;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Bulkhead at the connection pool: background jobs borrow from their own pool and can never
 * starve request threads, and read-only transactions borrow from the read pool. Routing:
 * background flag → BACKGROUND; current Spring transaction marked read-only → READ; everything
 * else (writes, Flyway, boot) → WRITE. Services and repositories are unaware — one DataSource
 * bean, one transaction manager.
 */
public class RoutingDataSource extends AbstractRoutingDataSource {

    public enum Pool {
        WRITE, READ, BACKGROUND
    }

    public RoutingDataSource(DataSource write, DataSource read, DataSource background) {
        setTargetDataSources(Map.of(
                Pool.WRITE, write,
                Pool.READ, read,
                Pool.BACKGROUND, background));
        setDefaultTargetDataSource(write);
    }

    @Override
    protected Object determineCurrentLookupKey() {
        if (BackgroundRoute.isBackground()) {
            return Pool.BACKGROUND;
        }
        if (TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            return Pool.READ;
        }
        return Pool.WRITE;
    }
}
