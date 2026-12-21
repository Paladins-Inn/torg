/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.content.imagetest.ImagesTestApplication;
import de.paladinsinn.torg.core.content.imagetest.ProbeEntity;
import de.paladinsinn.torg.core.content.imagetest.ProbeRepository;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.EntityType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Applies the torg-images Liquibase changelog to PostgreSQL, validates the JPA mapping against it
 * ({@code ddl-auto=validate}) and runs the image function end to end, next to an entity of the application.
 */
@Testcontainers
@SpringBootTest(classes = ImagesTestApplication.class, properties = "torg.images.upload-path=/admin/images")
@AutoConfigureMockMvc
class TorgImagesIT {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3};

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:19-alpine");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ImageCommand command;
    @Autowired
    private ImageQuery query;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private ProbeRepository probes;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void applicationAndImageEntitiesAreBothMapped() {
        Set<String> entities = entityManagerFactory.getMetamodel().getEntities().stream()
                .map(EntityType::getName).collect(Collectors.toSet());

        assertThat(entities).containsExactlyInAnyOrder("ImageEntity", "ProbeEntity");
        probes.save(new ProbeEntity(1L));
        assertThat(probes.findById(1L)).isPresent();
    }

    @Test
    void liquibaseCreatedTheImageTableWithABinaryColumn() {
        assertThat(jdbc.queryForObject(
                "SELECT data_type FROM information_schema.columns WHERE table_name = 'torg_image' AND column_name = 'data'",
                String.class)).isEqualTo("bytea");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM databasechangelog WHERE id = '2026-12-14-001-expand' AND author = 'paladins-inn'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void imagesAreStoredAndServedByteForByte() throws Exception {
        var location = mvc.perform(multipart("/admin/images").file(new MockMultipartFile("file", "p.png", "image/png", PNG))
                        .principal(new TestingAuthenticationToken("jane", "n/a", "ROLE_PLAYER")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("http://localhost/images/")))
                .andReturn().getResponse().getHeader("Location");
        var id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));

        mvc.perform(get("/images/" + id))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(PNG));
        var stored = query.findById(id).orElseThrow();
        assertThat(stored.getOwner()).isEqualTo("jane");
        assertThat(stored.getSize()).isEqualTo(PNG.length);
        assertThat(stored.getSha256()).hasSize(64);
        assertThat(jdbc.queryForObject("SELECT size_bytes FROM torg_image WHERE id = ?", Long.class, id))
                .isEqualTo(PNG.length);
    }

    @Test
    void deletedImagesAreGone() throws Exception {
        var image = command.upload(PNG, new ImageCaller("jane", false));
        command.delete(image.getId(), new ImageCaller("jane", false));

        mvc.perform(get("/images/" + image.getId())).andExpect(status().isNotFound());
    }

    @Test
    void theUploadPathFollowsTheProperty() throws Exception {
        mvc.perform(multipart("/api/images").file(new MockMultipartFile("file", "p.png", "image/png", PNG))
                        .principal(new TestingAuthenticationToken("jane", "n/a", "ROLE_PLAYER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidUploadsAreRejected() throws Exception {
        mvc.perform(multipart("/admin/images").file(new MockMultipartFile("file", "x.svg", "image/svg+xml", "<svg/>".getBytes()))
                        .principal(new TestingAuthenticationToken("jane", "n/a", "ROLE_PLAYER")))
                .andExpect(status().isBadRequest());
    }
}
