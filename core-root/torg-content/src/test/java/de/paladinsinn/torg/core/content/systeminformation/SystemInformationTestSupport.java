/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.systeminformation;

import de.paladinsinn.torg.core.content.systeminformationtest.SystemInformationTestApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The one Spring context with its PostgreSQL container for all integration tests of the system information (ADR-050).
 * Spring starts the container with the context and keeps it as long as the cached context, so it has no
 * {@code @Container}, which would stop it after the first test class. Each test class empties the tables before each
 * test.
 */
@SpringBootTest(classes = SystemInformationTestApplication.class, properties = {
        "torg.system-information.enabled=true",
        "torg.system-information.api-path=/admin/api/system-information",
        "torg.system-information.admin-authority=ROLE_SYSTEM_ADMIN",
        "spring.liquibase.change-log=classpath:db/changelog/system-information-test-master.yaml"})
@AutoConfigureMockMvc
abstract class SystemInformationTestSupport {
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");
}
