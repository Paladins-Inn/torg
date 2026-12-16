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
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.yaml.snakeyaml.Yaml;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards {@link DeckDownloadController} (ADR-032) against the synthetic decks of {@code codex-data-test} (ADR-047):
 * correct headers for all three formats, a valid SDF manifest, and {@code 403}/{@code 404} for a
 * denied or unknown deck.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class DeckArchiveDownloadTest {

    private static final RequestPostProcessor AYSLE_CORE_OWNER = user("deck-download-owner")
            .authorities(List.of(new SimpleGrantedAuthority("ROLE_syn-deck-core")));

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
    }

    private MockHttpServletResponse download(final String path, final RequestPostProcessor auth) throws Exception {
        var request = auth == null ? get(path) : get(path).with(auth);
        MvcResult started = mockMvc.perform(request).andExpect(request().asyncStarted()).andReturn();
        return mockMvc.perform(asyncDispatch(started)).andExpect(status().isOk()).andReturn().getResponse();
    }

    @Test
    void ownerDownloadsTheWebpZipWithCorrectHeadersAndOnlyOwnedCards() throws Exception {
        MockHttpServletResponse response = download("/decks/syn-cosm-deck/cards-webp.zip", AYSLE_CORE_OWNER);

        assertThat(response.getContentType()).isEqualTo("application/zip");
        assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"torg-codex-syn-cosm-deck-webp.zip\"");
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(response.getHeader(HttpHeaders.CONTENT_LENGTH)).isNull();

        List<String> entryNames = entryNamesOf(response.getContentAsByteArray());
        assertThat(entryNames).contains("syn-cosm-deck/01.webp", "syn-cosm-deck/back-syn-deck-core.webp", "README.txt");
        assertThat(entryNames).noneMatch(name -> name.contains("04.webp") || name.contains("syn01"));
    }

    @Test
    void ownerDownloadsTheJpgZipWithTheJpgFilenameSuffixAndOnlyJpgEntries() throws Exception {
        MockHttpServletResponse response = download("/decks/syn-cosm-deck/cards-jpg.zip", AYSLE_CORE_OWNER);

        assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"torg-codex-syn-cosm-deck-jpg.zip\"");
        List<String> entryNames = entryNamesOf(response.getContentAsByteArray());
        assertThat(entryNames).contains("syn-cosm-deck/01.jpg");
        assertThat(entryNames).noneMatch(name -> name.endsWith(".webp"));
    }

    @Test
    void ownerDownloadsAValidFoundrySdfArchive() throws Exception {
        MockHttpServletResponse response = download("/decks/syn-cosm-deck/foundry-sdf.zip", AYSLE_CORE_OWNER);

        assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"torg-codex-syn-cosm-deck-foundry-sdf.zip\"");

        String deckYaml = null;
        List<String> entryNames;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            entryNames = new java.util.ArrayList<>();
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entryNames.add(entry.getName());
                if ("deck.yaml".equals(entry.getName())) {
                    deckYaml = new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                }
            }
        }
        assertThat(entryNames).contains("deck.yaml", "images/01.webp", "images/back.webp");
        assertThat(deckYaml).isNotNull();

        Yaml yaml = new Yaml();
        List<Object> documents = new java.util.ArrayList<>();
        for (Object document : yaml.loadAll(deckYaml)) {
            documents.add(document);
        }
        assertThat(documents).isNotEmpty();
        for (Object document : documents) {
            @SuppressWarnings("unchecked")
            Map<String, Object> card = (Map<String, Object>) document;
            assertThat(card).containsKeys("name", "sdfv", "img", "back", "qty");
        }
    }

    @Test
    void readerOwningNoneOfTheSourcePublicationsIsForbiddenWithAnEmptyBody() throws Exception {
        RequestPostProcessor stranger = user("deck-download-stranger")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_sourcebook-tharkold")));
        mockMvc.perform(get("/decks/syn-cosm-deck/cards-webp.zip").with(stranger))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void unknownDeckSlugIsNotFound() throws Exception {
        mockMvc.perform(get("/decks/no-such-deck/cards-webp.zip").with(AYSLE_CORE_OWNER))
                .andExpect(status().isNotFound());
    }

    private List<String> entryNamesOf(final byte[] zipBytes) throws Exception {
        List<String> names = new java.util.ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                names.add(entry.getName());
            }
        }
        return names;
    }
}
