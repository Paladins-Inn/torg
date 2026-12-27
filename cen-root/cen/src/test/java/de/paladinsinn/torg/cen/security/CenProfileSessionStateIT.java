/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The check of the profile state of {@code torg-security} runs in the filter chain of CEN (ADR-064, ADR-065): a web
 * session whose login made an editor of all factions and of one faction loses the editor area as soon as its profile is
 * locked or closed, the faction authority included. The profiles are synthetic and generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenProfileSessionStateIT {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private UUID profile(final boolean closed) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name, name,"
                + " publicly_visible) VALUES (?, 0, now(), now(), ?, ?, ?, 'SYN Editor', false)",
                id, ISSUER, "sub-" + id, "user-" + id);
        // The roles of the login below, which the check of the session compares with the profile (ADR-064).
        jdbc.update("INSERT INTO torg_user_profile_role (user_profile_id, role) VALUES (?, 'editor')", id);
        if (closed) {
            jdbc.update("UPDATE torg_user_profile SET closed_at = now(), purge_after = now() + interval '3 years'"
                    + " WHERE id = ?", id);
        }
        return id;
    }

    /** The session of a login that the profile was active at: editor of all factions and of synthetic-faction. */
    private static OAuth2AuthenticationToken session(final UUID profile) {
        OidcIdToken token = new OidcIdToken("syn-token", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("iss", ISSUER, "sub", "sub-" + profile));
        List<GrantedAuthority> authorities = List.of(new UserProfileAuthority(profile, true),
                new SimpleGrantedAuthority(EditorCallerFactory.ALL_FACTIONS),
                new SimpleGrantedAuthority(EditorCallerFactory.FACTION_PREFIX + "synthetic-faction"));
        return new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token), authorities, "sso");
    }

    @Test
    void anActiveProfileKeepsTheEditorArea() throws Exception {
        // there is no editor page yet (C2): the request passes the security and finds no page
        mvc.perform(get("/editor/drafts").with(authentication(session(profile(false)))))
                .andExpect(status().isNotFound());
    }

    @Test
    void aProfileClosedDuringTheSessionLosesTheEditorAreaOnTheNextRequest() throws Exception {
        mvc.perform(get("/editor/drafts").with(authentication(session(profile(true)))))
                .andExpect(status().isForbidden());
    }
}
