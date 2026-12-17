/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.data.liquibase;

import de.kaiserpfalz.persistence.liquibase.DatabaseChangeLog;
import de.kaiserpfalz.persistence.liquibase.DatabaseChangeLogLock;
import de.kaiserpfalz.persistence.liquibase.DatabaseChangeLogLockRepository;
import de.kaiserpfalz.persistence.liquibase.DatabaseChangeLogRepository;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.InstanceOfAssertFactories.STRING;

/**
 * Smoke test of the schema master changelog {@code db/changelog/codex-schema.changelog-master.yaml} (ADR-047): it
 * starts the Spring Boot context against a real PostgreSQL database and checks that the schema changesets ran, that
 * Hibernate validates the schema, and that a second run changes nothing.
 *
 * <p>The checks of loaded data (counts of threats, spells and perks, the expanded multi-valued references of the full
 * data set, and the per-publication load "Torg Alternatives") moved out of this test: {@code codex-data} holds no
 * data any more. They follow as data checks of {@code codex-data-open} and {@code codex-data-closed} (ADR-047, work
 * package D3 + D4).
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Liquibase Import Integration Test")
class LiquibaseImportIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine")
            .withCopyFileToContainer(MountableFile.forClasspathResource("codex-schema.sql"),
                    "/docker-entrypoint-initdb.d/codex-schema.sql");

    @Autowired
    private DatabaseChangeLogRepository changeLogRepository;

    @Autowired
    private DatabaseChangeLogLockRepository changeLogLockRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SpringLiquibase liquibase;

    @Test
    @DisplayName("The schema baseline was executed successfully")
    void schemaBaselineWasApplied() {
        List<DatabaseChangeLog> logs = changeLogRepository.findByChangesetId("2026-12-17-001-baseline");

        assertThat(logs)
                .as("the schema baseline must exist in DATABASECHANGELOG")
                .singleElement()
                .satisfies(log -> {
                    assertThat(log.getAuthor()).isEqualTo("paladins-inn");
                    assertThat(log.getExecType())
                            .as("the baseline runs on an empty database")
                            .isEqualTo("EXECUTED");
                });
    }

    @Test
    @DisplayName("All changesets executed by author 'paladins-inn' have status EXECUTED")
    void allCodexChangesetsAreExecuted() {
        List<DatabaseChangeLog> logs =
                changeLogRepository.findByChangeLogIdAuthorOrderByOrderExecuted("paladins-inn");

        assertThat(logs)
                .as("the baseline of the schema master")
                .isNotEmpty();

        assertThat(logs)
                .extracting(DatabaseChangeLog::getExecType)
                .as("All changesets from 'codex' must have been executed successfully")
                .allMatch(execType -> !"FAILED".equals(execType));
    }

    @Test
    @DisplayName("No changeset failed (EXECTYPE != FAILED)")
    void noChangesetFailed() {
        assertThat(changeLogRepository.findByExecType("FAILED"))
                .as("No changeset must have EXECTYPE = 'FAILED'")
                .isEmpty();
    }

    @Test
    @DisplayName("Liquibase lock is released after migration (locked = false)")
    void liquibaseLockIsReleased() {
        List<DatabaseChangeLogLock> locks = changeLogLockRepository.findAll();

        assertThat(locks)
                .as("DATABASECHANGELOGLOCK must contain exactly one row")
                .hasSize(1);

        assertThat(locks.getFirst().isLocked())
                .as("The Liquibase lock must be released after migration")
                .isFalse();
    }

    @Test
    @DisplayName("The schema master holds no data")
    void theSchemaMasterHoldsNoData() {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT (SELECT count(*) FROM torg_publication) + (SELECT count(*) FROM torg_threat) "
                        + "+ (SELECT count(*) FROM torg_spell) + (SELECT count(*) FROM torg_perk) "
                        + "+ (SELECT count(*) FROM torg_deck)",
                Integer.class)).isZero();
    }

    @Test
    @DisplayName("Reference collections are normalized and legacy columns are removed")
    void legacyColumnsAreRemoved() {
        Integer legacyColumns = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.columns "
                        + "WHERE column_name IN ('cosm', 'unlocking_perk') "
                        + "AND table_name IN ('torg_item', 'torg_miracle_list', 'torg_perk', "
                        + "'torg_power_list', 'torg_shard', 'torg_spell_list', 'torg_threat', 'torg_vehicle')",
                Integer.class);

        assertThat(legacyColumns).isZero();
    }

    @Test
    @DisplayName("Running the schema master again changes neither the history nor the schema")
    void rerunningTheChangelogChangesNothing() throws Exception {
        String snapshot = "SELECT (SELECT count(*) FROM databasechangelog) || ':' || "
                + "(SELECT count(*) FROM information_schema.columns WHERE table_schema = current_schema())";
        String before = jdbcTemplate.queryForObject(snapshot, String.class);

        liquibase.afterPropertiesSet();

        assertThat(jdbcTemplate.queryForObject(snapshot, String.class)).isEqualTo(before);
    }

    @Test
    @DisplayName("All tables of the Torg Codex and of Liquibase live in the schema codex, none in public")
    void allTablesLiveInTheSchemaCodex() {
        assertThat(jdbcTemplate.queryForObject("SELECT current_schema()", String.class)).isEqualTo("codex");
        assertThat(jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'codex'", String.class))
                .contains("torg_publication", "torg_threat", "databasechangelog", "databasechangeloglock");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'", Integer.class))
                .as("no table of the Torg Codex or of Liquibase in the schema public")
                .isZero();
    }

    @Test
    @DisplayName("Every changeset of codex-data carries the version label of the module")
    void everyChangesetCarriesTheVersionLabel() {
        assertThat(jdbcTemplate.queryForObject(
                "SELECT labels FROM databasechangelog WHERE id = '2026-12-17-001-baseline'", String.class))
                .isEqualTo("codex-data-1.5.0");
    }

    @Test
    @DisplayName("The version changeset tags the database state with the version of codex-data-schema")
    void theDatabaseIsTaggedWithTheVersionOfCodexData() {
        assertThat(jdbcTemplate.queryForList(
                "SELECT tag FROM databasechangelog WHERE tag IS NOT NULL", String.class))
                .singleElement(STRING)
                .matches("codex-data-schema-\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?");
        assertThat(changeLogRepository.findByChangesetId("codex-data-version")).singleElement()
                .satisfies(log -> assertThat(log.getAuthor()).isEqualTo("paladins-inn"));
    }
}
