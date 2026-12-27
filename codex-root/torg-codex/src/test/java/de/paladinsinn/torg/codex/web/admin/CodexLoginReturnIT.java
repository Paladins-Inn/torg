/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The page of origin of the OIDC sign-in of the Torg Codex (ADR-025, ADR-064): the sign-in link of a reader page names
 * the page, the sign-in returns to it, an explicit page wins over a saved protected page, an invalid page is ignored,
 * and without a page every user lands on the start page. {@code /admin} leads an admin to the list of the user
 * profiles and an editor to the catalog.
 */
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class CodexLoginReturnIT extends EditorialTestSupport {
    private static final String START = "/admin/oauth2/authorization/sso";

    private final WebApplicationContext context;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String landing(final String start, final MockHttpSession session, final String subject,
                           final List<String> roles) throws Exception {
        return signInFrom(mvc, start, session, subject, roles).getResponse().getRedirectedUrl();
    }

    @Test
    void theSignInLinkOfAReaderPageNamesThePage() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + START + "?returnTo=%2F\"")));
    }

    @Test
    void theSignInReturnsToThePageOfOrigin() throws Exception {
        assertThat(landing(START + "?returnTo=%2Fspells%3Fpage%3D2", null, "return-admin", List.of(ADMIN)))
                .isEqualTo("/spells?page=2");
        assertThat(landing(START + "?returnTo=%2F", null, "return-plain", List.of())).isEqualTo("/");
    }

    @Test
    void anInvalidPageOfOriginIsIgnored() throws Exception {
        for (String attack : List.of("%2F%2Fevil.example", "https%3A%2F%2Fevil.example", "%2F%5Cevil.example",
                "%2F%252F%252Fevil", "javascript%3Aalert(1)", "%2Fapi%2Fspells", "%2Fadmin%2Flogin%2Foauth2%2Fcode%2Fsso")) {
            assertThat(landing(START + "?returnTo=" + attack, null, "return-attack", List.of(ADMIN)))
                    .as(attack).isEqualTo("/");
        }
    }

    @Test
    void anExplicitPageWinsOverTheSavedProtectedPage() throws Exception {
        var saved = mvc.perform(get("/admin/catalog/spells")).andExpect(redirectedUrl(START)).andReturn();
        var session = (MockHttpSession) saved.getRequest().getSession(false);
        assertThat(landing(START + "?returnTo=%2Fperks", session, "return-chief", List.of(CHIEF)))
                .isEqualTo("/perks");

        var protectedPage = mvc.perform(get("/admin/catalog/perks")).andExpect(redirectedUrl(START)).andReturn();
        assertThat(landing(START, (MockHttpSession) protectedPage.getRequest().getSession(false), "return-chief",
                List.of(CHIEF))).contains("/admin/catalog/perks");
    }

    @Test
    void withoutAPageOfOriginEveryUserLandsOnTheStartPage() throws Exception {
        assertThat(landing(START, null, "return-home-admin", List.of(ADMIN))).isEqualTo("/");
        assertThat(landing(START, null, "return-home-chief", List.of(CHIEF))).isEqualTo("/");
        assertThat(landing(START, null, "return-home-editor", List.of(editorRole("core-rulebook")))).isEqualTo("/");
        assertThat(landing(START, null, "return-home-plain", List.of())).isEqualTo("/");
    }

    @Test
    void theHomeOfTheAdminSurfaceLeadsAnAdminToTheProfilesAndAnEditorToTheCatalog() throws Exception {
        MockHttpSession admin = browserLogin(mvc, "return-surface-admin", List.of(ADMIN));
        MockHttpSession chief = browserLogin(mvc, "return-surface-chief", List.of(CHIEF));
        MockHttpSession plain = browserLogin(mvc, "return-surface-plain", List.of());

        mvc.perform(get("/admin").session(admin)).andExpect(redirectedUrl("/user-profile"));
        mvc.perform(get("/admin/").session(admin)).andExpect(redirectedUrl("/user-profile"));
        mvc.perform(get("/admin").session(chief)).andExpect(redirectedUrl("/admin/catalog/spells"));
        mvc.perform(get("/admin").session(plain)).andExpect(status().isForbidden());
        // The home opens for an admin, the rest of the editorial pages does not.
        mvc.perform(get("/admin/catalog/spells").session(admin)).andExpect(status().isForbidden());
    }
}
