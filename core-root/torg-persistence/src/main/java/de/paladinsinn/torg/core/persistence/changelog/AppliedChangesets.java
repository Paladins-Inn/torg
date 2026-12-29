/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.persistence.changelog;

import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/**
 * Reads the table {@code databasechangelog} of Liquibase in a read-only transaction (ADR-004, ADR-049). The table lies in
 * the schema of the connection (ADR-047).
 */
public class AppliedChangesets {
    static final String EXISTS = "SELECT to_regclass('databasechangelog') IS NOT NULL";
    static final String SELECT = "SELECT orderexecuted, dateexecuted, id, labels, tag FROM databasechangelog "
            + "ORDER BY orderexecuted DESC, dateexecuted DESC, id";
    private final JdbcOperations jdbc;
    private final TransactionTemplate transaction;

    /**
     * @param jdbc         the access to the database of the application
     * @param transactions the transaction manager of the application
     */
    public AppliedChangesets(final JdbcOperations jdbc, final PlatformTransactionManager transactions) {
        this.jdbc = jdbc;
        transaction = new TransactionTemplate(transactions);
        transaction.setReadOnly(true);
    }

    /**
     * Reads all changesets, the last one first. Liquibase stores the time without a zone; the database updater runs in
     * UTC.
     *
     * @return the changesets; empty if the database has no table of Liquibase
     */
    public Optional<List<AppliedChangeset>> findAll() {
        // Asks for the table first: in PostgreSQL, a failed statement would break a surrounding transaction.
        return transaction.execute(status -> Boolean.TRUE.equals(jdbc.queryForObject(EXISTS, Boolean.class))
                ? Optional.of(jdbc.query(SELECT, (row, number) -> new AppliedChangeset(row.getInt("orderexecuted"),
                        row.getObject("dateexecuted", LocalDateTime.class).toInstant(ZoneOffset.UTC), row.getString("id"),
                        row.getString("labels"), row.getString("tag"))))
                : Optional.empty());
    }
}
