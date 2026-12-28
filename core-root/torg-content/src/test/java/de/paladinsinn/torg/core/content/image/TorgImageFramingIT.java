/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.image;

import de.paladinsinn.torg.core.application.image.ImageCaller;
import de.paladinsinn.torg.core.application.image.ImageCommand;
import de.paladinsinn.torg.core.application.image.ImageQuery;
import de.paladinsinn.torg.core.domain.image.ImageFraming;
import de.paladinsinn.torg.core.domain.image.ImageFramingMode;
import de.paladinsinn.torg.core.content.imagetest.ImagesTestApplication;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The size and the framing of an image in PostgreSQL (ADR-042): the expand changeset adds nullable columns, an upload
 * stores the size from the header, and a framing is stored and read back without touching the image.
 */
@Testcontainers
@SpringBootTest(classes = ImagesTestApplication.class)
@AutoConfigureMockMvc
class TorgImageFramingIT {
    /** A synthetic PNG image of one pixel. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFBQIAX8jx0gAAAABJRU5ErkJggg==");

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
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManagerFactory entityManagers;

    @Test
    void theFramingColumnsAreNullable() {
        assertThat(jdbc.queryForList("SELECT column_name FROM information_schema.columns WHERE table_name = 'torg_image'"
                + " AND is_nullable = 'YES'", String.class)).contains("width", "height", "framing_mode", "focal_x",
                "focal_y", "crop_x", "crop_y", "crop_width", "crop_height");
    }

    @Test
    void anUploadStoresTheSizeAndAFramingIsStoredWithoutChangingTheImage() throws Exception {
        var caller = new ImageCaller("jane", false);
        var image = command.upload(PNG, caller);
        assertThat(image.getWidth()).isEqualTo(1);
        assertThat(image.getHeight()).isEqualTo(1);
        assertThat(query.findById(image.getId()).orElseThrow().getFraming()).isNull();
        mvc.perform(get("/images/" + image.getId() + "/framing")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("FOCAL_POINT")).andExpect(jsonPath("$.focalX").value(0.5))
                .andExpect(jsonPath("$.width").value(1));

        var framing = ImageFraming.of(ImageFramingMode.FRAME, 0.25, 0.75, 0.1, 0.2, 0.5, 0.4);
        command.frame(image.getId(), framing, caller);

        var stored = query.findById(image.getId()).orElseThrow();
        assertThat(stored.getFraming()).isEqualTo(framing);
        assertThat(stored.getData()).isEqualTo(PNG);
        assertThat(stored.getSha256()).isEqualTo(image.getSha256());
        mvc.perform(get("/images/" + image.getId() + "/framing")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("FRAME")).andExpect(jsonPath("$.cropWidth").value(0.5));

        command.frame(image.getId(), null, caller);
        assertThat(query.findById(image.getId()).orElseThrow().getFraming()).isNull();
    }

    @Test
    void theDetailsHoldTheSizeAndTheFramingWithoutTheData() {
        var caller = new ImageCaller("jane", false);
        var image = command.upload(PNG, caller);
        assertThat(query.findDetails(image.getId()).orElseThrow().getFraming()).isNull();
        var framing = ImageFraming.of(ImageFramingMode.FRAME, 0.25, 0.75, 0.1, 0.2, 0.5, 0.4);
        command.frame(image.getId(), framing, caller);

        var details = query.findDetails(image.getId()).orElseThrow();

        assertThat(details.getId()).isEqualTo(image.getId());
        assertThat(details.getWidth()).isEqualTo(1);
        assertThat(details.getHeight()).isEqualTo(1);
        assertThat(details.getFraming()).isEqualTo(framing);
        assertThat(details.getData()).isNull();
        assertThat(query.findDetails(java.util.UUID.randomUUID())).isEmpty();
    }

    @Test
    void theDetailsOfSeveralImagesNeedOneQueryAndNoData() {
        var caller = new ImageCaller("jane", false);
        var first = command.upload(PNG, caller);
        var second = command.upload(PNG, caller);
        var framing = ImageFraming.of(ImageFramingMode.FOCAL_POINT, 0.25, 0.75, null, null, null, null);
        command.frame(second.getId(), framing, caller);
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        var details = query.findAllDetails(List.of(first.getId(), second.getId(), UUID.randomUUID()));

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        statistics.setStatisticsEnabled(false);
        assertThat(details).hasSize(2).allSatisfy(image -> assertThat(image.getData()).isNull());
        assertThat(details).filteredOn(image -> image.getId().equals(second.getId())).singleElement()
                .satisfies(image -> assertThat(image.getFraming()).isEqualTo(framing));
        assertThat(query.findAllDetails(List.of())).isEmpty();
    }

    @Test
    void theOwnerOfAllImagesOfAUserIsReplacedAndTheOtherImagesKeepTheirs() {
        var first = command.upload(PNG, new ImageCaller("syn-leaving", false));
        var second = command.upload(PNG, new ImageCaller("syn-leaving", false));
        var other = command.upload(PNG, new ImageCaller("syn-leaving-not", false));

        assertThat(command.replaceOwner("syn-leaving", "[deleted]")).isEqualTo(2);

        assertThat(query.findById(first.getId()).orElseThrow().getOwner()).isEqualTo("[deleted]");
        assertThat(query.findById(second.getId()).orElseThrow().getOwner()).isEqualTo("[deleted]");
        assertThat(query.findById(second.getId()).orElseThrow().getData()).isEqualTo(PNG);
        assertThat(query.findById(other.getId()).orElseThrow().getOwner()).isEqualTo("syn-leaving-not");
        assertThat(command.replaceOwner("syn-leaving", "[deleted]")).isZero();
    }
}
