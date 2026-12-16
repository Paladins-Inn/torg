/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.opendata;

import de.paladinsinn.torg.codex.data.opendata.FreeTierUseCases.Queries;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Data check of the real open data (ADR-047). It re-creates the purposes of the checks of the former
 * {@code LiquibaseImportIT} that apply to open data: the multi-valued references are normalised, the encoded prose
 * lists are repaired, every cosm assignment is found by the cosm filter, the open master is idempotent, and the
 * publication of Torg Alternatives is a public listing. Checks that need closed data stay in {@code torg-data-closed}.
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@Import(FreeTierUseCases.class)
@DisplayName("Open data import")
class OpenDataImportIT {

    private static final String ALTERNATIVE_HOME_RULES = "infiniverse-alternatives-home-rules";

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine")
            .withInitScript("codex-schema.sql");

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private SpringLiquibase liquibase;

    @Autowired
    private Queries queries;

    @Test
    @DisplayName("Reference collections are normalised and the legacy columns are gone")
    void multiValueReferencesAreNormalised() {
        assertThat(count("SELECT count(*) FROM torg_perk_cosms WHERE cosm LIKE '[%' OR cosm LIKE '%]'")).isZero();
        assertThat(count("SELECT count(*) FROM torg_miracle_list_unlocking_perks "
                + "WHERE perk_slug LIKE '[%' OR perk_slug LIKE '%]'")).isZero();
        assertThat(count("SELECT count(*) FROM information_schema.columns WHERE column_name IN ('cosm', "
                + "'unlocking_perk') AND table_name IN ('torg_item', 'torg_miracle_list', 'torg_perk', "
                + "'torg_power_list', 'torg_shard', 'torg_spell_list', 'torg_threat', 'torg_vehicle')")).isZero();
    }

    @Test
    @DisplayName("The previously encoded references of the open data are expanded")
    void theEncodedReferencesAreExpanded() {
        assertThat(List.of(multiValued("torg_perk_cosms", "perk_id"), multiValued("torg_miracle_list_cosms", "list_id"),
                multiValued("torg_power_list_cosms", "list_id"),
                multiValued("torg_miracle_list_unlocking_perks", "list_id"))).isEqualTo(List.of(12, 0, 0, 2));
    }

    @Test
    @DisplayName("Every cosm assignment of a perk is found by the cosm filter")
    void everyCosmAssignmentIsFoundByTheFilter() {
        List<Map<String, Object>> assignments = jdbc.queryForList("SELECT perk_id, cosm FROM torg_perk_cosms");

        assertThat(assignments).isNotEmpty();
        for (Map<String, Object> assignment : assignments) {
            assertThat(queries.catalog().get(EntityType.PERK).findByCosm((String) assignment.get("cosm")))
                    .as("perks of %s", assignment.get("cosm"))
                    .anySatisfy(perk -> assertThat(perk.id()).isEqualTo(assignment.get("perk_id")));
        }
    }

    @Test
    @DisplayName("Encoded prose lists are repaired and leave no list literals")
    void proseListsAreRepaired() {
        assertThat(count("SELECT (SELECT count(*) FROM torg_item WHERE additional_features LIKE '[%]') "
                + "+ (SELECT count(*) FROM torg_threat WHERE quote LIKE '[%]') "
                + "+ (SELECT count(*) FROM torg_spell_list WHERE notes LIKE '[%]')")).isZero();
    }

    @Test
    @DisplayName("Running the open master again changes neither the history nor the data")
    void rerunningTheOpenMasterChangesNothing() throws Exception {
        String snapshot = "SELECT (SELECT count(*) FROM databasechangelog) || ':' || "
                + "(SELECT count(*) FROM torg_perk_cosms) || ':' || "
                + "(SELECT count(*) FROM torg_miracle_list_unlocking_perks) || ':' || "
                + "(SELECT coalesce(md5(string_agg(coalesce(additional_features, ''), '|' ORDER BY id)), '') "
                + "FROM torg_item)";
        String before = jdbc.queryForObject(snapshot, String.class);

        liquibase.afterPropertiesSet();

        assertThat(jdbc.queryForObject(snapshot, String.class)).isEqualTo(before);
    }

    @Test
    @DisplayName("Torg Alternatives is a public listing with its tag")
    void theAlternativeHomeRulesPublicationIsAListing() {
        assertThat(jdbc.queryForList("SELECT p.name, p.primary_product_id, p.third_party, i.product_id "
                + "FROM torg_publication p JOIN torg_publication_product_ids i ON i.publication_id = p.id "
                + "WHERE p.codex_id = ?", ALTERNATIVE_HOME_RULES))
                .singleElement().satisfies(row -> {
                    assertThat(row.get("name")).isEqualTo("Torg Alternatives");
                    assertThat(((Number) row.get("primary_product_id")).longValue()).isEqualTo(547967L);
                    assertThat(((Number) row.get("product_id")).longValue()).isEqualTo(547967L);
                    assertThat(row.get("third_party")).isEqualTo("Talon Dunning");
                });
        assertThat(jdbc.queryForObject("SELECT parent.name FROM torg_tag t JOIN torg_tag parent "
                + "ON parent.id = t.parent_id WHERE t.name = 'Alternative Home Rules'", String.class))
                .isEqualTo("Homebrew");
    }

    @Test
    @DisplayName("The use cases list every publication, and the free tier is one of them")
    void theUseCasesListTheFreeTierPublication() {
        assertThat(queries.publications().findAll()).extracting(publication -> publication.codexId())
                .contains(OpenArea.FREE_TIER);
    }

    private int multiValued(final String table, final String owner) {
        return count("SELECT count(*) FROM (SELECT " + owner + " FROM " + table + " GROUP BY " + owner
                + " HAVING count(*) > 1) multi");
    }

    private int count(final String sql) {
        Integer result = jdbc.queryForObject(sql, Integer.class);
        return result == null ? 0 : result;
    }
}
