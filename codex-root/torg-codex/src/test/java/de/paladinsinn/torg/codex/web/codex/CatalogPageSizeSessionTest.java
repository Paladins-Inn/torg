/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.core.application.paging.PageSize;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The page-size choice of catalog tables through the full web stack (ADR-021, ADR-027): reading creates no session,
 * a valid choice is stored in the session and applies to every catalog area, and an invalid value changes nothing.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CatalogPageSizeSessionTest {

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
    void readingWithoutSizeChoiceCreatesNoSession() throws Exception {
        for (String path : new String[]{"/perks", "/spells", "/publications"}) {
            var request = mockMvc.perform(get(path).param("page", "2"))
                    .andExpect(status().isOk())
                    .andReturn().getRequest();

            assertThat(request.getSession(false)).as("session after %s", path).isNull();
        }
    }

    @Test
    void invalidSizeCreatesNoSession() throws Exception {
        var request = mockMvc.perform(get("/perks").param("size", "17"))
                .andExpect(status().isOk())
                .andReturn().getRequest();

        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void sizeChoiceIsKeptInTheSessionForAllCategories() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(get("/perks").param("size", "150").session(session)).andExpect(status().isOk());
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("150");

        mockMvc.perform(get("/spells").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/publications").param("size", "17").session(session)).andExpect(status().isOk());
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("150");

        mockMvc.perform(get("/spells").param("size", "all").session(session)).andExpect(status().isOk());
        assertThat(session.getAttribute(PageSize.SESSION_ATTRIBUTE)).isEqualTo("all");
    }
}
