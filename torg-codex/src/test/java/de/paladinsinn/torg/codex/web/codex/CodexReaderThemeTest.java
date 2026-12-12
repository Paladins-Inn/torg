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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guards the ADR-029 reader theme shell: favicon, brand logo, skip link, sidebar navigation
 * landmark, and the removal of flat Bootstrap surface utilities that would otherwise paint over
 * the marble/parchment textures.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class CodexReaderThemeTest {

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
    void homePageRendersTexturedShellWithFaviconLogoSkipLinkAndSidebarNav() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();

        String html = response.getContentAsString();

        assertThat(html).contains(
                "<link rel=\"icon\" href=\"/themes/codex/img/favicon.ico\"",
                "<link rel=\"stylesheet\" href=\"/themes/codex/codex.css\">",
                "<img src=\"/themes/codex/img/torg_logo.webp\" alt=\"Torg Codex\"",
                "class=\"codex-skip-link visually-hidden-focusable\" href=\"#codex-main\"",
                "id=\"codex-main\"");

        assertThat(html).contains("<nav aria-label=\"Main navigation\"");
    }

    @Test
    void offcanvasSidebarCloseButtonTargetsTheSidebarSoBootstrapCanDismissIt() throws Exception {
        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(html).contains("id=\"codexSidebar\"");

        // The sidebar is styled with the responsive "offcanvas-lg" class, not the plain
        // "offcanvas" class Bootstrap's dismiss handler falls back to via closest(".offcanvas")
        // when no data-bs-target is given, so the close button must name its target explicitly.
        int closeButtonStart = html.indexOf("btn-close");
        assertThat(closeButtonStart).isGreaterThanOrEqualTo(0);
        int closeButtonEnd = html.indexOf("</button>", closeButtonStart);
        String closeButtonTag = html.substring(closeButtonStart, closeButtonEnd);
        assertThat(closeButtonTag).contains("data-bs-dismiss=\"offcanvas\"", "data-bs-target=\"#codexSidebar\"");
    }

    @Test
    void homePageDoesNotUseFlatBootstrapSurfaceUtilitiesOverTexturedPanels() throws Exception {
        String html = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(html).doesNotContain("bg-white", "table-light", "class=\"nav-link dropdown-toggle");
    }
}
