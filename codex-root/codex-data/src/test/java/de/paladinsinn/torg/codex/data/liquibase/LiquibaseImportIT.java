/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.data.liquibase;

import de.kaiserpfalz.liquibase.DatabaseChangeLog;
import de.kaiserpfalz.liquibase.DatabaseChangeLogLock;
import de.kaiserpfalz.liquibase.DatabaseChangeLogLockRepository;
import de.kaiserpfalz.liquibase.DatabaseChangeLogRepository;
import de.paladinsinn.torg.codex.data.repository.PerkRepository;
import de.paladinsinn.torg.codex.data.repository.SpellRepository;
import de.paladinsinn.torg.codex.data.repository.ThreatRepository;
import liquibase.integration.spring.SpringLiquibase;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Integration test that starts the full Spring Boot context against a real
 * PostgreSQL database (via Testcontainers) and verifies that both Liquibase
 * changesets were applied successfully and that the CSV data was imported.
 *
 * <ul>
 *   <li>Changeset id:1 – schema creation ({@code torg-data-entity.yml})</li>
 *   <li>Changeset id:2 – CSV data load ({@code torg-data-load.yml})</li>
 * </ul>
 *
 * <p>Checks that need the separately delivered (proprietary, git-ignored) catalog data are skipped
 * when it is absent, so the test also runs against the public free-tier data set.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@DisplayName("Liquibase Import Integration Test")
class LiquibaseImportIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:19-alpine");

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

    @Autowired
    private SpringLiquibase liquibase;

    /** The proprietary data load; only present in fully checked-out local working copies. */
    private static final Path PROPRIETARY_LOAD = Path.of("src", "main", "resources", "db", "load", "torg-data-load.yaml");

    private static void assumeProprietaryData() {
        assumeTrue(Files.exists(PROPRIETARY_LOAD), "proprietary catalog data is not available");
    }

    private static final String ALTERNATIVE_HOME_RULES = "infiniverse-alternatives-home-rules";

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
        assumeProprietaryData();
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
        assumeProprietaryData();
        long count = threatRepository.count();
        assertThat(count)
                .as("At least 100 threats must have been imported via CSV")
                .isGreaterThan(100L);
    }

    @Test
    @DisplayName("Spell data was imported (at least 50 spells expected)")
    void spells_dataWasImported() {
        assumeProprietaryData();
        long count = spellRepository.count();
        assertThat(count)
                .as("At least 50 spells must have been imported via CSV")
                .isGreaterThan(50L);
    }

    @Test
    @DisplayName("Perk data was imported (at least 100 perks expected)")
    void perks_dataWasImported() {
        assumeProprietaryData();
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
    }

    @Test
    @DisplayName("Every cosm assignment is found by the cosm filter (SC-002)")
    void everyCosmAssignmentIsFoundByTheFilter() {
        for (Map<String, Object> assignment : jdbcTemplate.queryForList("SELECT perk_id, cosm FROM torg_perk_cosms")) {
            assertThat(perkRepository.findByCosm((String) assignment.get("cosm")))
                    .as("perks of %s", assignment.get("cosm"))
                    .anySatisfy(perk -> assertThat(perk.getId()).isEqualTo(assignment.get("perk_id")));
        }
    }

    @Test
    @DisplayName("The previously encoded references of the full data set are expanded (SC-001, SC-002, SC-009, SC-010)")
    void fullDataSetReferencesAreExpanded() {
        assumeProprietaryData();

        assertThat(multiValued("torg_perk_cosms", "perk_id"))
                .as("58 perks name several cosms")
                .isEqualTo(58);
        assertThat(multiValued("torg_miracle_list_cosms", "list_id")).isEqualTo(3);
        assertThat(multiValued("torg_power_list_cosms", "list_id")).isEqualTo(1);
        assertThat(multiValued("torg_miracle_list_unlocking_perks", "list_id")).isEqualTo(5);
        assertThat(jdbcTemplate.queryForList(
                "SELECT cosm FROM torg_perk_cosms WHERE perk_id = '959f00d3-1692-4d2f-8682-407dd5214b1a' ORDER BY cosm",
                String.class))
                .containsExactly("aysle", "core-earth", "cyberpapacy", "living-land", "nile-empire", "orrorsh");
        assertThat(perkRepository.findByCosm("core-earth")).isNotEmpty();
    }

    @Test
    @DisplayName("Running the full changelog again changes neither the history nor the data (FR-007, SC-012)")
    void rerunningTheChangelogChangesNothing() throws Exception {
        String snapshot = "SELECT (SELECT count(*) FROM databasechangelog) || ':' || "
                + "(SELECT count(*) FROM torg_perk_cosms) || ':' || "
                + "(SELECT count(*) FROM torg_miracle_list_unlocking_perks) || ':' || "
                + "(SELECT coalesce(md5(string_agg(coalesce(additional_features, ''), '|' ORDER BY id)), '') FROM torg_item)";
        String before = jdbcTemplate.queryForObject(snapshot, String.class);

        liquibase.afterPropertiesSet();

        assertThat(jdbcTemplate.queryForObject(snapshot, String.class)).isEqualTo(before);
    }

    private int multiValued(String table, String owner) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM (SELECT " + owner + " FROM " + table + " GROUP BY " + owner + " HAVING count(*) > 1) multi",
                Integer.class);
        return count == null ? 0 : count;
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

    // -----------------------------------------------------------------------
    // Tests: per-publication data load "Torg Alternatives" (ADR-037)
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("Changesets alternative-home-rules-001/-002 were executed and loaded the publication")
    void alternativeHomeRules_publicationWasLoaded() {
        assumeProprietaryData();

        for (String changeset : List.of("alternative-home-rules-001", "alternative-home-rules-002")) {
            assertThat(changeLogRepository.findByChangesetId(changeset))
                    .as(changeset)
                    .isNotEmpty()
                    .allSatisfy(log -> assertThat(log.getExecType()).isIn("EXECUTED", "RERAN", "MARK_RAN"));
        }
        assertThat(jdbcTemplate.queryForList(
                "SELECT p.name, p.primary_product_id, p.third_party, i.product_id FROM torg_publication p "
                        + "JOIN torg_publication_product_ids i ON i.publication_id = p.id WHERE p.codex_id = ?",
                ALTERNATIVE_HOME_RULES))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.get("name")).isEqualTo("Torg Alternatives");
                    assertThat(((Number) row.get("primary_product_id")).longValue()).isEqualTo(547967L);
                    assertThat(((Number) row.get("product_id")).longValue()).isEqualTo(547967L);
                    assertThat(row.get("third_party")).isEqualTo("Talon Dunning");
                });
    }

    @Test
    @DisplayName("Torg Alternatives perks, perk groups and threats are loaded with cosms and products")
    void alternativeHomeRules_entriesWereLoaded() {
        assumeProprietaryData();

        assertThat(countByProduct("torg_perk_products", "perk_id")).isEqualTo(ALTERNATIVE_HOME_RULES_PERKS);
        assertThat(countByProduct("torg_threat_products", "threat_id")).isEqualTo(10);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_perk_products pp WHERE pp.product = ? "
                        + "AND NOT EXISTS (SELECT 1 FROM torg_perk_cosms c WHERE c.perk_id = pp.perk_id)",
                Integer.class, ALTERNATIVE_HOME_RULES)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_threat_products tp WHERE tp.product = ? "
                        + "AND NOT EXISTS (SELECT 1 FROM torg_threat_cosms c WHERE c.threat_id = tp.threat_id)",
                Integer.class, ALTERNATIVE_HOME_RULES)).isZero();
        assertThat(jdbcTemplate.queryForList(
                "SELECT c.cosm FROM torg_perk_cosms c JOIN torg_perk p ON p.id = c.perk_id "
                        + "JOIN torg_perk_products pp ON pp.perk_id = p.id AND pp.product = ? "
                        + "WHERE p.name = 'Edeinos Tribe' ORDER BY c.cosm", String.class, ALTERNATIVE_HOME_RULES))
                .containsExactly("core-earth", "living-land");
        assertThat(jdbcTemplate.queryForList(
                "SELECT lower(g.name) FROM torg_perk_group g JOIN torg_perk_group_products gp ON gp.group_id = g.id "
                        + "WHERE gp.product = ?", String.class, ALTERNATIVE_HOME_RULES))
                .contains("general", "skill", "faction");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_perk p JOIN torg_perk_products pp ON pp.perk_id = p.id AND pp.product = ? "
                        + "WHERE NOT EXISTS (SELECT 1 FROM torg_perk_group g "
                        + "JOIN torg_perk_group_products gp ON gp.group_id = g.id AND gp.product = pp.product "
                        + "WHERE p.perk_group = lower(replace(g.name, ' ', '-')))",
                Integer.class, ALTERNATIVE_HOME_RULES))
                .as("every perk group of a Torg Alternatives perk is assigned to the publication")
                .isZero();
        assertThat(jdbcTemplate.queryForList(
                "SELECT s.skill FROM torg_threat t JOIN torg_threat_skills s ON s.threat_id = t.id "
                        + "JOIN torg_threat_products tp ON tp.threat_id = t.id AND tp.product = ? "
                        + "WHERE t.name = 'Core Earth Spartan'", String.class, ALTERNATIVE_HOME_RULES))
                .contains("DODGE", "FIRE_COMBAT");
    }

    @Test
    @DisplayName("Every new Torg Alternatives entry is tagged Homebrew > Alternative Home Rules")
    void alternativeHomeRules_entriesAreTagged() {
        assumeProprietaryData();

        assertThat(jdbcTemplate.queryForObject(
                "SELECT parent.name FROM torg_tag t JOIN torg_tag parent ON parent.id = t.parent_id "
                        + "WHERE t.name = 'Alternative Home Rules'", String.class)).isEqualTo("Homebrew");
        assertThat(untagged("torg_perk_products", "perk_id", "PERK")).isZero();
        assertThat(untagged("torg_threat_products", "threat_id", "THREAT")).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM torg_entry_tag e JOIN torg_tag t ON t.id = e.tag_id "
                        + "WHERE t.name = 'Alternative Home Rules' AND e.entry_area = 'PERK_GROUP'",
                Integer.class)).isEqualTo(3);
    }

    /** Number of Torg Alternatives perks: General, Faction and Cursed Perks plus Touch of Darkness. */
    private static final int ALTERNATIVE_HOME_RULES_PERKS = 40;

    private int countByProduct(String table, String owner) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT count(DISTINCT " + owner + ") FROM " + table + " WHERE product = ?",
                Integer.class, ALTERNATIVE_HOME_RULES);
        return count == null ? 0 : count;
    }

    private int untagged(String productTable, String owner, String area) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM " + productTable + " p WHERE p.product = ? AND NOT EXISTS ("
                        + "SELECT 1 FROM torg_entry_tag e JOIN torg_tag t ON t.id = e.tag_id "
                        + "WHERE e.entry_id = p." + owner + " AND e.entry_area = ? "
                        + "AND t.name = 'Alternative Home Rules')",
                Integer.class, ALTERNATIVE_HOME_RULES, area);
        return count == null ? 0 : count;
    }
}
