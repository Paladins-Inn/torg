/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.content.imagetest.ImagesTestApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The one Spring context with its PostgreSQL container for all integration tests of the image function (ADR-050).
 * Spring starts the container with the context and keeps it as long as the cached context, so it has no
 * {@code @Container}, which would stop it after the first test class.
 */
@SpringBootTest(classes = ImagesTestApplication.class, properties = "torg.images.upload-path=/admin/images")
@AutoConfigureMockMvc
abstract class ImagesTestSupport {
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");
}
