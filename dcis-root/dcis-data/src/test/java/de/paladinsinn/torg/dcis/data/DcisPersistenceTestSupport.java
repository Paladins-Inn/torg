/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;

/**
 * Base class of the persistence integration tests of DCIS. All subclasses share one cached Spring context and one
 * PostgreSQL container (ADR-050): Liquibase applies the schema changelogs of {@code dcis-data-schema} once, and
 * Hibernate validates the mapping against them ({@code ddl-auto=validate}).
 *
 * <p>Every test starts with empty tables; the test data is synthetic and generated in the tests (ADR-047).</p>
 */
@SpringBootTest(classes = {DcisDataTestApplication.class, DcisPersistenceTestSupport.Containers.class})
@ActiveProfiles("test")
public abstract class DcisPersistenceTestSupport {
    /** Direct access to the database for checks and the cleanup. */
    @Autowired
    protected JdbcTemplate jdbc;

    /**
     * Empties the tables in the order of their foreign keys; the element collections go with their owners
     * ({@code ON DELETE CASCADE}).
     */
    @BeforeEach
    void cleanUpDatabase() {
        jdbc.update("DELETE FROM dcis_debrief");
        jdbc.update("DELETE FROM dcis_briefing");
        jdbc.update("DELETE FROM dcis_report");
        jdbc.update("DELETE FROM dcis_note_to_operatives");
        jdbc.update("DELETE FROM dcis_mission");
        jdbc.update("DELETE FROM dcis_faction");
        jdbc.update("DELETE FROM dcis_operative");
        jdbc.update("DELETE FROM history_entry");
        jdbc.update("DELETE FROM torg_user_profile");
        // The change log (ADR-066) does not see these statements and their cascades, so its tables are emptied as well.
        jdbc.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema = current_schema()"
                        + " AND table_name LIKE '%\\_aud'", String.class)
                .forEach(table -> jdbc.update("DELETE FROM " + table));
        profile(CampaignTestData.ORGA, "SYN Orga");
        profile(CampaignTestData.COMMANDER, "SYN Commander");
        profile(CampaignTestData.COMMANDER_2, "SYN Commander Two");
        profile(CampaignTestData.PLAYER_A, "SYN Player A");
        profile(CampaignTestData.PLAYER_B, "SYN Player B");
        profile(CampaignTestData.PLAYER_C, "SYN Player C");
    }

    /**
     * Inserts an active shared user profile (ADR-064); operatives, briefings, reports, and history entries refer to it
     * by foreign key.
     *
     * @param id   the id of the profile.
     * @param name the name that the profile shows.
     */
    protected final void profile(final UUID id, final String name) {
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name, name,"
                        + " publicly_visible) VALUES (?, 0, now(), now(), 'https://sso.example.invalid/realms/syn', ?, ?,"
                        + " ?, false)",
                id, "sub-" + id, "user-" + id, name);
    }

    /**
     * Deactivates a user profile: the shared account is closed, and the name no longer shows.
     *
     * @param id the id of the profile.
     */
    protected final void deactivate(final UUID id) {
        jdbc.update("UPDATE torg_user_profile SET closed_at = now(), purge_after = now() + interval '3 years'"
                + " WHERE id = ?", id);
    }

    /** PostgreSQL with the schema {@code dcis}; one container for every context of the test JVM. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Containers {
        private static final PostgreSQLContainer POSTGRES =
                new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine"))
                        .withInitScript("dcis-schema.sql");

        @Bean(destroyMethod = "")
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {
            return POSTGRES;
        }
    }
}
