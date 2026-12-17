/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * The containers of a Spring test context: PostgreSQL only. The tests start no telemetry backend, because the
 * application exports no OTLP data (application.yaml), and MetricsExportConfigurationTest checks that without one.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgresContainer() {
    return new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine"))
        // The schema codex (ADR-047): the database updater creates it in the cluster, the init script here.
        .withInitScript("codex-schema.sql");
  }
  
}
