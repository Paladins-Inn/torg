/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data.liquibase;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The move of the editorial identities into the shared user profiles of {@code torg-security} (ADR-064): a database
 * of the previous schema version with synthetic editorial identities and audit rows gets the schema master with the
 * changelog of {@code torg-security}. The identities become user profiles with the same ids, names, and lifecycle,
 * and the audit references the profiles. Without {@code torg-security} the three changesets of the move wait.
 *
 * <p>{@code torg-security} is not a dependency of this module; the test reads its changelog from the sources, like
 * the stage script of the schema image does.
 */
@Testcontainers
class UserProfileMigrationIT {
    private static final String SCHEMA_MASTER = "db/changelog/codex-schema.changelog-master.yaml";
    private static final File TORG_SECURITY_RESOURCES = new File("../../core-root/torg-security/src/main/resources");
    private static final String ISSUER = "https://sso.example.test/realms/synthetic";
    private static final UUID OPEN = UUID.fromString("70000000-0000-4000-8000-000000000001");
    private static final UUID CLOSED = UUID.fromString("70000000-0000-4000-8000-000000000002");
    private static final UUID HELD = UUID.fromString("70000000-0000-4000-8000-000000000003");
    private static final Instant CLOSED_AT = Instant.parse("2026-01-02T03:04:05Z");
    private static final Instant PURGE_AFTER = Instant.parse("2029-01-02T03:04:05Z");
    /** A schema of its own, so the tests do not depend on each other's order. */
    private static final String DESIGN_SCHEMA = "codex_design";
    private static final List<String> MOVE = List.of("2026-12-25-001-expand", "2026-12-25-002-migrate",
            "2026-12-25-003-migrate");

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine");

    @Test
    void theEditorialIdentitiesBecomeUserProfilesAndTheAuditReferencesThem() throws Exception {
        DriverManagerDataSource source = dataSource(CodexSchema.NAME);
        JdbcTemplate jdbc = new JdbcTemplate(source);

        // The previous schema version: torg-security is absent, so the changesets of the move wait.
        migrate(source, UserProfileMigrationIT.class.getClassLoader());
        assertThat(ids(jdbc)).doesNotContainAnyElementsOf(MOVE);
        assertThat(jdbc.queryForObject("SELECT to_regclass('torg_user_profile') IS NULL", Boolean.class)).isTrue();

        insertIdentity(jdbc, OPEN, "subject-open", "Synthetic Editor One", null, null, false);
        insertIdentity(jdbc, CLOSED, "subject-closed", "Synthetic Editor Two", CLOSED_AT, PURGE_AFTER, false);
        insertIdentity(jdbc, HELD, "subject-held", "Synthetic Editor Three", CLOSED_AT, PURGE_AFTER, true);
        insertAudit(jdbc, OPEN);
        insertAudit(jdbc, OPEN);
        insertAudit(jdbc, CLOSED);
        insertAudit(jdbc, HELD);

        // The update with torg-security: its tables first, then the move.
        migrate(source, withTorgSecurity());
        List<String> ids = ids(jdbc);
        assertThat(ids).containsSubsequence("2026-12-17-001-baseline", "2026-12-25-500-expand",
                "2026-12-25-501-expand", "2026-12-25-001-expand", "2026-12-25-002-migrate", "2026-12-25-003-migrate");
        int applied = ids.size();

        // Same ids, issuer, and subject; the display name becomes name and user name; the lifecycle stays.
        assertProfile(jdbc, OPEN, "subject-open", "Synthetic Editor One", null, null, false);
        assertProfile(jdbc, CLOSED, "subject-closed", "Synthetic Editor Two", CLOSED_AT, PURGE_AFTER, false);
        assertProfile(jdbc, HELD, "subject-held", "Synthetic Editor Three", CLOSED_AT, PURGE_AFTER, true);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_user_profile", Integer.class)).isEqualTo(3);
        // The roles come from the Keycloak groups at the next login.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_user_profile_role", Integer.class)).isZero();
        // The old table stays until a later contract step.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_editorial_identity", Integer.class)).isEqualTo(3);

        // The audit keeps its rows and references the user profiles only.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_editorial_audit", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForList("""
                SELECT con.conname, ref.relname FROM pg_constraint con
                JOIN pg_class rel ON rel.oid = con.conrelid JOIN pg_class ref ON ref.oid = con.confrelid
                JOIN pg_namespace ns ON ns.oid = rel.relnamespace
                WHERE con.contype = 'f' AND rel.relname = 'torg_editorial_audit' AND ns.nspname = current_schema()
                """)).containsExactly(Map.of("conname", "fk_editorial_audit_actor_profile",
                "relname", "torg_user_profile"));
        UUID identityOnly = UUID.randomUUID();
        insertIdentity(jdbc, identityOnly, "subject-identity-only", "Synthetic Editor Four", null, null, false);
        assertThatThrownBy(() -> insertAudit(jdbc, identityOnly))
                .hasMessageContaining("fk_editorial_audit_actor_profile");
        // Purging a profile removes its audit rows, like the old foreign key did with the identity.
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", OPEN);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_editorial_audit", Integer.class)).isEqualTo(2);

        // A second run applies nothing.
        migrate(source, withTorgSecurity());
        assertThat(ids(jdbc)).hasSize(applied);
    }

    @Test
    void theTablesOfTorgSecurityFollowTheBindingDesign() throws Exception {
        DriverManagerDataSource source = dataSource(DESIGN_SCHEMA);
        JdbcTemplate jdbc = new JdbcTemplate(source);
        migrate(source, withTorgSecurity());

        assertThat(jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables WHERE table_schema = current_schema()
                AND (table_name LIKE 'torg\\_user\\_profile%' OR table_name LIKE 'torg\\_api\\_key%') ORDER BY table_name
                """, String.class)).containsExactly("torg_api_key", "torg_api_key_role", "torg_user_profile",
                "torg_user_profile_attribute", "torg_user_profile_history", "torg_user_profile_link_code",
                "torg_user_profile_role");
        assertThat(columns(jdbc, "torg_user_profile")).containsExactly(
                "id uuid NO", "version bigint NO", "created timestamp with time zone NO",
                "modified timestamp with time zone NO", "issuer character varying(512) NO",
                "subject character varying(255) NO", "user_name character varying(255) NO",
                "name character varying(255) YES", "email character varying(512) YES",
                "discord_id character varying(256) YES", "discord_id_digest character varying(64) YES",
                "drivethru_api_key character varying(1024) YES", "time_zone character varying(64) NO",
                "publicly_visible boolean NO", "roles_verified timestamp with time zone YES",
                "locked timestamp with time zone YES", "closed_at timestamp with time zone YES",
                "purge_after timestamp with time zone YES", "retention_hold boolean NO",
                "preferred_notification_channel character varying(16) YES");
        assertThat(columns(jdbc, "torg_user_profile_role")).containsExactly(
                "user_profile_id uuid NO", "role character varying(255) NO");
        assertThat(columns(jdbc, "torg_user_profile_attribute")).containsExactly(
                "user_profile_id uuid NO", "name character varying(64) NO", "value character varying(2048) YES");
        assertThat(columns(jdbc, "torg_user_profile_history")).containsExactly(
                "id uuid NO", "user_profile_id uuid NO", "creator_profile_id uuid YES",
                "type character varying(32) NO", "data character varying(5000) YES",
                "created timestamp with time zone NO", "visibility character varying(16) NO",
                "revision bigint YES");
        assertThat(columns(jdbc, "torg_user_profile_link_code")).containsExactly(
                "code_digest character varying(64) NO", "user_profile_id uuid NO",
                "purpose character varying(32) NO", "expires timestamp with time zone NO");
        assertThat(columns(jdbc, "torg_api_key")).containsExactly(
                "id uuid NO", "version bigint NO", "created timestamp with time zone NO",
                "modified timestamp with time zone NO", "owner_profile_id uuid NO",
                "prefix character varying(32) NO", "secret_hash character varying(64) NO",
                "digest_key_id character varying(32) YES", "description character varying(200) YES",
                "expires timestamp with time zone NO", "last_used timestamp with time zone YES",
                "rate_limit integer NO");
        assertThat(columns(jdbc, "torg_api_key_role")).containsExactly(
                "api_key_id uuid NO", "role character varying(255) NO");
        assertThat(jdbc.queryForList("""
                SELECT con.conname FROM pg_constraint con JOIN pg_class rel ON rel.oid = con.conrelid
                JOIN pg_namespace ns ON ns.oid = rel.relnamespace
                WHERE con.contype = 'u' AND ns.nspname = current_schema()
                AND (rel.relname LIKE 'torg\\_user\\_profile%' OR rel.relname LIKE 'torg\\_api\\_key%') ORDER BY con.conname
                """, String.class)).containsExactly("torg_api_key_secret_hash_uk", "torg_user_profile_discord_digest_uk",
                "torg_user_profile_identity_uk", "torg_user_profile_user_name_uk");
        assertThat(jdbc.queryForList("""
                SELECT indexname FROM pg_indexes WHERE schemaname = current_schema()
                AND indexname IN ('torg_user_profile_purge_after_idx', 'torg_user_profile_history_profile_idx',
                'torg_api_key_owner_idx', 'torg_api_key_prefix_idx') ORDER BY indexname
                """, String.class)).hasSize(4);

        // Defaults of a profile and of an API key; deleting the profile removes its dependent rows.
        UUID profile = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name)"
                + " VALUES (?, 0, now(), now(), ?, ?, ?)",
                profile, ISSUER, "subject-design", "synthetic-design");
        assertThat(jdbc.queryForMap("SELECT time_zone, publicly_visible, retention_hold FROM torg_user_profile"
                + " WHERE id = ?", profile)).containsEntry("time_zone", "UTC").containsEntry("publicly_visible", false)
                .containsEntry("retention_hold", false);
        UUID key = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_api_key (id, version, created, modified, owner_profile_id, prefix, secret_hash,"
                + " expires) VALUES (?, 0, now(), now(), ?, 'codex_synthetic', ?, now())", key, profile,
                "0".repeat(64));
        jdbc.update("INSERT INTO torg_api_key_role (api_key_id, role) VALUES (?, 'admin')", key);
        jdbc.update("INSERT INTO torg_user_profile_role (user_profile_id, role) VALUES (?, 'admin')", profile);
        jdbc.update("INSERT INTO torg_user_profile_attribute (user_profile_id, name, value) VALUES (?, 'n', 'v')",
                profile);
        jdbc.update("INSERT INTO torg_user_profile_history (id, user_profile_id, creator_profile_id, type, created)"
                + " VALUES (?, ?, ?, 'ROLES', now())", UUID.randomUUID(), profile, profile);
        jdbc.update("INSERT INTO torg_user_profile_link_code (code_digest, user_profile_id, purpose, expires)"
                + " VALUES ('digest', ?, 'discord', now())", profile);
        assertThat(jdbc.queryForObject("SELECT rate_limit FROM torg_api_key WHERE id = ?", Integer.class, key))
                .isEqualTo(-1);
        jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", profile);
        for (String table : List.of("torg_api_key", "torg_api_key_role", "torg_user_profile_role",
                "torg_user_profile_attribute", "torg_user_profile_history", "torg_user_profile_link_code")) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class)).as(table).isZero();
        }
    }

    /** The test class path plus the resources of torg-security, so the classpath: include of the master finds them. */
    private static ClassLoader withTorgSecurity() throws Exception {
        return new URLClassLoader(new URL[]{TORG_SECURITY_RESOURCES.getCanonicalFile().toURI().toURL()},
                UserProfileMigrationIT.class.getClassLoader());
    }

    /**
     * Applies the schema master like the database updater, a Spring Boot application: Spring resolves the
     * {@code classpath:} includes with the given class loader.
     */
    private static void migrate(final DriverManagerDataSource source, final ClassLoader classLoader)
            throws Exception {
        String schema;
        try (Connection connection = source.getConnection()) {
            schema = connection.getSchema();
        }
        SpringLiquibase migration = new SpringLiquibase();
        migration.setResourceLoader(new DefaultResourceLoader(classLoader));
        migration.setDataSource(source);
        migration.setChangeLog("classpath:" + SCHEMA_MASTER);
        migration.setDefaultSchema(schema);
        migration.setLiquibaseSchema(schema);
        migration.afterPropertiesSet();
    }

    /** Creates the schema and returns a data source whose connections use it as current schema. */
    private static DriverManagerDataSource dataSource(final String schema) {
        new JdbcTemplate(new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword())).execute("CREATE SCHEMA IF NOT EXISTS " + schema);
        String url = postgres.getJdbcUrl();
        return new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + schema,
                postgres.getUsername(), postgres.getPassword());
    }

    private static List<String> ids(final JdbcTemplate jdbc) {
        return jdbc.queryForList("SELECT id FROM databasechangelog ORDER BY orderexecuted", String.class);
    }

    private static List<String> columns(final JdbcTemplate jdbc, final String table) {
        return jdbc.queryForList("""
                SELECT column_name || ' ' || CASE WHEN data_type = 'character varying'
                THEN 'character varying(' || character_maximum_length || ')' ELSE data_type END || ' ' || is_nullable
                FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = ?
                ORDER BY ordinal_position
                """, String.class, table);
    }

    private static void insertIdentity(final JdbcTemplate jdbc, final UUID id, final String subject,
                                       final String displayName, final Instant closedAt, final Instant purgeAfter,
                                       final boolean retentionHold) {
        jdbc.update("INSERT INTO torg_editorial_identity (id, issuer, subject, display_name, closed_at, purge_after,"
                        + " retention_hold) VALUES (?, ?, ?, ?, ?, ?, ?)", id, ISSUER, subject, displayName,
                timestamp(closedAt), timestamp(purgeAfter), retentionHold);
    }

    private static void insertAudit(final JdbcTemplate jdbc, final UUID actor) {
        jdbc.update("INSERT INTO torg_editorial_audit (actor_id, target_category, target_id, occurred_at, action,"
                + " resulting_revision) VALUES (?, 'SPELL', ?, now(), 'UPDATE', 1)", actor, UUID.randomUUID());
    }

    private static void assertProfile(final JdbcTemplate jdbc, final UUID id, final String subject,
                                      final String displayName, final Instant closedAt, final Instant purgeAfter,
                                      final boolean retentionHold) {
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM torg_user_profile WHERE id = ?", id);
        assertThat(row).containsEntry("version", 0L).containsEntry("issuer", ISSUER)
                .containsEntry("subject", subject).containsEntry("user_name", displayName)
                .containsEntry("name", displayName).containsEntry("retention_hold", retentionHold)
                .containsEntry("time_zone", "UTC").containsEntry("publicly_visible", false)
                .containsEntry("email", null).containsEntry("discord_id", null)
                .containsEntry("drivethru_api_key", null).containsEntry("locked", null);
        assertThat(row.get("created")).isNotNull().isEqualTo(row.get("modified"));
        assertThat(instant(row.get("closed_at"))).isEqualTo(closedAt);
        assertThat(instant(row.get("purge_after"))).isEqualTo(purgeAfter);
    }

    private static Timestamp timestamp(final Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static Instant instant(final Object value) {
        return value == null ? null : ((Timestamp) value).toInstant();
    }
}
