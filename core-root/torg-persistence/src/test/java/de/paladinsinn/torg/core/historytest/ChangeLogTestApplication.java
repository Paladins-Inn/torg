/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.historytest;

import de.paladinsinn.torg.core.persistence.history.ActingProfile;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.Optional;
import java.util.UUID;

/** An application with an entity scan of its own, to which the auto-configuration adds the revisions. */
@SpringBootConfiguration
@EnableAutoConfiguration
@EntityScan(basePackageClasses = SampleObject.class)
class ChangeLogTestApplication {
    /** The user profile that acts in the test; {@code null} for a job. */
    static UUID actor;

    @Bean
    ActingProfile actingProfile() {
        return () -> Optional.ofNullable(actor);
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine"))
                .withInitScript("history-schema.sql");
    }
}
