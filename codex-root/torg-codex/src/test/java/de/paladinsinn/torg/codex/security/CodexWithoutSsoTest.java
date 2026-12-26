/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The Torg Codex without the profile {@code sso} (ADR-064): no OIDC sign-in, no user profiles, no profile pages, and
 * closed admin surfaces, while reading anonymously stays as before. The reader sign-in with the DriveThruRPG key is
 * tested by the reader suites, which run without the profile {@code sso} as well.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CodexWithoutSsoTest {
    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void theUserProfilesAreOff() {
        assertThat(context.getBeanProvider(UserProfileQuery.class).getIfAvailable()).isNull();
    }

    @Test
    void theAdminSurfacesStayClosed() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/oauth2/authorization/sso")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/system-information").with(user("reader").roles("ADMIN")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/catalog/spells")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/user-profile/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void readingWithoutASignInWorksAsBeforeAndOffersNoAccountSignIn() throws Exception {
        String login = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertThat(login).doesNotContain("codex-sso-sign-in", "/user-profile", "codex-admin-menu");
        assertThat(mvc.perform(get("/user-profile/me")).andReturn().getResponse().getStatus()).isIn(302, 404);
    }
}
