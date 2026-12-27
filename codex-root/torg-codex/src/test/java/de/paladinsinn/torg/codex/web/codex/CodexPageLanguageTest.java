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

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The language of the pages of the Torg Codex (A11Y-14, WCAG 3.1.1 and 3.1.2): an article page has the language of the
 * article variant that it shows, also in a fallback language; the other pages have the language of the UI, English.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CodexPageLanguageTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    }

    @Test
    void theGermanImprintHasTheLanguageGerman() throws Exception {
        String html = page("/articles/imprint?lang=de", Locale.ENGLISH);

        assertThat(html).contains("<html lang=\"de\">", "class=\"torg-article-content\" lang=\"de\"",
                "<div class=\"torg-article-title\" lang=\"de\"><h1 class=\"h2 mb-0\">Impressum</h1>");
    }

    @Test
    void anArticleInAFallbackLanguageHasTheLanguageOfTheShownVariant() throws Exception {
        String html = page("/articles/changelog", Locale.GERMAN);

        assertThat(html).contains("torg-article-notice", "<html lang=\"en\">",
                "class=\"torg-article-content\" lang=\"en\"");
    }

    @Test
    void theOtherPagesHaveTheLanguageOfTheUi() throws Exception {
        assertThat(page("/", Locale.GERMAN)).contains("<html lang=\"en\">");
    }

    private String page(final String path, final Locale locale) throws Exception {
        return mockMvc.perform(get(path).locale(locale))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
