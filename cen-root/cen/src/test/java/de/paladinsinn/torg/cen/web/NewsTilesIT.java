/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import de.paladinsinn.torg.cen.CenNewsData;
import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The tiles of the main page (ADR-065) with the synthetic news of {@link CenNewsData}: a tile shows its title image if
 * there is one and no empty box otherwise, it has one link to its article, and the number of SQL statements of the page
 * does not grow with the number of title images (ADR-042).
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NewsTilesIT {
    private static final Pattern TILE = Pattern.compile("<article class=\"cen-teaser .*?</article>", Pattern.DOTALL);

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManagerFactory entityManagers;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        CenNewsData.remove(jdbc);
        CenNewsData.insert(jdbc);
    }

    @AfterEach
    void remove() {
        CenNewsData.remove(jdbc);
    }

    private String page() throws Exception {
        return mvc.perform(get("/").header("Accept-Language", "en-GB")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private List<String> tiles() throws Exception {
        return TILE.matcher(page()).results().map(match -> match.group()).toList();
    }

    @Test
    void aSectionTileShowsItsTitleImageAndATileWithoutOneShowsNoBox() throws Exception {
        assertThat(tiles()).filteredOn(tile -> tile.contains("SYN-NEWS Mission Tile 1")).singleElement().asString()
                .containsSubsequence("cen-teaser-compact", "<div class=\"cen-teaser-media\" lang=\"en\">",
                        "torg-framed-image cen-teaser-image", "alt=\"" + CenNewsData.TILE_ALT + "\"",
                        "<span class=\"cen-kind\">Mission</span>", "<time datetime=", "<h3", "cen-teaser-text");
        assertThat(tiles()).filteredOn(tile -> tile.contains("SYN-NEWS Mission Tile 3")).singleElement().asString()
                .contains("<time datetime=", "cen-teaser-text")
                .doesNotContain("cen-teaser-media", "torg-framed-image", "<img");
    }

    @Test
    void everyTileHasOneLinkToItsArticle() throws Exception {
        assertThat(tiles()).hasSize(CenNewsData.DECISION_POINTS + CenNewsData.SECTIONS + 2 * (CenNewsData.TILES - 1))
                .allSatisfy(tile -> assertThat(tile.split("href=\"/news/", -1)).hasSize(2));
    }

    @Test
    void theNumberOfStatementsDoesNotGrowWithTheTitleImages() throws Exception {
        jdbc.update("UPDATE cen_article SET title_image_id = NULL WHERE id::text LIKE ?", CenNewsData.ID_PREFIX + "%");
        jdbc.update("DELETE FROM cen_article_image WHERE article_id::text LIKE ?", CenNewsData.ID_PREFIX + "%");
        page();
        long without = statements();
        List<UUID> images = jdbc.queryForList("SELECT id FROM torg_image WHERE id::text LIKE ? ORDER BY id",
                UUID.class, CenNewsData.ID_PREFIX + "%");
        CenNewsData.titleImage(jdbc, CenNewsData.article(1), images.getFirst());
        long one = statements();
        for (int number = 2; number < CenNewsData.DECISION_POINTS + CenNewsData.SECTIONS + 1; number++) {
            CenNewsData.titleImage(jdbc, CenNewsData.article(number), images.get(number - 1));
            jdbc.update("UPDATE cen_article_variant SET teaser = ? WHERE article_id = ?",
                    "SYN-NEWS ![inline](image:" + images.get(number - 1) + ")", CenNewsData.article(number));
        }
        long many = statements();

        assertThat(images).hasSizeGreaterThan(CenNewsData.DECISION_POINTS + CenNewsData.SECTIONS - 1);
        assertThat(tiles()).filteredOn(tile -> tile.contains("alt=\"inline\"")).hasSizeGreaterThan(5);
        assertThat(one).isEqualTo(without + 1);
        assertThat(many).isEqualTo(one);
    }

    private long statements() throws Exception {
        Statistics statistics = entityManagers.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            page();
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }
}
