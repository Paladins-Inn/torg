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
 * anonymous reader, and without card art or card codes. It uses the synthetic decks of {@code codex-data-test}
 * (ADR-047).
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
        String html = mockMvc.perform(get("/publications/syn-deck-core"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Card Decks");
        assertThat(html).contains("Cosm Deck", "Drama Deck", "Destiny Deck");
        assertThat(html).contains("SYN Destiny Deck", "SYN Cosm Deck", "SYN Drama Deck");
        assertThat(html).contains("3 cards");
        assertThat(html).contains("href=\"/decks/syn-cosm-deck\"");
    }

    @Test
    void deckSectionNeverExposesCardArtOrCardCodes() throws Exception {
        String html = mockMvc.perform(get("/publications/syn-deck-core"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        int sectionStart = html.indexOf("publication-decks-heading");
        assertThat(sectionStart).isGreaterThanOrEqualTo(0);
        String afterHeading = html.substring(sectionStart, Math.min(html.length(), sectionStart + 6000));
        assertThat(afterHeading).doesNotContain("/gated/", "img src", "<img");
    }

    @Test
    void publicationContributingToNoDeckOmitsTheSection() throws Exception {
        String html = mockMvc.perform(get("/publications/syn-third-product"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).doesNotContain("publication-decks-heading");
    }
}
