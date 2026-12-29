/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Locale;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The article pages of the UI (ADR-054): public, in the language of the session with English as the default, with the
 * shared article fragment, and linked from the footer.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class ArticleWebIT {
    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    }

    @Test
    void theImprintIsPublicAndEnglishByDefault() throws Exception {
        mockMvc.perform(get("/articles/imprint").locale(Locale.ENGLISH))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<article class=\"dcis-article card")))
                .andExpect(content().string(containsString("<h1 class=\"h2 mb-0\">Imprint</h1>")))
                .andExpect(content().string(containsString("Information conforming")));
    }

    @Test
    void theGermanVariantIsShownForAGermanSession() throws Exception {
        mockMvc.perform(get("/articles/imprint").locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h1 class=\"h2 mb-0\">Impressum</h1>")))
                .andExpect(content().string(not(containsString("Information conforming"))));
    }

    @Test
    void aLanguageWithoutVariantFallsBackToEnglish() throws Exception {
        mockMvc.perform(get("/articles/imprint").locale(Locale.FRENCH))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Information conforming")));
    }

    @Test
    void theArticleAboutIsPublicInEveryLanguage() throws Exception {
        for (var title : Map.of(Locale.ENGLISH, "About the DCIS", Locale.GERMAN, "Über das DCIS",
                Locale.FRENCH, "À propos du DCIS", Locale.forLanguageTag("es"), "Acerca del DCIS").entrySet()) {
            mockMvc.perform(get("/articles/about").locale(title.getKey()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("<h1 class=\"h2 mb-0\">" + title.getValue() + "</h1>")));
        }
    }

    @Test
    void anUnknownArticleAnswersNotFound() throws Exception {
        mockMvc.perform(get("/articles/no-such-article").locale(Locale.ENGLISH))
                .andExpect(Notices.notFound());
    }

    @Test
    void theFooterLinksTheImprint() throws Exception {
        mockMvc.perform(get("/articles/imprint").locale(Locale.ENGLISH))
                .andExpect(content().string(containsString("href=\"/articles/imprint\"")));
    }
}
