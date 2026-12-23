/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import de.paladinsinn.torg.dcis.application.port.in.FactionCommand;
import de.paladinsinn.torg.dcis.application.port.in.FactionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.FactionQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.service.ActivityService;
import de.paladinsinn.torg.dcis.application.service.BriefingService;
import de.paladinsinn.torg.dcis.application.service.BulletinBoardService;
import de.paladinsinn.torg.dcis.application.service.DebriefService;
import de.paladinsinn.torg.dcis.application.service.FactionService;
import de.paladinsinn.torg.dcis.application.service.HistoryService;
import de.paladinsinn.torg.dcis.application.service.MissionService;
import de.paladinsinn.torg.dcis.application.service.NoteToOperativesService;
import de.paladinsinn.torg.dcis.application.service.OperativeService;
import de.paladinsinn.torg.dcis.application.service.ReportService;
import de.paladinsinn.torg.dcis.application.service.UserProfileService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.DirectFieldAccessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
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
import java.util.List;
import java.util.Set;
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
    @Autowired
    private FactionQuery factionQuery;
    @Autowired
    private FactionCommand factionCommand;
    @Autowired
    private ApplicationContext context;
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

    private int readOnlyConnectionsDuring(final Runnable action) {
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
            action.run();
        } finally {
            proxy.setReadOnlyDataSource(readOnlyPool);
        }
        return connections.get();
    }

    /**
     * A derived query method of a Spring Data repository has no transaction of its own. The read-only transaction of
     * the adapter class makes the read go to the read-only pool. The test counts the connections that the proxy takes
     * from the read-only pool.
     */
    @Test
    void anAdapterReadsOnTheReadOnlyPool() {
        assertThat(readOnlyConnectionsDuring(() -> operatives.findByOwner(UUID.randomUUID()))).isGreaterThan(0);
    }

    @Test
    void aQueryUseCaseReadsOnTheReadOnlyPool() {
        assertThat(readOnlyConnectionsDuring(() -> factionQuery.findById(UUID.randomUUID()))).isGreaterThan(0);
    }

    /**
     * A command loads the state that it changes in its own read-write transaction, so it never decides on the state of a
     * replica. Without the transaction of the use case, the adapter would read the faction in a read-only transaction.
     */
    @Test
    void aCommandUseCaseReadsOnThePrimaryPool() {
        OperativeCaller admin = new OperativeCaller("admin", Set.of("ADMIN"));

        int connections = readOnlyConnectionsDuring(() -> assertThatThrownBy(
                () -> factionCommand.delete(UUID.randomUUID(), admin)).isInstanceOf(FactionNotFoundException.class));

        assertThat(connections).isZero();
    }

    @Test
    void everyUseCaseClassRunsInTransactions() {
        assertThat(List.of(ActivityService.class, BriefingService.class, BulletinBoardService.class,
                DebriefService.class, FactionService.class, HistoryService.class, MissionService.class,
                NoteToOperativesService.class, OperativeService.class, ReportService.class, UserProfileService.class))
                .allSatisfy(type -> assertThat(AopUtils.isAopProxy(context.getBean(type))).isTrue());
    }
}
