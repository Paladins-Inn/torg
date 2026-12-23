/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.data;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Shared base of the persistence integration tests of {@code codex-data} (ADR-050): all subclasses share one Spring
 * context and one PostgreSQL container per test JVM. The schema comes from the Liquibase changelogs of
 * {@code codex-data-schema} (profile {@code test}).
 *
 * <p>Every subclass works on data of its own: it creates its entities with unique names or ids and does not rely on
 * the rows of other tests, because the database is shared and not reset between the classes.
 */
@SpringBootTest
@ActiveProfiles("test")
public abstract class CodexDataPersistenceTestSupport {

    /** Started once for the whole test JVM; Testcontainers stops it when the JVM ends. */
    @ServiceConnection
    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine")
            .withCopyFileToContainer(MountableFile.forClasspathResource("codex-schema.sql"),
                    "/docker-entrypoint-initdb.d/codex-schema.sql");

    static {
        POSTGRES.start();
    }
}
