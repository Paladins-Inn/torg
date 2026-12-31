/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.liquibase;

import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Applies the schema master to an empty schema {@code dcis} and checks the final schema of the operatives (ADR-041,
 * ADR-043) that the schema baseline {@code 2026-12-17-001-baseline} creates (ADR-047): the columns with their defaults
 * and {@code NOT NULL} constraints, the unique constraints, the indexes, and the cascading personnel file. A second
 * run applies nothing. The table of the factions enforces the slug rule and holds no data.
 */
@Testcontainers
class DcisMigrationIT {
    private static final String CHANGELOG = "db/changelog/dcis-schema.changelog-master.yaml";
    /** The changesets up to the user profiles, before the ownership by user profile (2026-12-21-010-expand). */
    private static final int BEFORE_PROFILE_OWNERSHIP = 9;
    /** The schema of the test of the migration of the data before the ownership by user profile. */
    private static final String LEGACY = "dcis_legacy";
    /** The synthetic user profile that owns the operatives and commands the briefings and reports of the tests. */
    private static final UUID PLAYER = UUID.fromString("90000000-0000-4000-8000-0000000000aa");

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theBaselineCreatesTheFinalSchemaAndASecondRunAppliesNothing() throws Exception {
        try (Connection connection = connect()) {
            // The database updater creates the schema in the cluster (ADR-047); the test creates it itself.
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            migrate();
            int applied = count(connection, "SELECT count(*) FROM databasechangelog");
            insertProfile(connection, PLAYER, "synthetic-player");

            // the baseline, the later changesets, and the version tag of dcis-data-schema (torg-images is not on the
            // test classpath)
            assertThat(strings(connection, "SELECT id FROM databasechangelog ORDER BY orderexecuted"))
                    .containsExactly("2026-12-17-001-baseline", "2026-12-21-001-expand", "2026-12-21-002-expand",
                            "2026-12-21-003-expand", "2026-12-21-004-expand", "2026-12-21-005-expand",
                            "2026-12-21-006-expand", "2026-12-21-007-contract", "2026-12-21-010-expand",
                            "2026-12-21-011-expand", "2026-12-21-012-migrate", "2026-12-21-013-contract",
                            "2026-12-22-001-expand", "2026-12-22-002-expand", "2026-12-23-001-expand",
                            "2026-12-23-002-expand", "2026-12-24-600-expand", "2026-12-24-601-expand",
                            "2026-12-24-100-expand", "2026-12-24-101-expand", "2026-12-24-400-expand",
                            "2026-12-24-401-expand", "2026-12-24-402-expand", "2026-12-24-700-expand",
                            "2026-12-24-200-expand", "2026-12-24-602-expand", "2026-12-24-603-migrate",
                            "2026-12-27-001-expand", "2026-12-27-201-expand", "2026-12-27-202-migrate",
                            "2026-12-28-101-expand", "2026-12-28-201-expand", "2026-12-28-202-expand",
                            "2026-12-28-203-expand", "2026-12-28-303-expand", "2026-12-29-101-expand",
                            "2026-12-29-201-expand", "2026-12-29-301-expand",
                            "2026-12-29-303-migrate", "2026-12-29-401-expand", "2026-12-30-101-expand",
                            "dcis-data-version");
            assertThat(strings(connection, "SELECT table_name FROM information_schema.tables"
                    + " WHERE table_schema = 'dcis' AND table_name LIKE 'dcis_%' ORDER BY table_name"))
                    .containsExactly("dcis_api_key", "dcis_api_key_role", "dcis_arbitration",
                            "dcis_arbitration_block", "dcis_arbitration_party", "dcis_briefing",
                            "dcis_briefing_blocked_handler", "dcis_briefing_participant", "dcis_campaign", "dcis_campaign_faction", "dcis_cosm", "dcis_debrief", "dcis_decision_point",
                            "dcis_decision_point_faction", "dcis_faction", "dcis_faction_xp", "dcis_mission", "dcis_mission_faction",
                            "dcis_news_consent_evidence", "dcis_news_consent_repeat", "dcis_note_to_operatives",
                            "dcis_note_to_operatives_faction", "dcis_operative", "dcis_operative_debrief",
                            "dcis_report", "dcis_report_participant", "dcis_user_profile",
                            "dcis_user_profile_blacklist", "dcis_user_profile_commander_faction",
                            "dcis_user_profile_role");
            assertThat(count(connection, "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public'"))
                    .isZero();
            assertThat(columns(connection, "dcis_operative")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "name", "xp", "money",
                    "description", "notes", "faction_slug", "cosm_slug", "occupation", "portrait_url",
                    "owner_profile_id", "owner_since", "news_consent_since", "news_consent_declaration");
            assertThat(strings(connection, "SELECT indexname FROM pg_indexes WHERE schemaname = 'dcis'"
                    + " AND tablename IN ('dcis_faction', 'dcis_operative') ORDER BY indexname")).containsExactly(
                    "dcis_faction_pk", "dcis_faction_slug_uk", "dcis_operative_faction_idx",
                    "dcis_operative_owner_name_uk", "dcis_operative_owner_profile_idx", "dcis_operative_pk");
            // the contract step drops the former personnel file with its constraints and indexes (ADR-033)
            assertThat(count(connection, "SELECT count(*) FROM pg_indexes WHERE schemaname = 'dcis'"
                    + " AND (indexname LIKE 'dcis_operative_history%' OR indexname LIKE 'dcis_operative_report%')"))
                    .isZero();

            // the history of all data objects (ADR-053): one table, no foreign key to the owner, an index for the
            // display; the creator is a user profile (ADR-056)
            assertThat(columns(connection, "history_entry")).containsExactly(
                    "id", "owner_type", "owner_id", "type", "data", "created", "modified", "deleted",
                    "creator_profile_id", "legal", "revision");
            assertThat(strings(connection, "SELECT indexname FROM pg_indexes WHERE schemaname = 'dcis'"
                    + " AND tablename = 'history_entry' ORDER BY indexname"))
                    .containsExactly("history_entry_owner_creator_idx", "history_entry_owner_idx", "history_entry_pk");
            assertThat(strings(connection, "SELECT indexdef FROM pg_indexes WHERE schemaname = 'dcis'"
                    + " AND indexname = 'history_entry_owner_idx'"))
                    .singleElement().asString().contains("(owner_type, owner_id, created)");
            assertThat(strings(connection, "SELECT constraint_name FROM information_schema.table_constraints"
                    + " WHERE table_schema = 'dcis' AND table_name = 'history_entry'"
                    + " AND constraint_type = 'FOREIGN KEY'")).containsExactly("history_entry_creator_profile_fk");

            // defaults and NOT NULL of faction_slug and cosm_slug (ADR-041, ADR-043)
            UUID defaulted = UUID.randomUUID();
            insertOperative(connection, defaulted, "Defaulted");
            assertThat(select(connection, defaulted, "faction_slug")).isEqualTo("delphi-council");
            assertThat(select(connection, defaulted, "cosm_slug")).isEqualTo("core-earth");
            assertThat(select(connection, defaulted, "xp")).isEqualTo("0");
            assertThat(select(connection, defaulted, "money")).isEqualTo("0");
            assertThat(select(connection, defaulted, "occupation")).isNull();
            assertThat(select(connection, defaulted, "portrait_url")).isNull();
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO dcis_operative (id, version, created, owner_profile_id, name, faction_slug) "
                            + "VALUES (?, 0, now(), ?, 'NoFaction', NULL)")) {
                insert.setObject(1, UUID.randomUUID());
                insert.setObject(2, PLAYER);
                assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class);
            }
            // the name of an operative is unique among the operatives of its owner (ADR-056)
            assertThatThrownBy(() -> insertOperative(connection, UUID.randomUUID(), "Defaulted"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("dcis_operative_owner_name_uk");
            // the owner is a user profile; an operative without owner belongs to the organisation (ADR-041)
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO dcis_operative (id, version, created, owner_profile_id, name) "
                            + "VALUES (?, 0, now(), ?, 'Orphan')")) {
                insert.setObject(1, UUID.randomUUID());
                insert.setObject(2, UUID.randomUUID());
                assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class)
                        .hasMessageContaining("dcis_operative_owner_profile_fk");
            }

            migrate();
            assertThat(count(connection, "SELECT count(*) FROM databasechangelog")).isEqualTo(applied);
        }
    }

    @Test
    void theCampaignTablesKeepTheirTeamsAndTheRulesOfTheirRelations() throws Exception {
        try (Connection connection = connect()) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            migrate();
            assertThat(columns(connection, "dcis_mission")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "name", "description", "start_date", "period",
                    "published", "drivethru_url", "success_criteria", "good_success_criteria",
                    "outstanding_success_criteria", "image_url", "ced");
            assertThat(columns(connection, "dcis_briefing")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "mission_id", "faction_slug",
                    "session_date", "location", "commander_profile_id", "max_operatives", "reserved_places", "time_zone",
                    "ced");
            assertThat(columns(connection, "dcis_briefing_participant"))
                    .containsExactly("briefing_id", "operative_id", "status", "owner_consent", "commander_consent");
            assertThat(columns(connection, "dcis_debrief")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "briefing_id", "success", "description", "ced");
            assertThat(columns(connection, "dcis_operative_debrief"))
                    .containsExactly("debrief_id", "operative_id", "description", "success");
            assertThat(columns(connection, "dcis_note_to_operatives")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "name", "description", "internal_note",
                    "publish_date", "start_date", "period", "image_url", "ced");
            assertThat(columns(connection, "dcis_report")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "name", "faction_slug", "note_id",
                    "report_date", "success", "commander_profile_id", "image_url", "ced");
            assertThat(columns(connection, "dcis_report_participant"))
                    .containsExactly("report_id", "operative_id", "status", "description", "success",
                            "owner_consent", "commander_consent");
            insertProfile(connection, PLAYER, "synthetic-player");

            UUID operative = UUID.randomUUID();
            insertOperative(connection, operative, "Campaign");
            UUID mission = UUID.randomUUID();
            UUID briefing = UUID.randomUUID();
            UUID note = UUID.randomUUID();
            UUID report = UUID.randomUUID();
            try (Statement statement = connection.createStatement()) {
                statement.execute("INSERT INTO dcis_mission (id, created, name, description, start_date, period,"
                        + " success_criteria, good_success_criteria, outstanding_success_criteria) VALUES ('" + mission
                        + "', now(), 'SYN Mission', 'Synthetic.', now(), 'P3M', 'S', 'G', 'O')");
                statement.execute("INSERT INTO dcis_mission_faction VALUES ('" + mission + "', 'syn-faction')");
                statement.execute("INSERT INTO dcis_briefing (id, created, mission_id, faction_slug,"
                        + " commander_profile_id, session_date, location) VALUES ('" + briefing + "', now(), '"
                        + mission + "', 'syn-faction', '" + PLAYER + "', now(), 'Synthetic table')");
                statement.execute("INSERT INTO dcis_briefing_participant (briefing_id, operative_id) VALUES ('"
                        + briefing + "', '" + operative + "')");
                statement.execute("INSERT INTO dcis_debrief (id, created, briefing_id, success, description) VALUES ('"
                        + UUID.randomUUID() + "', now(), '" + briefing + "', 'GOOD', 'Synthetic.')");
                statement.execute("INSERT INTO dcis_note_to_operatives (id, created, name, description, publish_date,"
                        + " start_date, period) VALUES ('" + note + "', now(), 'SYN Note', 'Synthetic.', now(), now(),"
                        + " 'P1M')");
                statement.execute("INSERT INTO dcis_report (id, created, name, commander_profile_id, faction_slug,"
                        + " note_id, report_date, success) VALUES ('" + report + "', now(), 'SYN Report', '" + PLAYER
                        + "', 'syn-faction', '" + note + "', now(), 'FAILED')");
                statement.execute("INSERT INTO dcis_report_participant (report_id, operative_id) VALUES ('" + report
                        + "', '" + operative + "')");
            }
            // defaults: unpublished missions, tentative registrations, briefings for five operatives without reserved
            // places
            assertThat(strings(connection, "SELECT published::text FROM dcis_mission")).containsExactly("false");
            assertThat(strings(connection, "SELECT max_operatives || '/' || reserved_places FROM dcis_briefing"))
                    .containsExactly("5/0");
            assertThat(strings(connection, "SELECT status FROM dcis_briefing_participant"))
                    .containsExactly("TENTATIVE");
            assertThat(strings(connection, "SELECT status FROM dcis_report_participant")).containsExactly("TENTATIVE");
            // a registration without consent data counts as registered by the owner: owner consent, no commander
            // consent
            assertThat(strings(connection, "SELECT owner_consent::text || '/' || commander_consent::text"
                    + " FROM dcis_briefing_participant")).containsExactly("true/false");
            assertThat(strings(connection, "SELECT owner_consent::text || '/' || commander_consent::text"
                    + " FROM dcis_report_participant")).containsExactly("true/false");
            // one debrief per briefing; a briefing needs an existing mission
            try (Statement statement = connection.createStatement()) {
                assertThatThrownBy(() -> statement.execute("INSERT INTO dcis_debrief (id, created, briefing_id,"
                        + " success, description) VALUES ('" + UUID.randomUUID() + "', now(), '" + briefing
                        + "', 'GOOD', 'Twice.')"))
                        .isInstanceOf(SQLException.class).hasMessageContaining("dcis_debrief_briefing_uk");
                assertThatThrownBy(() -> statement.execute("INSERT INTO dcis_briefing (id, created, mission_id,"
                        + " faction_slug, session_date, location) VALUES ('" + UUID.randomUUID()
                        + "', now(), '" + UUID.randomUUID() + "', 'syn-faction', now(), 'x')"))
                        .isInstanceOf(SQLException.class).hasMessageContaining("dcis_briefing_mission_fk");
                // the registrations go with their operative
                statement.execute("DELETE FROM dcis_operative WHERE id = '" + operative + "'");
            }
            assertThat(count(connection, "SELECT count(*) FROM dcis_briefing_participant")).isZero();
            assertThat(count(connection, "SELECT count(*) FROM dcis_report_participant")).isZero();
            assertThat(count(connection, "SELECT count(*) FROM dcis_mission_faction")).isEqualTo(1);
            try (Statement statement = connection.createStatement()) {
                statement.execute("DELETE FROM dcis_report");
                statement.execute("DELETE FROM dcis_note_to_operatives");
                statement.execute("DELETE FROM dcis_debrief");
                statement.execute("DELETE FROM dcis_briefing");
                statement.execute("DELETE FROM dcis_mission");
            }
            assertThat(count(connection, "SELECT count(*) FROM dcis_mission_faction")).isZero();
        }
    }

    /**
     * The ownership by user profile (ADR-056) migrates the user names of the data before it: expand, migrate, and
     * contract. A user name of a user profile becomes the reference to the profile; any other user name, the former
     * pseudonym namespace included, is pseudonymized: the reference stays empty, so the data belongs to the
     * organisation (ADR-041). No placeholder profile is created.
     */
    @Test
    void theMigrationMapsUserNamesToUserProfilesAndPseudonymizesTheRest() throws Exception {
        // a schema of its own: the other tests share the schema dcis, which is migrated completely
        try (Connection connection = connect(LEGACY)) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS " + LEGACY);
            }
            migrate(LEGACY, BEFORE_PROFILE_OWNERSHIP);
            assertThat(strings(connection, "SELECT id FROM databasechangelog ORDER BY orderexecuted").getLast())
                    .isEqualTo("2026-12-21-010-expand");

            UUID handler = UUID.fromString("90000000-0000-4000-8000-0000000000b1");
            UUID commander = UUID.fromString("90000000-0000-4000-8000-0000000000b2");
            insertProfile(connection, handler, "syn-handler");
            insertProfile(connection, commander, "syn-commander");
            UUID known = UUID.randomUUID();
            UUID unknown = UUID.randomUUID();
            UUID pseudonym = UUID.randomUUID();
            UUID mission = UUID.randomUUID();
            UUID commandedBriefing = UUID.randomUUID();
            UUID orphanedBriefing = UUID.randomUUID();
            UUID note = UUID.randomUUID();
            UUID commandedReport = UUID.randomUUID();
            UUID orphanedReport = UUID.randomUUID();
            try (Statement statement = connection.createStatement()) {
                statement.execute("INSERT INTO dcis_operative (id, version, created, namespace, name) VALUES ('"
                        + known + "', 0, now(), 'syn-handler', 'Known'), ('" + unknown
                        + "', 0, now(), 'syn-gone', 'Unknown'), ('" + pseudonym
                        + "', 0, now(), 'torganized-play', 'pseudonym-x')");
                statement.execute("INSERT INTO dcis_mission (id, created, name, description, start_date, period,"
                        + " success_criteria, good_success_criteria, outstanding_success_criteria) VALUES ('" + mission
                        + "', now(), 'SYN Mission', 'Synthetic.', now(), 'P3M', 'S', 'G', 'O')");
                statement.execute("INSERT INTO dcis_briefing (id, created, mission_id, faction_slug, commander,"
                        + " session_date, location) VALUES ('" + commandedBriefing + "', now(), '" + mission
                        + "', 'syn-faction', 'syn-commander', now(), 'Table 1'), ('" + orphanedBriefing + "', now(), '"
                        + mission + "', 'syn-faction', 'syn-gone', now(), 'Table 2')");
                statement.execute("INSERT INTO dcis_note_to_operatives (id, created, name, description, publish_date,"
                        + " start_date, period) VALUES ('" + note + "', now(), 'SYN Note', 'Synthetic.', now(), now(),"
                        + " 'P1M')");
                statement.execute("INSERT INTO dcis_report (id, created, name, commander, faction_slug, note_id,"
                        + " report_date, success) VALUES ('" + commandedReport + "', now(), 'SYN Report 1',"
                        + " 'syn-commander', 'syn-faction', '" + note + "', now(), 'FAILED'), ('" + orphanedReport
                        + "', now(), 'SYN Report 2', 'syn-gone', 'syn-faction', '" + note + "', now(), 'FAILED')");
                statement.execute("INSERT INTO history_entry (id, owner_type, owner_id, creator, type, data, created,"
                        + " modified) VALUES ('" + UUID.randomUUID() + "', 'OPERATIVE', '" + known
                        + "', 'syn-handler', 'PUBLIC', 'Created operative', now(), now()), ('" + UUID.randomUUID()
                        + "', 'OPERATIVE', '" + unknown + "', 'syn-gone', 'PUBLIC', 'Created operative', now(), now()),"
                        + " ('" + UUID.randomUUID() + "', 'OPERATIVE', '" + pseudonym
                        + "', 'torganized-play', 'PUBLIC', 'Removed by pseudonymization', now(), now())");
            }

            migrate(LEGACY, 0);

            assertThat(strings(connection, "SELECT name || '|' || coalesce(owner_profile_id::text, '-')"
                    + " FROM dcis_operative ORDER BY name"))
                    .containsExactly("Known|" + handler, "Unknown|-", "pseudonym-x|-");
            assertThat(strings(connection, "SELECT location || '|' || coalesce(commander_profile_id::text, '-')"
                    + " FROM dcis_briefing ORDER BY location"))
                    .containsExactly("Table 1|" + commander, "Table 2|-");
            assertThat(strings(connection, "SELECT name || '|' || coalesce(commander_profile_id::text, '-')"
                    + " FROM dcis_report ORDER BY name"))
                    .containsExactly("SYN Report 1|" + commander, "SYN Report 2|-");
            assertThat(strings(connection, "SELECT coalesce(creator_profile_id::text, '-') FROM history_entry"
                    + " ORDER BY creator_profile_id NULLS LAST")).containsExactly(handler.toString(), "-", "-");
            // no placeholder profiles, and no column keeps a user name
            assertThat(count(connection, "SELECT count(*) FROM dcis_user_profile")).isEqualTo(2);
            assertThat(count(connection, "SELECT count(*) FROM information_schema.columns WHERE table_schema = '"
                    + LEGACY + "' AND ((table_name = 'dcis_operative' AND column_name = 'namespace')"
                    + " OR (table_name IN ('dcis_briefing', 'dcis_report') AND column_name = 'commander')"
                    + " OR (table_name = 'history_entry' AND column_name = 'creator'))")).isZero();
        }
    }

    @Test
    void theFactionTableHoldsNoDataAndEnforcesTheSlugRule() throws Exception {
        try (Connection connection = connect()) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS dcis");
            }
            migrate();

            // the factions (ADR-043): UUID, immutable slug, name, description, and the audit fields
            assertThat(columns(connection, "dcis_faction")).containsExactly(
                    "id", "version", "created", "modified", "deleted", "slug", "name", "description", "cosm", "system_name", "cosm_id",
                    "logo_image_id", "logo_source_url", "logo_alt", "favicon_image_id", "favicon_source_url", "favicon_alt",
                    "symbol_image_id", "symbol_source_url", "symbol_alt", "codex_revision", "withdrawn", "cosm_source",
                    "system_name_source", "description_source");
            // the schema holds no data; the seed faction is open data of dcis-data-open (ADR-047)
            assertThat(count(connection, "SELECT count(*) FROM dcis_faction")).isZero();

            UUID valid = UUID.randomUUID();
            insertFaction(connection, valid, "syn-faction");
            assertThat(strings(connection, "SELECT version || '/' || slug FROM dcis_faction"))
                    .containsExactly("0/syn-faction");
            // the cosm is mandatory, and a faction without one gets the default core-earth
            assertThat(strings(connection, "SELECT cosm || '|' || cosm_id FROM dcis_faction"))
                    .containsExactly("core-earth|f56ffdc1-8637-4ebb-835f-4a39e24f21da");
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO dcis_faction (id, created, slug, name, cosm) VALUES (?, now(), 'syn-cosmless', 'x', NULL)")) {
                insert.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class);
            }
            insertFaction(connection, UUID.randomUUID(), "a1");
            // a slug that only contains the reserved slug new is an ordinary slug
            insertFaction(connection, UUID.randomUUID(), "news");
            insertFaction(connection, UUID.randomUUID(), "new-faction");

            // the slug rule of FactionSlug: no UUID shape, not the reserved slug new, a lower-case letter first, 2 to
            // 63 characters
            for (String slug : new String[] {"a3f1b2c4-0000-4000-8000-000000000001", "Syn-Faction", "1abc", "a",
                    "-x", "new"}) {
                assertThatThrownBy(() -> insertFaction(connection, UUID.randomUUID(), slug))
                        .as(slug)
                        .isInstanceOf(SQLException.class).hasMessageContaining("dcis_faction_slug_ck");
            }
            assertThatThrownBy(() -> insertFaction(connection, UUID.randomUUID(), "a" + "b".repeat(63)))
                    .isInstanceOf(SQLException.class);
            // a slug is never reused, not even the one of a deleted faction
            assertThatThrownBy(() -> insertFaction(connection, UUID.randomUUID(), "syn-faction"))
                    .isInstanceOf(SQLException.class).hasMessageContaining("dcis_faction_slug_uk");
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO dcis_faction (id, created, slug, name) VALUES (?, now(), 'syn-nameless', NULL)")) {
                insert.setObject(1, UUID.randomUUID());
                assertThatThrownBy(insert::executeUpdate).isInstanceOf(SQLException.class);
            }
        }
    }

    /** Applies the schema master; Liquibase closes its own connection with the Liquibase object. */
    private static void migrate() throws Exception {
        migrate("dcis", 0);
    }

    /**
     * Applies the schema master to a schema.
     *
     * @param schema     the schema.
     * @param changesets the number of changesets to apply; {@code 0} for all.
     */
    private static void migrate(final String schema, final int changesets) throws Exception {
        Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connect(schema)));
        database.setDefaultSchemaName(schema);
        database.setLiquibaseSchemaName(schema);
        try (Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database)) {
            if (changesets > 0) {
                liquibase.update(changesets, "");
            } else {
                liquibase.update("");
            }
        }
    }

    private static void insertProfile(final Connection connection, final UUID id, final String userName)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_user_profile (id, version, created, issuer, subject, user_name, name,"
                        + " publicly_visible) VALUES (?, 0, now(), 'https://sso.example.test/realms/synthetic', ?, ?,"
                        + " 'Synthetic User', false) ON CONFLICT DO NOTHING")) {
            insert.setObject(1, id);
            insert.setString(2, id.toString());
            insert.setString(3, userName);
            insert.executeUpdate();
        }
    }

    private static Connection connect() throws SQLException {
        return connect("dcis");
    }

    private static Connection connect(final String schema) throws SQLException {
        String url = POSTGRES.getJdbcUrl();
        return DriverManager.getConnection(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema,
                POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private static void insertOperative(final Connection connection, final UUID id, final String name)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_operative (id, version, created, owner_profile_id, name) "
                        + "VALUES (?, 0, now(), ?, ?)")) {
            insert.setObject(1, id);
            insert.setObject(2, PLAYER);
            insert.setString(3, name);
            insert.executeUpdate();
        }
    }

    private static void insertFaction(final Connection connection, final UUID id, final String slug)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO dcis_faction (id, created, slug, name, description) "
                        + "VALUES (?, now(), ?, 'Synthetic Faction', 'Invented faction for tests.')")) {
            insert.setObject(1, id);
            insert.setString(2, slug);
            insert.executeUpdate();
        }
    }

    private static String select(final Connection connection, final UUID id, final String column)
            throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT " + column + " FROM dcis_operative WHERE id = ?")) {
            query.setObject(1, id);
            try (ResultSet result = query.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getString(1);
            }
        }
    }

    private static List<String> columns(final Connection connection, final String table) throws SQLException {
        return strings(connection, "SELECT column_name FROM information_schema.columns WHERE table_schema = 'dcis'"
                + " AND table_name = '" + table + "' ORDER BY ordinal_position");
    }

    private static int count(final Connection connection, final String sql) throws SQLException {
        return Integer.parseInt(strings(connection, sql).getFirst());
    }

    private static List<String> strings(final Connection connection, final String sql) throws SQLException {
        List<String> values = new ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                values.add(result.getString(1));
            }
        }
        return values;
    }
}
