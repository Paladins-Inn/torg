/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL for the test of the read-only pool (ADR-049). The URL of the read-only pool is the URL of the container
 * with another {@code ApplicationName}, so that a statement shows which pool ran it. A test container has no host
 * {@code -rw}, so the pool needs the explicit URL.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ReadOnlyPoolTestConfiguration {
    /** The application name of the connections of the read-only pool. */
    public static final String READ_ONLY_APPLICATION = "dcis-read-only-pool";

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:19-alpine")).withInitScript("dcis-schema.sql");

    @Bean(destroyMethod = "")
    @ServiceConnection
    PostgreSQLContainer readOnlyPoolPostgresContainer() {
        return POSTGRES;
    }

    /**
     * @return the URL of the read-only pool. It starts the container, because the post processor of the read-only pool
     *         reads the property early, before the container bean starts.
     */
    public static String readOnlyUrl() {
        POSTGRES.start();
        return POSTGRES.getJdbcUrl() + "&ApplicationName=" + READ_ONLY_APPLICATION;
    }
}
