/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.DirectFieldAccessor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring Boot builds the lazy connection proxy, the module adds the read-only pool (ADR-049). No connection is made:
 * both pools are lazy.
 */
class TorgPersistenceAutoConfigurationTest {
    private static final String PRIMARY = "spring.datasource.url=jdbc:postgresql://dcis-rw.ns:5432/app?sslmode=require";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
                    TorgPersistenceAutoConfiguration.class))
            .withPropertyValues("spring.datasource.type=com.zaxxer.hikari.HikariDataSource");

    private static HikariDataSource readOnlyPool(final Object dataSource) {
        return (HikariDataSource) new DirectFieldAccessor(dataSource).getPropertyValue("readOnlyDataSource");
    }

    @Test
    void givesTheLazyProxyAReadOnlyPoolOfTheServiceR() {
        runner.withPropertyValues(PRIMARY, "spring.datasource.connection-fetch=lazy",
                "spring.datasource.hikari.maximum-pool-size=7").run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(LazyConnectionDataSourceProxy.class);
            HikariDataSource pool = readOnlyPool(context.getBean("dataSource"));
            assertThat(pool.getJdbcUrl()).isEqualTo("jdbc:postgresql://dcis-r.ns:5432/app?sslmode=require");
            assertThat(pool.getMaximumPoolSize()).isEqualTo(7);
            assertThat(pool.isReadOnly()).isTrue();
        });
    }

    @Test
    void readsTheTargetAndThePoolSizeFromTheProperties() {
        runner.withPropertyValues(PRIMARY, "spring.datasource.connection-fetch=lazy",
                "torg.datasource.read-only.target=replica", "torg.datasource.read-only.maximum-pool-size=3",
                "torg.datasource.read-only.minimum-idle=1").run(context -> {
            HikariDataSource pool = readOnlyPool(context.getBean("dataSource"));
            assertThat(pool.getJdbcUrl()).isEqualTo("jdbc:postgresql://dcis-ro.ns:5432/app?sslmode=require");
            assertThat(pool.getMaximumPoolSize()).isEqualTo(3);
            assertThat(pool.getMinimumIdle()).isEqualTo(1);
        });
    }

    @Test
    void takesAnExplicitUrl() {
        runner.withPropertyValues(PRIMARY, "spring.datasource.connection-fetch=lazy",
                "torg.datasource.read-only.url=jdbc:postgresql://replica:5432/app").run(context ->
                assertThat(readOnlyPool(context.getBean("dataSource")).getJdbcUrl())
                        .isEqualTo("jdbc:postgresql://replica:5432/app"));
    }

    @Test
    void closesTheReadOnlyPoolWithTheContext() {
        HikariDataSource[] pool = new HikariDataSource[1];
        runner.withPropertyValues(PRIMARY, "spring.datasource.connection-fetch=lazy")
                .run(context -> pool[0] = readOnlyPool(context.getBean("dataSource")));

        assertThat(pool[0].isClosed()).isTrue();
    }

    @Test
    void keepsTheSamePoolInLocalTestsWithoutAnRwHost() {
        runner.withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:55432/test",
                "spring.datasource.connection-fetch=lazy").run(context ->
                assertThat(readOnlyPool(context.getBean("dataSource"))).isNull());
    }

    @Test
    void doesNothingWhenDisabled() {
        runner.withPropertyValues(PRIMARY, "spring.datasource.connection-fetch=lazy",
                "torg.datasource.read-only.enabled=false").run(context -> {
            assertThat(context).doesNotHaveBean(ReadOnlyDataSourcePostProcessor.class);
            assertThat(readOnlyPool(context.getBean("dataSource"))).isNull();
        });
    }

    @Test
    void doesNothingWithoutTheLazyProxy() {
        runner.withPropertyValues(PRIMARY).run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(LazyConnectionDataSourceProxy.class);
            assertThat(context.getBean("dataSource")).isInstanceOf(HikariDataSource.class);
        });
    }
}
