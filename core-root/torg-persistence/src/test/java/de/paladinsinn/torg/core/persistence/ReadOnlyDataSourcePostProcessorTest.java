/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.Ordered;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

class ReadOnlyDataSourcePostProcessorTest {
    private static final String PRIMARY_URL = "jdbc:postgresql://dcis-rw.ns:5432/app?sslmode=require";

    private static ReadOnlyDataSourceProperties defaults() {
        return new ReadOnlyDataSourceProperties(true, ReadOnlyTarget.ANY, null, null, null);
    }

    private static ReadOnlyDataSourcePostProcessor processor(final ReadOnlyDataSourceProperties properties) {
        return new ReadOnlyDataSourcePostProcessor(properties, HikariDataSource::new);
    }

    private static HikariDataSource primary(final String url) {
        HikariDataSource primary = new HikariDataSource();
        primary.setJdbcUrl(url);
        primary.setUsername("app");
        primary.setPassword("secret");
        primary.setSchema("dcis");
        primary.setMaximumPoolSize(7);
        primary.setMinimumIdle(2);
        primary.setPoolName("primary");
        return primary;
    }

    private static HikariDataSource readOnlyPoolOf(final LazyConnectionDataSourceProxy proxy) {
        ArgumentCaptor<DataSource> captor = ArgumentCaptor.forClass(DataSource.class);
        verify(proxy).setReadOnlyDataSource(captor.capture());
        return (HikariDataSource) captor.getValue();
    }

    @Test
    void ignoresOtherBeans() {
        Object bean = new Object();
        assertThat(processor(defaults()).postProcessAfterInitialization(bean, "other"))
                .isSameAs(bean);
    }

    @Test
    void warnsAndKeepsADataSourceWithoutTheLazyProxy() {
        HikariDataSource plain = primary(PRIMARY_URL);
        assertThat(processor(defaults()).postProcessAfterInitialization(plain,
                ReadOnlyDataSourcePostProcessor.DATA_SOURCE_BEAN)).isSameAs(plain);
    }

    @Test
    void warnsAndKeepsAProxyOfANonHikariDataSource() {
        LazyConnectionDataSourceProxy proxy = spy(new LazyConnectionDataSourceProxy(mock(DataSource.class)));
        assertThat(processor(defaults()).postProcessAfterInitialization(proxy,
                ReadOnlyDataSourcePostProcessor.DATA_SOURCE_BEAN)).isSameAs(proxy);
        verify(proxy, never()).setReadOnlyDataSource(any());
    }

    @Test
    void createsAPoolWithTheSettingsOfThePrimaryAndTheDerivedUrl() {
        LazyConnectionDataSourceProxy proxy = spy(new LazyConnectionDataSourceProxy(primary(PRIMARY_URL)));
        var processor = processor(defaults());

        assertThat(processor.postProcessAfterInitialization(proxy, ReadOnlyDataSourcePostProcessor.DATA_SOURCE_BEAN))
                .isSameAs(proxy);

        HikariDataSource pool = readOnlyPoolOf(proxy);
        assertThat(pool.getJdbcUrl()).isEqualTo("jdbc:postgresql://dcis-r.ns:5432/app?sslmode=require");
        assertThat(pool.getUsername()).isEqualTo("app");
        assertThat(pool.getPassword()).isEqualTo("secret");
        assertThat(pool.getSchema()).isEqualTo("dcis");
        assertThat(pool.getMaximumPoolSize()).isEqualTo(7);
        assertThat(pool.getMinimumIdle()).isEqualTo(2);
        assertThat(pool.isReadOnly()).isTrue();
        assertThat(pool.getPoolName()).isEqualTo("primary-ro");
        assertThat(pool.isRunning()).isFalse();

        processor.destroy();
        assertThat(pool.isClosed()).isTrue();
    }

    @Test
    void usesTheReplicaServiceWhenConfigured() {
        LazyConnectionDataSourceProxy proxy = spy(new LazyConnectionDataSourceProxy(primary(PRIMARY_URL)));
        processor(new ReadOnlyDataSourceProperties(true, ReadOnlyTarget.REPLICA, "", null,
                null)).postProcessAfterInitialization(proxy, ReadOnlyDataSourcePostProcessor.DATA_SOURCE_BEAN);

        assertThat(readOnlyPoolOf(proxy).getJdbcUrl())
                .isEqualTo("jdbc:postgresql://dcis-ro.ns:5432/app?sslmode=require");
    }

    @Test
    void takesAnExplicitUrlAndPoolSizes() {
        LazyConnectionDataSourceProxy proxy = spy(new LazyConnectionDataSourceProxy(primary(PRIMARY_URL)));
        processor(new ReadOnlyDataSourceProperties(true, ReadOnlyTarget.ANY,
                "jdbc:postgresql://replica:5432/app", 3, 1))
                .postProcessAfterInitialization(proxy, ReadOnlyDataSourcePostProcessor.DATA_SOURCE_BEAN);

        HikariDataSource pool = readOnlyPoolOf(proxy);
        assertThat(pool.getJdbcUrl()).isEqualTo("jdbc:postgresql://replica:5432/app");
        assertThat(pool.getMaximumPoolSize()).isEqualTo(3);
        assertThat(pool.getMinimumIdle()).isEqualTo(1);
    }

    @Test
    void namesThePoolWithoutAPrimaryName() {
        HikariDataSource unnamed = primary(PRIMARY_URL);
        unnamed.setPoolName(null);
        LazyConnectionDataSourceProxy proxy = spy(new LazyConnectionDataSourceProxy(unnamed));
        processor(defaults())
                .postProcessAfterInitialization(proxy, ReadOnlyDataSourcePostProcessor.DATA_SOURCE_BEAN);

        assertThat(readOnlyPoolOf(proxy).getPoolName()).isEqualTo("HikariPool-ro");
    }

    @Test
    void createsNoPoolWhenTheUrlStaysTheSame() {
        LazyConnectionDataSourceProxy proxy = spy(
                new LazyConnectionDataSourceProxy(primary("jdbc:postgresql://localhost:5432/test")));
        var processor = processor(defaults());

        assertThat(processor.postProcessAfterInitialization(proxy, ReadOnlyDataSourcePostProcessor.DATA_SOURCE_BEAN))
                .isSameAs(proxy);

        verify(proxy, never()).setReadOnlyDataSource(any());
        processor.destroy();
    }

    @Test
    void runsAfterTheProcessorOfSpringBoot() {
        assertThat(processor(defaults()).getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    }
}
