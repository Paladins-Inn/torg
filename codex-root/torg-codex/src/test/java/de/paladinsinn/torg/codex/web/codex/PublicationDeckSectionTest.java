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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards the publication detail page's deck section (ADR-032): decks a publication contributes to
 * are listed grouped by deck type with correct per-publication card counts, visible to an
 * anonymous reader, and without card art or card codes.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class PublicationDeckSectionTest {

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
    void publicationContributingToMultipleDeckTypesListsThemGroupedWithCardCountsEvenWhenSignedOut() throws Exception {
        String html = mockMvc.perform(get("/publications/deck-core"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Card Decks");
        assertThat(html).contains("Cosm Deck", "Drama Deck", "Destiny Deck");
        assertThat(html).contains("Core Earth - Destiny Deck", "Aysle - Cosm Deck", "Core Earth - Drama Deck");
        assertThat(html).contains("10 cards");
        assertThat(html).contains("href=\"/decks/aysle-cosm\"");
    }

    @Test
    void deckSectionNeverExposesCardArtOrCardCodes() throws Exception {
        String html = mockMvc.perform(get("/publications/deck-core"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        int sectionStart = html.indexOf("publication-decks-heading");
        assertThat(sectionStart).isGreaterThanOrEqualTo(0);
        String afterHeading = html.substring(sectionStart, Math.min(html.length(), sectionStart + 6000));
        assertThat(afterHeading).doesNotContain("/gated/", "img src", "<img");
    }

    @Test
    void publicationContributingToNoDeckOmitsTheSection() throws Exception {
        String html = mockMvc.perform(get("/publications/core-rulebook"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("publication-decks-heading");
    }
}
