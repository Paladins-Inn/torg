/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.DirectFieldAccessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A read-only transaction runs on the read-only pool, a read-write transaction on the primary pool, and PostgreSQL
 * rejects a write in a read-only transaction (ADR-049). The test runs the transactions through JPA, as the use cases do.
 */
@SpringBootTest
@Import(ReadOnlyPoolTestConfiguration.class)
class DcisReadOnlyRoutingIT {
    private static final String APPLICATION = "select current_setting('application_name')";
    private static final String READ_ONLY = "show transaction_read_only";

    @Autowired
    private PlatformTransactionManager transactions;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private OperativePersistencePort operatives;
    @PersistenceContext
    private EntityManager entities;

    @DynamicPropertySource
    static void readOnlyPoolUrl(final DynamicPropertyRegistry registry) {
        registry.add("torg.datasource.read-only.url", ReadOnlyPoolTestConfiguration::readOnlyUrl);
    }

    private TransactionTemplate template(final boolean readOnly) {
        TransactionTemplate template = new TransactionTemplate(transactions);
        template.setReadOnly(readOnly);
        return template;
    }

    private String query(final boolean readOnly, final String sql) {
        return template(readOnly).execute(status -> (String) entities.createNativeQuery(sql).getSingleResult());
    }

    @Test
    void aReadOnlyTransactionRunsOnTheReadOnlyPool() {
        assertThat(query(true, APPLICATION)).isEqualTo(ReadOnlyPoolTestConfiguration.READ_ONLY_APPLICATION);
        assertThat(query(true, READ_ONLY)).isEqualTo("on");
    }

    @Test
    void aReadWriteTransactionRunsOnThePrimaryPool() {
        assertThat(query(false, APPLICATION)).isNotEqualTo(ReadOnlyPoolTestConfiguration.READ_ONLY_APPLICATION);
        assertThat(query(false, READ_ONLY)).isEqualTo("off");
    }

    @Test
    void postgresRejectsAWriteInAReadOnlyTransaction() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        assertThatThrownBy(() -> template(true).executeWithoutResult(status ->
                jdbc.execute("create table read_only_probe (id int)")))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("read-only transaction");
    }

    /**
     * A derived query method of a Spring Data repository has no transaction of its own. The read-only transaction of
     * the adapter class makes the read go to the read-only pool. The test counts the connections that the proxy takes
     * from the read-only pool.
     */
    @Test
    void anAdapterReadsOnTheReadOnlyPool() throws SQLException {
        LazyConnectionDataSourceProxy proxy = AopTestUtils.getUltimateTargetObject(dataSource);
        DataSource readOnlyPool = (DataSource) new DirectFieldAccessor(proxy).getPropertyValue("readOnlyDataSource");
        AtomicInteger connections = new AtomicInteger();
        proxy.setReadOnlyDataSource(new DelegatingDataSource(readOnlyPool) {
            @Override
            public Connection getConnection() throws SQLException {
                connections.incrementAndGet();
                return super.getConnection();
            }
        });
        try {
            operatives.findByOwner(UUID.randomUUID());
        } finally {
            proxy.setReadOnlyDataSource(readOnlyPool);
        }

        assertThat(connections).hasValueGreaterThan(0);
    }
}
