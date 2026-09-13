/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.data.liquibase;

import de.kaiserpfalz.liquibase.DatabaseChangeLog;
import de.kaiserpfalz.liquibase.DatabaseChangeLogLock;
import de.kaiserpfalz.liquibase.DatabaseChangeLogLockRepository;
import de.kaiserpfalz.liquibase.DatabaseChangeLogRepository;
import de.paladinsinn.torg.codex.data.repository.ThreatRepository;
import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import de.paladinsinn.torg.codex.data.repository.PerkRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test that starts the full Spring Boot context against a real
 * PostgreSQL database (via Testcontainers) and verifies that both Liquibase
 * changesets were applied successfully and that the CSV data was imported.
 *
 * <ul>
 *   <li>Changeset id:1 – schema creation ({@code torg-data-entity.yml})</li>
 *   <li>Changeset id:2 – CSV data load ({@code torg-data-load.yml})</li>
 * </ul>
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Liquibase Import Integration Test")
class LiquibaseImportIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    // -----------------------------------------------------------------------
    // Liquibase tracking repositories
    // -----------------------------------------------------------------------

    @Autowired
    private DatabaseChangeLogRepository changeLogRepository;

    @Autowired
    private DatabaseChangeLogLockRepository changeLogLockRepository;

    // -----------------------------------------------------------------------
    // Domain repositories used to verify data counts after import
    // -----------------------------------------------------------------------

    @Autowired
    private ThreatRepository threatRepository;

    @Autowired
    private SpellRepository spellRepository;

    @Autowired
    private PerkRepository perkRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // -----------------------------------------------------------------------
    // Tests: Liquibase metadata
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("Changeset 1 (schema) was executed successfully")
    void changeset1_schemaWasApplied() {
        List<DatabaseChangeLog> logs = changeLogRepository.findByChangesetId("1");

        assertThat(logs)
                .as("Changeset id:1 must exist in DATABASECHANGELOG")
                .isNotEmpty();

        assertThat(logs)
                .allSatisfy(log -> {
                    assertThat(log.getAuthor()).isEqualTo("codex");
                    assertThat(log.getExecType())
                            .as("Changeset 1 must have been executed, not skipped or failed")
                            .isIn("EXECUTED", "RERAN", "MARK_RAN");
                });
    }

    @Test
    @DisplayName("Changeset 2 (data load) was executed successfully")
    void changeset2_dataLoadWasApplied() {
        List<DatabaseChangeLog> logs = changeLogRepository.findByChangesetId("2");

        assertThat(logs)
                .as("Changeset id:2 must exist in DATABASECHANGELOG")
                .isNotEmpty();

        assertThat(logs)
                .allSatisfy(log -> {
                    assertThat(log.getAuthor()).isEqualTo("codex");
                    assertThat(log.getExecType())
                            .as("Changeset 2 must have been executed, not skipped or failed")
                            .isIn("EXECUTED", "RERAN", "MARK_RAN");
                });
    }

    @Test
    @DisplayName("All changesets executed by author 'codex' have status EXECUTED")
    void allCodexChangesetsAreExecuted() {
        List<DatabaseChangeLog> logs =
                changeLogRepository.findByChangeLogIdAuthorOrderByOrderExecuted("codex");

        assertThat(logs)
                .as("There must be at least 2 changesets from author 'codex'")
                .hasSizeGreaterThanOrEqualTo(2);

        assertThat(logs)
                .extracting(DatabaseChangeLog::getExecType)
                .as("All changesets from 'codex' must have been executed successfully")
                .allMatch(execType -> !"FAILED".equals(execType));
    }

    @Test
    @DisplayName("No changeset failed (EXECTYPE != FAILED)")
    void noChangesetFailed() {
        List<DatabaseChangeLog> failedLogs =
                changeLogRepository.findByExecType("FAILED");

        assertThat(failedLogs)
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

    // -----------------------------------------------------------------------
    // Tests: Data counts (smoke tests that CSV data was actually loaded)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("Threat data was imported (at least 100 threats expected)")
    void threats_dataWasImported() {
        long count = threatRepository.count();
        assertThat(count)
                .as("At least 100 threats must have been imported via CSV")
                .isGreaterThan(100L);
    }

    @Test
    @DisplayName("Spell data was imported (at least 50 spells expected)")
    void spells_dataWasImported() {
        long count = spellRepository.count();
        assertThat(count)
                .as("At least 50 spells must have been imported via CSV")
                .isGreaterThan(50L);
    }

    @Test
    @DisplayName("Perk data was imported (at least 100 perks expected)")
    void perks_dataWasImported() {
        long count = perkRepository.count();
        assertThat(count)
                .as("At least 100 perks must have been imported via CSV")
                .isGreaterThan(100L);
    }

    @Test
    @DisplayName("Reference collections are normalized and legacy columns are removed")
    void multiValueReferencesWereNormalized() {
        Integer encodedCosms = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_perk_cosms WHERE cosm LIKE '[%' OR cosm LIKE '%]'",
                Integer.class);
        Integer encodedPerks = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_miracle_list_unlocking_perks "
                        + "WHERE perk_slug LIKE '[%' OR perk_slug LIKE '%]'",
                Integer.class);
        Integer legacyColumns = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.columns "
                        + "WHERE column_name IN ('cosm', 'unlocking_perk') "
                        + "AND table_name IN ('torg_item', 'torg_miracle_list', 'torg_perk', "
                        + "'torg_power_list', 'torg_shard', 'torg_spell_list', 'torg_threat', 'torg_vehicle')",
                Integer.class);

        assertThat(encodedCosms).isZero();
        assertThat(encodedPerks).isZero();
        assertThat(legacyColumns).isZero();
        assertThat(perkRepository.findByCosm("core-earth")).isNotEmpty();
    }

    @Test
    @DisplayName("Encoded prose lists were repaired without leaving list literals")
    void proseListsWereRepaired() {
        Integer remaining = jdbcTemplate.queryForObject(
                "SELECT (SELECT count(*) FROM torg_item WHERE additional_features LIKE '[%]') "
                        + "+ (SELECT count(*) FROM torg_threat WHERE quote LIKE '[%]') "
                        + "+ (SELECT count(*) FROM torg_spell_list WHERE notes LIKE '[%]')",
                Integer.class);

        assertThat(remaining).isZero();
    }
}
