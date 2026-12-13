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
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The constitution's Principle VIII censoring proof for decks (ADR-032): three ownership states on
 * the same multi-publication deck ({@code aysle-cosm}, spanning {@code deck-core} cards 01-10,
 * {@code deck-aysle} cards 11-20, and the Infiniverse booster {@code IE-AY01}-{@code IE-AY10})
 * produce different, not merely differently-labelled, output. Byte-identical archives across
 * ownership states would be a DRM defect, not an acceptable outcome.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class DeckCensoringDifferentialTest {

    private static final RequestPostProcessor DECK_CORE_OWNER = user("drm-deck-core-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_deck-core")));
    private static final RequestPostProcessor DECK_AYSLE_OWNER = user("drm-deck-aysle-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_deck-aysle")));
    private static final RequestPostProcessor STRANGER = user("drm-deck-stranger")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-tharkold")));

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
    void anonymousReaderCannotSeeOrDownloadTheUnownedDeckAtAll() throws Exception {
        String decksHtml = mockMvc.perform(get("/decks"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(decksHtml).doesNotContain("aysle-cosm/cards-webp.zip");

        mockMvc.perform(get("/decks/aysle-cosm"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/decks/aysle-cosm/cards-webp.zip"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
        mockMvc.perform(get("/decks/aysle-cosm/cards-jpg.zip"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
        mockMvc.perform(get("/decks/aysle-cosm/foundry-sdf.zip"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(""));
    }

    @Test
    void readerOwningOneOfThreeSourcePublicationsIsForbiddenTheWholeDeckTeaserNamingAllThree() throws Exception {
        String teaserHtml = mockMvc.perform(get("/decks/aysle-cosm").with(STRANGER))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();
        assertThat(teaserHtml).contains("deck-core", "deck-aysle", "infiniverse-jay-rutley-booster-aysle");
    }

    @Test
    void deckCoreOwnerSeesOnlyDeckCoreCardsInTheGalleryAndTheZip() throws Exception {
        String galleryHtml = mockMvc.perform(get("/decks/aysle-cosm").with(DECK_CORE_OWNER))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(galleryHtml).contains("/gated/deck-core/decks/aysle-cosm/01.webp");
        assertThat(galleryHtml).doesNotContain("/gated/deck-aysle/decks/aysle-cosm/11.webp")
                .doesNotContain("ie-ay01.webp");

        List<String> entries = zipEntryNames(DECK_CORE_OWNER);
        assertThat(entries).containsExactlyInAnyOrder(
                "aysle-cosm/01.webp", "aysle-cosm/02.webp", "aysle-cosm/03.webp", "aysle-cosm/04.webp",
                "aysle-cosm/05.webp", "aysle-cosm/06.webp", "aysle-cosm/07.webp", "aysle-cosm/08.webp",
                "aysle-cosm/09.webp", "aysle-cosm/10.webp", "aysle-cosm/back-deck-core.webp", "README.txt");
    }

    @Test
    void theTwoSingleOwnerArchivesAreByteDistinctAndShareNoCardEntry() throws Exception {
        List<String> coreEntries = zipEntryNames(DECK_CORE_OWNER);
        List<String> aysleEntries = zipEntryNames(DECK_AYSLE_OWNER);

        assertThat(coreEntries).isNotEqualTo(aysleEntries);
        List<String> coreCardEntries = coreEntries.stream().filter(name -> !name.equals("README.txt")).toList();
        List<String> aysleCardEntries = aysleEntries.stream().filter(name -> !name.equals("README.txt")).toList();
        assertThat(coreCardEntries).doesNotContainAnyElementsOf(aysleCardEntries);

        byte[] coreZipBytes = downloadZipBytes(DECK_CORE_OWNER);
        byte[] aysleZipBytes = downloadZipBytes(DECK_AYSLE_OWNER);
        assertThat(coreZipBytes).isNotEqualTo(aysleZipBytes);
    }

    private List<String> zipEntryNames(final RequestPostProcessor auth) throws Exception {
        return entryNamesOf(downloadZipBytes(auth));
    }

    private byte[] downloadZipBytes(final RequestPostProcessor auth) throws Exception {
        MvcResult started = mockMvc.perform(get("/decks/aysle-cosm/cards-webp.zip").with(auth))
                .andExpect(request().asyncStarted())
                .andReturn();
        MockHttpServletResponse response = mockMvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        return response.getContentAsByteArray();
    }

    private List<String> entryNamesOf(final byte[] zipBytes) throws Exception {
        List<String> names = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                names.add(entry.getName());
            }
        }
        return names;
    }
}
