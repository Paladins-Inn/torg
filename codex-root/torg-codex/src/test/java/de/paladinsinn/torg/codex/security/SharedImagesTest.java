/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The shared image function inside the Codex (ADR-042): the {@code torg_image} table is created by the master
 * changelog next to the catalog schema, the image entity and the catalog entities live in one persistence unit,
 * images are readable anonymously and uploads are only accepted through the admin OIDC chain.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class SharedImagesTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 7, 7, 7};

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ImageCommand images;
    @Autowired
    private PublicationRepository publications;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void catalogAndImageEntitiesShareOnePersistenceUnit() {
        assertThat(publications.count()).isGreaterThanOrEqualTo(0);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_image", Long.class)).isNotNull();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM databasechangelog WHERE id = '2026-12-14-001-expand'", Integer.class)).isEqualTo(1);
    }

    @Test
    void anonymousVisitorsCanReadImagesWithoutASession() throws Exception {
        var image = images.upload(PNG, new ImageCaller("jane", false));

        var result = mvc.perform(get("/images/" + image.getId()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"))
                .andExpect(content().bytes(PNG))
                .andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
        mvc.perform(get("/images/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void uploadsWithoutAnAdminLoginAreRejected() throws Exception {
        var before = jdbc.queryForObject("SELECT count(*) FROM torg_image", Long.class);
        var file = new MockMultipartFile("file", "p.png", "image/png", PNG);

        // anonymous: no admin session
        var anonymous = mvc.perform(multipart("/admin/images").file(file).with(csrf())).andReturn().getResponse().getStatus();
        // a signed-in reader is not an admin either: the reader session is not honoured by the admin chain
        var reader = mvc.perform(multipart("/admin/images").file(file).with(csrf()).with(user("reader")))
                .andReturn().getResponse().getStatus();
        // the default DCIS/REST path of the shared function is not exposed by the Codex
        mvc.perform(multipart("/api/images").file(file).with(csrf()).with(user("reader")))
                .andExpect(status().is4xxClientError());

        assertThat(anonymous).isIn(302, 401, 403);
        assertThat(reader).isIn(302, 401, 403);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_image", Long.class)).isEqualTo(before);
    }
}
