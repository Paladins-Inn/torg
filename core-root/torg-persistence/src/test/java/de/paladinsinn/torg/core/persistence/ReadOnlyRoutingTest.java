/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * A read-only transaction takes its connection from the read-only pool at the first statement, every other transaction
 * from the primary pool, and a transaction without SQL takes none (ADR-049). The test needs no database: the two pools
 * are mocks.
 */
class ReadOnlyRoutingTest {
    private final DataSource primary = mock(DataSource.class);
    private final DataSource readOnly = mock(DataSource.class);
    private final LazyConnectionDataSourceProxy proxy = new LazyConnectionDataSourceProxy(primary);
    private final TransactionTemplate template;

    ReadOnlyRoutingTest() throws SQLException {
        when(primary.getConnection()).thenReturn(mock(Connection.class));
        when(readOnly.getConnection()).thenReturn(mock(Connection.class));
        // Without these defaults the proxy takes one connection of the primary pool at its first use to read them.
        proxy.setDefaultAutoCommit(true);
        proxy.setDefaultTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        proxy.setReadOnlyDataSource(readOnly);
        template = new TransactionTemplate(new DataSourceTransactionManager(proxy));
    }

    private void statement() {
        try {
            DataSourceUtils.getConnection(proxy).prepareStatement("select 1");
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void aReadOnlyTransactionUsesTheReadOnlyPool() throws SQLException {
        template.setReadOnly(true);
        template.executeWithoutResult(status -> statement());

        verify(readOnly).getConnection();
        verify(primary, never()).getConnection();
    }

    @Test
    void aReadWriteTransactionUsesThePrimaryPool() throws SQLException {
        template.setReadOnly(false);
        template.executeWithoutResult(status -> statement());

        verify(primary).getConnection();
        verify(readOnly, never()).getConnection();
    }

    @Test
    void aTransactionWithoutSqlTakesNoConnection() {
        template.setReadOnly(true);
        String result = template.execute(status -> "cached");
        assertThat(result).isEqualTo("cached");

        verifyNoInteractions(readOnly);
        verifyNoInteractions(primary);
    }
}
