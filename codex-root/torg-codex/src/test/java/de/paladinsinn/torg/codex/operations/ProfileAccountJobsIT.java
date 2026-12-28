/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.operations;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The operational account jobs act on the user profiles of torg-security (ADR-064): they keep their names, close a
 * profile with a purge time three years later, set and release the retention hold, and purge only closed profiles
 * whose purge time has come and that are not on hold. The purge removes the audit rows of the profile with it
 * ({@code ON DELETE CASCADE}), as before with the editorial identities, and deletes the former editorial identities. It replaces the job part of the former
 * {@code EditorialIdentityLifecycleIT}.
 */
@Testcontainers
class ProfileAccountJobsIT {
    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:19-alpine");
    /** A synthetic key of the field encryption: 32 bytes, Base64; tests only. */
    private static final String TEST_KEY = "dGVzdC1vbmx5LWZpZWxkLWVuY3J5cHRpb24ta2V5ISE=";
    private static JdbcTemplate db;
    private Instant now = Instant.parse("2027-03-01T10:00:00Z");

    @BeforeAll
    static void migrate() throws Exception {
        // All database objects of the Torg Codex live in the schema codex (ADR-047).
        new JdbcTemplate(new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword())).execute("CREATE SCHEMA IF NOT EXISTS codex");
        String url = postgres.getJdbcUrl();
        var source = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=codex",
                postgres.getUsername(), postgres.getPassword());
        var migration = new SpringLiquibase();
        migration.setDataSource(source);
        migration.setChangeLog("classpath:liquibase/catalog-schema-only.yaml");
        migration.setDefaultSchema("codex");
        migration.setLiquibaseSchema("codex");
        migration.afterPropertiesSet();
        db = new JdbcTemplate(source);
    }

    @Test
    void theJobsCloseHoldReleaseAndPurgeTheProfile() {
        UUID profile = profile("synthetic-job-editor");
        UUID tag = UUID.randomUUID();
        db.update("insert into torg_tag (id, name) values (?, ?)", tag, "syn-job-tag-" + tag);
        db.update("insert into torg_editorial_audit (actor_id, target_category, target_id, occurred_at, action, "
                + "resulting_revision) values (?, 'tag', ?, now(), 'update', 1)", profile, tag);

        assertThat(job("unknown", null)).isNotZero();
        assertThat(job("editorial-account-close", null)).isNotZero();
        assertThat(job("editorial-account-close", UUID.randomUUID())).as("unknown profile").isNotZero();
        assertThat(job("editorial-account-purge", profile)).as("purge takes no account").isNotZero();

        assertThat(job("editorial-account-close", profile)).isZero();
        assertThat(db.queryForObject("select purge_after from torg_user_profile where id = ?", Instant.class,
                profile)).isEqualTo(Instant.parse("2030-03-01T10:00:00Z"));

        now = Instant.parse("2030-03-01T09:59:59Z");
        assertThat(job("editorial-account-purge", null)).isZero();
        assertThat(exists(profile)).as("before the purge time").isTrue();

        assertThat(job("editorial-account-hold", profile)).isZero();
        now = now.plusSeconds(1);
        assertThat(job("editorial-account-purge", null)).isZero();
        assertThat(exists(profile)).as("on hold").isTrue();
        assertThat(audits(profile)).isOne();

        assertThat(job("editorial-account-release", profile)).isZero();
        assertThat(job("editorial-account-purge", null)).isZero();
        assertThat(exists(profile)).isFalse();
        assertThat(audits(profile)).isZero();
        assertThat(db.queryForObject("select count(*) from torg_tag where id = ?", Integer.class, tag)).isOne();
    }

    @Test
    void thePurgeAlsoDeletesTheFormerEditorialIdentities() {
        now = Instant.parse("2030-03-01T10:00:00Z");
        UUID purged = profile("synthetic-former-purged");
        identity(purged, null, false);
        db.update("update torg_user_profile set closed_at = '2027-03-01T10:00:00Z',"
                + " purge_after = '2030-03-01T10:00:00Z' where id = ?", purged);
        UUID purgedEarlier = UUID.randomUUID();
        identity(purgedEarlier, "2030-03-01T10:00:00Z", false);
        UUID held = UUID.randomUUID();
        identity(held, "2030-03-01T10:00:00Z", true);
        UUID open = UUID.randomUUID();
        identity(open, null, false);
        UUID living = profile("synthetic-former-living");
        identity(living, "2030-03-01T10:00:00Z", false);

        assertThat(job("editorial-account-purge", null)).isZero();

        assertThat(exists(purged)).isFalse();
        assertThat(identities(purged, purgedEarlier)).isZero();
        assertThat(identities(held, open, living)).as("nothing proves that these accounts are gone").isEqualTo(3);
        assertThat(exists(living)).isTrue();
    }

    @Test
    void thePurgeReleasesTheImagesOfTheProfileOnly() {
        now = Instant.parse("2030-03-01T10:00:00Z");
        UUID purged = profile("synthetic-image-purged");
        db.update("update torg_user_profile set closed_at = '2027-03-01T10:00:00Z',"
                + " purge_after = '2030-03-01T10:00:00Z' where id = ?", purged);
        UUID living = profile("synthetic-image-living");
        for (UUID owner : List.of(purged, living)) {
            db.update("insert into torg_image (id, owner_name, content_type, size_bytes, sha256, created, data)"
                    + " values (?, ?, 'image/png', 1, 'syn', now(), '\\x00')", owner, owner.toString());
        }

        assertThat(job("editorial-account-purge", null)).isZero();

        assertThat(exists(purged)).isFalse();
        assertThat(db.queryForObject("select owner_name from torg_image where id = ?", String.class, purged))
                .isEqualTo("[deleted]");
        assertThat(db.queryForObject("select owner_name from torg_image where id = ?", String.class, living))
                .isEqualTo(living.toString());
    }

    @Test
    void thePurgeWorksWithoutTheFormerTable() {
        UUID purged = profile("synthetic-former-dropped");
        db.update("update torg_user_profile set closed_at = '2020-03-01T10:00:00Z',"
                + " purge_after = '2023-03-01T10:00:00Z' where id = ?", purged);
        db.execute("alter table torg_editorial_identity rename to syn_dropped");
        try {
            assertThat(job("editorial-account-purge", null)).isZero();
        } finally {
            db.execute("alter table syn_dropped rename to torg_editorial_identity");
        }
        assertThat(exists(purged)).isFalse();
    }

    private static void identity(final UUID id, final String purgeAfter, final boolean held) {
        db.update("insert into torg_editorial_identity (id, issuer, subject, display_name, closed_at, purge_after,"
                + " retention_hold) values (?, 'https://editorial.test/realms/torg', ?, ?,"
                + " ?::timestamptz - interval '3 years', ?::timestamptz, ?)", id, "former-" + id, "SYN Former " + id,
                purgeAfter, purgeAfter, held);
    }

    private static int identities(final UUID... ids) {
        return Stream.of(ids).mapToInt(id -> db.queryForObject(
                "select count(*) from torg_editorial_identity where id = ?", Integer.class, id)).sum();
    }

    private static UUID profile(final String subject) {
        UUID id = UUID.randomUUID();
        db.update("insert into torg_user_profile (id, version, created, modified, issuer, subject, user_name) "
                + "values (?, 0, now(), now(), 'https://editorial.test/realms/torg', ?, ?)", id, subject, subject);
        return id;
    }

    private static boolean exists(final UUID profile) {
        return db.queryForObject("select count(*) from torg_user_profile where id = ?", Integer.class, profile) == 1;
    }

    private static int audits(final UUID profile) {
        return db.queryForObject("select count(*) from torg_editorial_audit where actor_id = ?", Integer.class,
                profile);
    }

    private int job(final String name, final UUID account) {
        List<String> options = new ArrayList<>(List.of(
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(),
                "--spring.datasource.password=" + postgres.getPassword(),
                // The job runs with the configuration of the profiles sso and encryption (ADR-064).
                "--torg.security.enabled=true",
                "--torg.encryption.current-key=test",
                "--torg.encryption.keys.test=" + TEST_KEY,
                "--torg.codex.job=" + name));
        if (account != null) {
            options.add("--torg.codex.job.account=" + account);
        }
        return CommandLineJobRunner.run(application(), options.toArray(String[]::new));
    }

    private SpringApplication application() {
        var application = CommandLineJobRunner.application();
        application.addInitializers(context -> {
            assertThat(context).isNotInstanceOf(WebApplicationContext.class);
            context.getBeanFactory().registerSingleton("testClock", Clock.fixed(now, ZoneOffset.UTC));
        });
        return application;
    }
}
