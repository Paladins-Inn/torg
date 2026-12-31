/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web.profile;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The profile pages of {@code torg-security} in CEN with the running application (ADR-064, ADR-065): who reaches which
 * page, the parts that CEN hides, the roles that an administrator grants, the name of the profile in the banner, and the
 * end of the session with the own account. The pages themselves are tested in {@code torg-security}. The profiles are
 * synthetic and generated in the test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenProfilePagesIT {
    private static final String BASE = "/user-profile";
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final String EDITOR = "ROLE_EDITOR_synthetic-faction";
    private static final String ADMIN = "ROLE_ADMIN";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private RoleCatalogue catalogue;

    private final List<UUID> created = new ArrayList<>();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach
    void removeProfiles() {
        created.forEach(id -> jdbc.update("DELETE FROM torg_user_profile WHERE id = ?", id));
    }

    private UUID profile(final String name) {
        UUID id = UUID.randomUUID();
        created.add(id);
        jdbc.update("INSERT INTO torg_user_profile (id, version, created, modified, issuer, subject, user_name, name,"
                + " publicly_visible, time_zone) VALUES (?, 0, now(), now(), ?, ?, ?, ?, true, 'UTC')",
                id, ISSUER, "sub-" + id, "syn-user-" + id, name);
        return id;
    }

    /** The authentication of a login that the profile was active at; like a login, it stores the roles (ADR-064). */
    private RequestPostProcessor login(final UUID profile, final String... roles) {
        OidcIdToken token = new OidcIdToken("syn-token", Instant.now(), Instant.now().plusSeconds(600),
                Map.of("iss", ISSUER, "sub", "sub-" + profile));
        List<GrantedAuthority> authorities = new ArrayList<>(List.of(new UserProfileAuthority(profile, true)));
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(role));
            jdbc.update("INSERT INTO torg_user_profile_role (user_profile_id, role) VALUES (?, ?)"
                    + " ON CONFLICT DO NOTHING", profile, catalogue.roleOfAuthority(role).orElseThrow());
        }
        return authentication(new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token), authorities, "sso"));
    }

    private String page(final MockHttpServletRequestBuilder request, final int status) throws Exception {
        return mvc.perform(request.header("Accept-Language", "en-GB")).andExpect(status().is(status)).andReturn()
                .getResponse().getContentAsString();
    }

    private static String banner(final String html) {
        return html.substring(html.indexOf("<header"), html.indexOf("</header>"));
    }

    private static String main(final String html) {
        return html.substring(html.indexOf("<main"), html.indexOf("</main>"));
    }

    private boolean closed(final UUID id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT closed_at IS NOT NULL AND purge_after > now()"
                + " + interval '2 years 11 months' FROM torg_user_profile WHERE id = ?", Boolean.class, id));
    }

    // The access

    @ParameterizedTest
    @ValueSource(strings = {"", "/me", "/{id}", "/{id}/edit", "/{id}/history"})
    void aReaderAndALoginWithoutAProfileReachNoProfilePage(final String path) throws Exception {
        String url = BASE + path.replace("{id}", profile("SYN Hidden").toString());

        mvc.perform(get(url)).andExpect(status().isForbidden());
        mvc.perform(get(url).with(user("syn-reader").roles("READER"))).andExpect(status().isForbidden());
        mvc.perform(post(url).with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    void anEditorSeesTheOwnProfileInTheFrameOfCenWithoutThePartsThatCenDoesNotUse() throws Exception {
        UUID own = profile("SYN Editor <x>");
        RequestPostProcessor editor = login(own, EDITOR);

        mvc.perform(get(BASE + "/me").with(editor)).andExpect(redirectedUrl(BASE + "/" + own));
        String html = page(get(BASE + "/" + own).with(editor), 200);
        assertThat(html).contains("cen-faction-delphi-council", "id=\"cen-main\"", "/webjars/htmx.org/",
                "SYN Editor &lt;x&gt;", "href=\"" + BASE + "/" + own + "?lang=de\"");
        assertThat(main(html)).contains("torg-up-tab-details", "torg-up-tab-history", "torg-up-tab-api-keys", "Edit",
                        "Close my account")
                .doesNotContain("torg-up-tab-connections", "torg-up-discord", "name=\"roles\"",
                        "href=\"" + BASE + "\"", "/lock");
        assertThat(page(get(BASE + "/" + own + "/history").with(editor).header("HX-Request", "true"), 200))
                .contains("id=\"torg-up-history\"").doesNotContain("<header");
    }

    @Test
    void anEditorSeesNoListAndAForeignProfileAnswersLikeAMissingOne() throws Exception {
        RequestPostProcessor editor = login(profile("SYN Editor"), EDITOR);
        UUID other = profile("SYN Other");

        UUID unknown = UUID.randomUUID();
        String foreign = page(get(BASE + "/" + other).with(editor), 404);
        String missing = page(get(BASE + "/" + unknown).with(editor), 404);
        assertThat(main(foreign)).isEqualTo(main(missing)).doesNotContain("SYN Other");
        assertThat(page(get(BASE).with(editor), 403)).doesNotContain("SYN Other");
        for (String action : List.of("/edit", "/roles", "/close")) {
            for (UUID id : List.of(other, unknown)) {
                page(post(BASE + "/" + id + action).with(editor).with(csrf()).param("name", "SYN Forged"), 404);
            }
        }
        // these actions need the role admin, whether the profile exists or not
        for (String action : List.of("/lock", "/unlock", "/retention-hold?hold=true")) {
            for (UUID id : List.of(other, unknown)) {
                page(post(BASE + "/" + id + action).with(editor).with(csrf()), 403);
            }
        }
        assertThat(jdbc.queryForObject("SELECT name = 'SYN Other' AND closed_at IS NULL AND locked IS NULL"
                + " FROM torg_user_profile WHERE id = ?", Boolean.class, other)).isTrue();
    }

    @Test
    void cenHasTheApiKeysOfTheMcpServerButNoRestApiOfTheProfiles() throws Exception {
        UUID admin = profile("SYN Admin");
        // The API keys are valid only at the MCP server (ADR-070); their pages are the shared profile pages.
        for (String path : List.of(BASE + "/" + admin + "/api-keys", BASE + "/" + admin + "/api-keys/new")) {
            mvc.perform(get(path).with(login(admin, ADMIN))).andExpect(status().isOk());
        }
        for (String path : List.of("/api/user-profile", "/api/user-profile/me")) {
            mvc.perform(get(path).with(login(admin, ADMIN))).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/user-profile/me").header("X-API-Key", "cen_syn")).andExpect(status().isForbidden());
    }

    @Test
    void aUserWithoutARoleOfCenHasOnlyTheOwnProfile() throws Exception {
        UUID own = profile("SYN Guest");
        RequestPostProcessor guest = login(own);

        assertThat(banner(page(get("/").with(guest), 200))).contains("href=\"" + BASE + "/me\"", "SYN Guest",
                "action=\"/logout\"").doesNotContain("Work list", "System information", "User profiles");
        page(get(BASE + "/" + own).with(guest), 200);
        mvc.perform(get("/editor").with(guest)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/system-information").with(guest)).andExpect(status().isForbidden());
    }

    // The own data

    @Test
    void theHistoryOfTheProfileShowsTheChangedValues() throws Exception {
        UUID own = profile("SYN Before");
        RequestPostProcessor editor = login(own, EDITOR);
        page(post(BASE + "/" + own + "/edit").with(editor).with(csrf()).param("name", "SYN After"), 303);
        UUID entry = jdbc.queryForObject("SELECT id FROM torg_user_profile_history WHERE user_profile_id = ?"
                + " AND type = 'MODIFIED'", UUID.class, own);
        String changes = BASE + "/" + own + "/history/" + entry + "/changes";

        assertThat(page(get(BASE + "/" + own).with(editor), 200)).contains("/torg/css/history.css");
        assertThat(page(get(BASE + "/" + own + "/history").with(editor), 200)).contains("hx-get=\"" + changes + "\"");
        assertThat(page(get(changes).with(editor), 200)).contains("SYN After", "Name").doesNotContain("<header");
        page(get(changes).with(login(profile("SYN Foreign"), EDITOR)), 404);
        page(get("/api" + changes).with(editor), 403);
    }

    @Test
    void theNewNameOfTheProfileShowsInTheBannerOfEveryPage() throws Exception {
        UUID own = profile("SYN Old Name");
        RequestPostProcessor editor = login(own, EDITOR);
        String form = BASE + "/" + own + "/edit";

        assertThat(page(get(form).with(editor), 200)).contains("value=\"SYN Old Name\"", "name=\"timeZone\"");
        mvc.perform(post(form).with(editor).param("name", "SYN Forged")).andExpect(status().isForbidden());
        String refused = page(post(form).with(editor).with(csrf()).param("name", " "), 422);
        assertThat(refused).contains("torg-up-errors", "href=\"" + form + "?lang=fr\"");
        mvc.perform(post(form).with(editor).with(csrf()).param("name", "SYN New Name")
                .param("timeZone", "Europe/Berlin")).andExpect(redirectedUrl(BASE + "/" + own));

        assertThat(banner(page(get("/articles/imprint").with(editor), 200))).contains("SYN New Name")
                .doesNotContain("SYN Old Name");
        assertThat(banner(page(get("/"), 200))).doesNotContain("SYN New Name", BASE);
    }

    @Test
    void theOwnClosedAccountEndsTheSessionAndStaysUntilItsPurge() throws Exception {
        UUID own = profile("SYN Leaver");
        MockHttpSession session = new MockHttpSession();

        mvc.perform(post(BASE + "/" + own + "/close").session(session).with(login(own, EDITOR)))
                .andExpect(status().isForbidden());
        assertThat(closed(own)).isFalse();
        HttpSession after = mvc.perform(post(BASE + "/" + own + "/close").session(session).with(login(own, EDITOR))
                .with(csrf())).andExpect(redirectedUrl("/")).andReturn().getRequest().getSession(false);

        assertThat(closed(own)).isTrue();
        assertThat(session.isInvalid()).isTrue();
        assertThat(after).isNull();
    }

    @Test
    void aClosedProfileOfAnotherSessionLosesTheRolesAndRestoresNothing() throws Exception {
        UUID own = profile("SYN Leaver");
        jdbc.update("UPDATE torg_user_profile SET closed_at = now(), purge_after = now() + interval '3 years'"
                + " WHERE id = ?", own);
        RequestPostProcessor session = login(own, EDITOR);

        mvc.perform(get("/editor").with(session)).andExpect(status().isForbidden());
        assertThat(main(page(get(BASE + "/" + own).with(session), 200))).contains("Closed")
                .doesNotContain("/restore", "Close my account");
        page(post(BASE + "/" + own + "/restore").with(session).with(csrf()), 403);
        assertThat(closed(own)).isTrue();
    }

    @Test
    void theFieldsWithoutEffectInCenAreMissingAndKeepTheirStoredValues() throws Exception {
        UUID own = profile("SYN Editor");
        jdbc.update("UPDATE torg_user_profile SET preferred_notification_channel = 'EMAIL' WHERE id = ?", own);
        RequestPostProcessor editor = login(own, EDITOR);

        assertThat(main(page(get(BASE + "/" + own).with(editor), 200))).contains("Time zone")
                .doesNotContain("Visibility", "Publicly visible", "Preferred notification channel");
        assertThat(main(page(get(BASE + "/" + own + "/edit").with(editor), 200))).contains("name=\"timeZone\"")
                .doesNotContain("publiclyVisible", "preferredNotificationChannel");
        mvc.perform(post(BASE + "/" + own + "/edit").with(editor).with(csrf())
                .param("name", "SYN Renamed").param("preferredNotificationChannel", "none")
                .param("_publiclyVisible", "on")).andExpect(redirectedUrl(BASE + "/" + own));

        assertThat(jdbc.queryForObject("SELECT name || '|' || publicly_visible || '|' || preferred_notification_channel"
                + " FROM torg_user_profile WHERE id = ?", String.class, own)).isEqualTo("SYN Renamed|true|EMAIL");
    }

    // The administration

    @Test
    void anAdministratorFindsLocksAndClosesTheProfilesOfOthers() throws Exception {
        UUID own = profile("SYN Admin");
        UUID other = profile("SYN Managed");
        RequestPostProcessor admin = login(own, ADMIN);

        assertThat(banner(page(get("/").with(admin), 200))).contains("href=\"" + BASE + "\">User profiles</a>");
        assertThat(main(page(get(BASE).param("text", "SYN Managed").with(admin), 200))).contains("SYN Managed",
                "data-announce=");
        assertThat(main(page(get(BASE + "/" + other).with(admin), 200))).contains("/lock", "/close",
                "value=\"admin\"", "value=\"editor\"", "value=\"editor/delphi-council\"",
                "value=\"editor/synthetic-faction\"", "value=\"editor/other-faction\"",
                "Editor of the faction Delphi Council", "Editor of the faction other-faction")
                .doesNotContain("scope-editor");

        mvc.perform(post(BASE + "/" + other + "/lock").with(admin).with(csrf()))
                .andExpect(redirectedUrl(BASE + "/" + other));
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post(BASE + "/" + other + "/close").session(session).with(admin).with(csrf()))
                .andExpect(redirectedUrl(BASE + "/" + other));
        assertThat(closed(other)).isTrue();
        assertThat(session.isInvalid()).isFalse();
    }

    @Test
    void onlyTheClosedListIsGrantedAndTheIdentityProviderLeads() throws Exception {
        RequestPostProcessor admin = login(profile("SYN Admin"), ADMIN);
        UUID other = profile("SYN Managed");
        String roles = BASE + "/" + other + "/roles";

        assertThat(page(post(roles).with(admin).with(csrf()).param("roles", "editor/unknown"),
                422)).contains("torg-up-errors");
        // no identity provider in this test: the change fails there first, and nothing is stored
        page(post(roles).with(admin).with(csrf()).param("roles", "editor/delphi-council"), 503);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM torg_user_profile_role WHERE user_profile_id = ?",
                Integer.class, other)).isZero();
    }

    @Test
    void anAdministratorDoesNotCloseTheOwnAccountAndKeepsTheSession() throws Exception {
        UUID own = profile("SYN Admin");
        MockHttpSession session = new MockHttpSession();

        assertThat(main(page(get(BASE + "/" + own).with(login(own, ADMIN)), 200)))
                .contains("ask another administrator to close yours").doesNotContain("Close my account");
        page(post(BASE + "/" + own + "/close").session(session).with(login(own, ADMIN)).with(csrf()), 403);

        assertThat(closed(own)).isFalse();
        assertThat(session.isInvalid()).isFalse();
    }
}
