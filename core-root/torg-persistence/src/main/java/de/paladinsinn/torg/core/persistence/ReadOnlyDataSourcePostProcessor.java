/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

import java.util.function.Supplier;

/**
 * Gives the lazy connection proxy of Spring Boot a read-only data source (ADR-049). The proxy takes a connection at
 * the first SQL statement of a transaction; for a read-only transaction it takes it from this pool, otherwise from the
 * primary pool. The pool copies the settings of the primary pool and changes the host name of its URL (see
 * {@link ReadOnlyUrls}). It runs after the post processor of Spring Boot that creates the proxy.
 */
@Slf4j
class ReadOnlyDataSourcePostProcessor implements BeanPostProcessor, Ordered, DisposableBean {
    static final String DATA_SOURCE_BEAN = "dataSource";

    private final ReadOnlyDataSourceProperties properties;
    private final Supplier<HikariDataSource> poolFactory;
    private HikariDataSource readOnlyPool;

    /**
     * @param properties  the settings of the read-only pool.
     * @param poolFactory creates the empty read-only pool; injected, so that a test can hand over its own pool.
     */
    ReadOnlyDataSourcePostProcessor(final ReadOnlyDataSourceProperties properties,
                                    final Supplier<HikariDataSource> poolFactory) {
        this.properties = properties;
        this.poolFactory = poolFactory;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {
        if (!DATA_SOURCE_BEAN.equals(beanName)) {
            return bean;
        }
        if (!(bean instanceof LazyConnectionDataSourceProxy proxy)
                || !(proxy.getTargetDataSource() instanceof HikariDataSource primary)) {
            log.warn("No read-only pool: the data source is no Hikari pool behind a lazy connection proxy. Set "
                    + "spring.datasource.connection-fetch=lazy. dataSource={}", bean.getClass().getName());
            return bean;
        }

        String primaryUrl = primary.getJdbcUrl();
        String url = properties.url() == null || properties.url().isBlank()
                ? ReadOnlyUrls.derive(primaryUrl, properties.target())
                : properties.url();
        if (url.equals(primaryUrl)) {
            log.info("No separate read-only pool: the URL of the read-only database equals the primary URL.");
            return bean;
        }

        readOnlyPool = createPool(primary, url);
        proxy.setReadOnlyDataSource(readOnlyPool);
        log.info("Read-only transactions use a separate pool. target={}, pool={}", properties.target(),
                readOnlyPool.getPoolName());
        return bean;
    }

    private HikariDataSource createPool(final HikariDataSource primary, final String url) {
        // No pool starts before the first connection is requested: an empty pool, configured by setters, stays lazy.
        HikariDataSource pool = poolFactory.get();
        primary.copyStateTo(pool);
        pool.setJdbcUrl(url);
        pool.setReadOnly(true);
        pool.setPoolName((primary.getPoolName() == null ? "HikariPool" : primary.getPoolName()) + "-ro");
        if (properties.maximumPoolSize() != null) {
            pool.setMaximumPoolSize(properties.maximumPoolSize());
        }
        if (properties.minimumIdle() != null) {
            pool.setMinimumIdle(properties.minimumIdle());
        }
        return pool;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void destroy() {
        if (readOnlyPool != null) {
            readOnlyPool.close();
        }
    }
}
