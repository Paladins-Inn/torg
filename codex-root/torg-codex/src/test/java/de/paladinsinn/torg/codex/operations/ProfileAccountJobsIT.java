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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The operational account jobs act on the user profiles of torg-security (ADR-064): they keep their names, close a
 * profile with a purge time three years later, set and release the retention hold, and purge only closed profiles
 * whose purge time has come and that are not on hold. The purge removes the audit rows of the profile with it
 * ({@code ON DELETE CASCADE}), as before with the editorial identities. It replaces the job part of the former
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
