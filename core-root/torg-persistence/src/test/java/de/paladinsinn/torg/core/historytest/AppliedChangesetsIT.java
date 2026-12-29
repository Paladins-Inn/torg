/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.historytest;

import de.paladinsinn.torg.core.persistence.changelog.AppliedChangeset;
import de.paladinsinn.torg.core.persistence.changelog.AppliedChangesets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The applied changesets (ADR-004) on PostgreSQL, from the table that Liquibase wrote in the schema of the application.
 * The application validates its entities at the start and starts without an entity for this table.
 */
@SpringBootTest(classes = ChangeLogTestApplication.class, properties = {
        "spring.datasource.hikari.schema=sample",
        "spring.jpa.properties.hibernate.default_schema=sample",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.open-in-view=false",
        "spring.liquibase.change-log=classpath:db/changelog/history-test/master.yaml",
        "spring.liquibase.default-schema=sample",
        "spring.liquibase.liquibase-schema=sample"
})
class AppliedChangesetsIT {
    @Autowired
    private AppliedChangesets changesets;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private TransactionTemplate transactions;

    @Test
    void theChangesetsOfLiquibaseAreReadWithTheLastOneFirst() {
        transactions.executeWithoutResult(status -> {
            jdbc.update("INSERT INTO databasechangelog (id, author, filename, dateexecuted, orderexecuted, exectype, "
                    + "labels, tag) VALUES ('syn-version', 'syn', 'syn-file', TIMESTAMP '2026-12-29 10:15:30', 9999, "
                    + "'EXECUTED', 'syn-1.0.0', 'syn-1.0.0')");
            status.setRollbackOnly();

            List<AppliedChangeset> found = changesets.findAll().orElseThrow();

            assertThat(found.getFirst()).isEqualTo(new AppliedChangeset(9999, Instant.parse("2026-12-29T10:15:30Z"),
                    "syn-version", "syn-1.0.0", "syn-1.0.0"));
            assertThat(found).hasSizeGreaterThan(1).extracting(AppliedChangeset::order)
                    .isSortedAccordingTo((left, right) -> Integer.compare(right, left));
        });
    }

    @Test
    void withoutTheTableNothingIsFoundAndTheTransactionStaysUsable() {
        transactions.executeWithoutResult(status -> {
            status.setRollbackOnly();
            jdbc.execute("ALTER TABLE databasechangelog RENAME TO databasechangelog_away");

            assertThat(changesets.findAll()).isEqualTo(Optional.empty());
            assertThat(jdbc.queryForObject("SELECT 1", Integer.class)).isOne();
        });
    }
}
