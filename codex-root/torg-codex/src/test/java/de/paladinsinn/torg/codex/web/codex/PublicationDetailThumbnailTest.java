/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_CLASS;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_CLASS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies publication detail thumbnail markup (local {@code /covers/<id>.webp}, no fallback
 * attribute), decorative alt text, independence from sign-in/tiles, and exclusion from
 * non-publication detail pages (T024, US3).
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
@Sql(scripts = "/sql/publication-content-tiles-seed.sql", executionPhase = BEFORE_TEST_CLASS)
@Sql(scripts = "/sql/publication-content-tiles-cleanup.sql", executionPhase = AFTER_TEST_CLASS)
class PublicationDetailThumbnailTest {

    private static final String PAID_A_PATH = "/publications/pct-paid-a";
    private static final String PAID_B_PATH = "/publications/pct-paid-b";
    private static final String SPELL_PATH = "/spells/pct-free-core-spell";

    private static final RequestPostProcessor PAID_A_OWNER = user("thumb-detail-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_pct-paid-a")));

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    void publicationWithProductIdShowsDecorativeThumbnailAndScriptWhileSignedInAndOut() throws Exception {
        String expectedCover = "/covers/287803.webp";

        for (RequestPostProcessor auth : new RequestPostProcessor[] {null, PAID_A_OWNER}) {
            var req = auth == null ? get(PAID_A_PATH) : get(PAID_A_PATH).with(auth);
            String html = mockMvc.perform(req)
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            assertThat(html)
                    .contains("<div class=\"publication-thumbnail")
                    .contains("src=\"" + expectedCover + "\"")
                    .doesNotContain("data-fallback-src=")
                    .contains("alt=\"\"")
                    .contains("<script src=\"/js/publication-thumbnails.js\" defer></script>");

            int thumbIdx = html.indexOf("class=\"publication-thumbnail");
            int headerEnd = html.indexOf("</header>");
            assertThat(thumbIdx).isGreaterThan(0).isLessThan(headerEnd);
            String headerHtml = html.substring(html.indexOf("<header"), headerEnd);
            // The thumbnail stays unlinked; the only link in the header is the DriveThruRPG store link.
            assertThat(headerHtml.split("<a ", -1)).hasSize(2);
            assertThat(headerHtml).contains("<a href=\"https://www.drivethrurpg.com/product/287803\"");
        }
    }

    @Test
    void publicationWithoutProductIdShowsPlaceholderAndNonPublicationDetailShowsNoThumbnail() throws Exception {
        String noImageHtml = mockMvc.perform(get(PAID_B_PATH))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(noImageHtml)
                .contains("<div class=\"publication-thumbnail")
                .doesNotContain("publication-thumbnail-img")
                .contains("<script src=\"/js/publication-thumbnails.js\" defer></script>");

        String spellHtml = mockMvc.perform(get(SPELL_PATH))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(spellHtml)
                .doesNotContain("publication-thumbnail")
                .doesNotContain("/js/publication-thumbnails.js");
    }
}
