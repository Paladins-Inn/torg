/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.grafana.LgtmStackContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {
  
  /**
   * One telemetry sink per test JVM: every distinct Spring test context would otherwise start its own heavy
   * LGTM stack, which exhausts rootless container runtimes in combined runs. PostgreSQL stays per context.
   */
  private static final LgtmStackContainer SHARED_LGTM =
      new LgtmStackContainer(DockerImageName.parse("grafana/otel-lgtm:latest"));

  @Bean(destroyMethod = "")
  @ServiceConnection
  LgtmStackContainer grafanaLgtmContainer() {
    return SHARED_LGTM;
  }
  
  @Bean
  @ServiceConnection
  PostgreSQLContainer postgresContainer() {
    return new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine"))
        // The schema codex (ADR-047): the database updater creates it in the cluster, the init script here.
        .withInitScript("codex-schema.sql");
  }
  
}
