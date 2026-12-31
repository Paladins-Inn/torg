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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The sitemap and the robots rules of the DCIS (ADR-069): public without a session, the same for a signed-in user,
 * without a user profile, a briefing, a debrief, a report, or an arbitration, and without a language cookie.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class SitemapWebIT {
    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).apply(springSecurity()).build();
    }

    @Test
    void theSitemapIsPublicAndTheSameForASignedInUser() throws Exception {
        String anonymous = mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn().getResponse().getContentAsString();
        String signedIn = mockMvc.perform(get("/sitemap.xml").with(user("orga").roles("ORGA", "ADMIN", "JUDGE")))
                .andReturn().getResponse().getContentAsString();

        assertThat(signedIn).isEqualTo(anonymous);
        assertThat(anonymous).contains("<loc>http://localhost/</loc>", "<loc>http://localhost/operative</loc>",
                        "<loc>http://localhost/factions/delphi-council</loc>",
                        "<loc>http://localhost/history/timeline</loc>",
                        "<loc>http://localhost/articles/imprint?lang=de</loc>")
                .doesNotContain("/user-profile", "/briefings", "/debriefs", "/reports", "/arbitration", "/api/");
    }

    @Test
    void robotsTxtIsPublicAndKeepsCrawlersAwayFromTheProfilesAndTheApi() throws Exception {
        assertThat(mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andReturn().getResponse().getContentAsString())
                .contains("Disallow: /api/", "Disallow: /user-profile", "Disallow: /oauth2/", "Disallow: /login",
                        "Sitemap: http://localhost/sitemap.xml");
    }
}
