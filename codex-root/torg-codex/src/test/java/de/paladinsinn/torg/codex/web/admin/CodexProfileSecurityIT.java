/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The user profiles of torg-security in the Torg Codex (ADR-064, BDD {@code user-profile.feature} and
 * {@code system-information-access.feature}): the one session with the OIDC sign-in, the profile pages in the reader
 * layout, the role {@code admin}, the lean profile list of the chief editor, who grants publications only, the refusal
 * of a DriveThruRPG-only sign-in on the admin surfaces, and the reader ownership of a DriveThruRPG key stored in the
 * profile.
 */
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class CodexProfileSecurityIT extends EditorialTestSupport {
    private static final String START = "/admin/oauth2/authorization/sso";
    /** The synthetic DriveThruRPG application key of the WireMock mappings. */
    private static final String DRIVETHRU_KEY = "aabbccddeeff00112233445566778899aabbccdd";

    private final WebApplicationContext context;
    private final JdbcTemplate db;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private static ApiKeyAuthenticationToken driveThruReader() {
        return ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(new DrivethruToken(),
                List.of("core-rulebook")));
    }

    @Test
    void aDriveThruSignInNeverReachesTheAdminSurfaces() throws Exception {
        mvc.perform(get("/admin/catalog/spells").with(authentication(driveThruReader())))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl(START));
        mvc.perform(get("/admin/system-information").with(authentication(driveThruReader())))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl(START));
        // Even injected into the security context, the reader is refused by the admin API.
        mvc.perform(get("/api/admin/catalog/spells").with(authentication(driveThruReader())))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/user-profile/me").header("Authorization", "ApiKey " + DRIVETHRU_KEY))
                .andExpect(status().isUnauthorized());
        // The reader keeps working as before.
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void aSignInWithoutRoleGroupCreatesTheProfileAndGetsOnlyTheUserMenu() throws Exception {
        MockHttpSession session = browserLogin(mvc, "profile-plain", "profile-plain", List.of());

        assertThat(profileId(db, "profile-plain")).isNotNull();
        mvc.perform(get("/admin").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/user-profile/me").session(session)).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/user-profile/" + profileId(db, "profile-plain")));
        mvc.perform(get("/user-profile/" + profileId(db, "profile-plain")).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("codex-reader-theme")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"codex-own-profile\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("codex-admin-menu"))));
    }

    @Test
    void theAdminSeesTheFullProfilesAndTheChiefEditorOnlyTheLeanList() throws Exception {
        MockHttpSession other = browserLogin(mvc, "profile-other", "profile-other", List.of());
        UUID otherId = profileId(db, "profile-other");
        MockHttpSession chief = browserLogin(mvc, "profile-chief", "profile-chief", List.of(CHIEF));
        MockHttpSession admin = browserLogin(mvc, "profile-admin", "profile-admin", List.of(ADMIN));
        MockHttpSession editor = browserLogin(mvc, "profile-lean-editor", "profile-lean-editor",
                List.of(editorRole("core-rulebook")));

        // The chief editor sees the lean list (profile-list-roles: [chief-editor]) and the lean detail view.
        mvc.perform(get("/user-profile").session(chief)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"codex-admin-user-profiles\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(
                        "id=\"codex-admin-system-information\""))));
        mvc.perform(get("/user-profile/" + otherId).session(chief)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("profile-other")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("torg-up-discord-heading"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("torg-up-drivethru-heading"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("/user-profile/" + otherId + "/edit"))));
        // An editor sees no profile of others.
        assertThat(mvc.perform(get("/user-profile/" + otherId).session(editor)).andReturn().getResponse()
                .getStatus()).isIn(403, 404);
        assertThat(mvc.perform(get("/user-profile").session(editor)).andReturn().getResponse().getStatus())
                .isIn(403, 404);
        // The admin sees the full profile with the Discord link and the list with all entries of the menu group.
        mvc.perform(get("/user-profile/" + otherId).session(admin)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("torg-up-discord-heading")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "/user-profile/" + otherId + "/edit")));
        mvc.perform(get("/user-profile").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("id=\"codex-admin-user-profiles\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "id=\"codex-admin-system-information\"")));
        mvc.perform(get("/user-profile/me").session(other)).andExpect(status().is3xxRedirection());
    }

    @Test
    void theHistoryOfTheProfileShowsTheChangedValues() throws Exception {
        MockHttpSession owner = browserLogin(mvc, "profile-history", "profile-history", List.of());
        UUID id = profileId(db, "profile-history");
        String page = "/user-profile/" + id;
        mvc.perform(post(page + "/edit").session(owner).with(csrf()).param("name", "SYN After"))
                .andExpect(status().is3xxRedirection());
        String changes = page + "/history/" + db.queryForObject("SELECT id FROM torg_user_profile_history"
                + " WHERE user_profile_id = ? AND type = 'MODIFIED'", UUID.class, id) + "/changes";

        mvc.perform(get(page).session(owner))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/torg/css/history.css")));
        mvc.perform(get(page + "/history").session(owner))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("hx-get=\"" + changes + "\"")));
        mvc.perform(get(changes).session(owner)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SYN After")));
        MockHttpSession foreign = browserLogin(mvc, "profile-history-foreign", "profile-history-foreign", List.of());
        mvc.perform(get(changes).session(foreign)).andExpect(status().isNotFound());
        String token = accessToken("profile-history", "profile-history", List.of());
        mvc.perform(get("/api/admin" + changes).header("Authorization", "Bearer " + token).accept(MEDIA_TYPE))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"after\":\"SYN After\"")));
        mvc.perform(get("/api/admin" + changes)).andExpect(status().isUnauthorized());
    }

    @Test
    void theAdminMaintainsTheSystemInformationAndTheChiefEditorDoesNot() throws Exception {
        MockHttpSession chief = browserLogin(mvc, "profile-sysinfo-chief", "profile-sysinfo-chief", List.of(CHIEF));
        MockHttpSession admin = browserLogin(mvc, "profile-sysinfo-admin", "profile-sysinfo-admin", List.of(ADMIN));

        mvc.perform(get("/admin/system-information").session(chief)).andExpect(status().isForbidden());
        mvc.perform(get("/admin/system-information").session(admin)).andExpect(status().isOk());
        // The admin without an editorial role does not reach the catalog.
        mvc.perform(get("/admin/catalog/spells").session(admin)).andExpect(status().isForbidden());
    }

    @Test
    void aCallbackWithoutAStartedSignInFails() throws Exception {
        mvc.perform(get("/admin/login/oauth2/code/sso").param("code", "forged").param("state", "forged"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theProfileRestApiFollowsTheAdminApiRules() throws Exception {
        String token = accessToken("profile-api", "profile-api", List.of());

        mvc.perform(get("/api/admin/user-profile/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/user-profile/me").header("Authorization", "Bearer " + token)
                        .accept(MEDIA_TYPE))
                .andExpect(status().isOk());
        // A browser session is no credential of the admin API.
        MockHttpSession session = browserLogin(mvc, "profile-api-browser", "profile-api-browser", List.of(ADMIN));
        mvc.perform(get("/api/admin/user-profile/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void aStoredDriveThruKeyIsUsedAtTheNextOidcSignIn() throws Exception {
        MockHttpSession session = browserLogin(mvc, "profile-key", "profile-key", List.of());
        UUID id = profileId(db, "profile-key");

        mvc.perform(post("/user-profile/" + id + "/drivethrurpg-key").session(session).with(csrf())
                .param("key", DRIVETHRU_KEY)).andExpect(status().is3xxRedirection());
        assertThat(db.queryForObject("select drivethru_api_key from torg_user_profile where id = ?", String.class, id))
                .as("stored only encrypted").startsWith("v1:" + TEST_KEY_ID + ":").doesNotContain(DRIVETHRU_KEY);

        IDP.resetRequests();
        browserLogin(mvc, "profile-key", "profile-key", List.of());
        IDP.verify(postRequestedFor(urlPathEqualTo("/api/vBeta/auth_key"))
                .withQueryParam("applicationKey", equalTo(DRIVETHRU_KEY)));
    }

    @Test
    void aDriveThruSignInWithoutOidcWorksAsBeforeAndHasNoProfile() throws Exception {
        long profiles = db.queryForObject("select count(*) from torg_user_profile", Long.class);

        var login = mvc.perform(post("/login").param("apiKey", DRIVETHRU_KEY).with(csrf()))
                .andExpect(status().isFound()).andExpect(redirectedUrl("/")).andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        assertThat(session).isNotNull();
        assertThat(db.queryForObject("select count(*) from torg_user_profile", Long.class))
                .as("a DriveThruRPG sign-in creates no profile").isEqualTo(profiles);
        mvc.perform(get("/").session(session)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("codex-own-profile"))));
        mvc.perform(get("/admin").session(session)).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(START));
    }

    @Test
    void theChiefEditorGrantsAPublicationButNoFixedRoleAndTheEditorGetsItAtTheNextSignIn() throws Exception {
        browserLogin(mvc, "profile-grantee", "profile-grantee", List.of());
        UUID grantee = profileId(db, "profile-grantee");
        MockHttpSession chief = browserLogin(mvc, "profile-grant-chief", "profile-grant-chief", List.of(CHIEF));
        stubKeycloakGroups("profile-grantee", "group-core");
        Long version = db.queryForObject("select version from torg_user_profile where id = ?", Long.class, grantee);

        // The chief editor never grants admin or chief-editor.
        mvc.perform(post("/user-profile/" + grantee + "/roles").session(chief).with(csrf())
                        .param("version", String.valueOf(version)).param("roles", "admin"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/user-profile/" + grantee + "/roles").session(chief).with(csrf())
                        .param("version", String.valueOf(version)).param("roles", "chief-editor"))
                .andExpect(status().isForbidden());
        assertThat(db.queryForList("select role from torg_user_profile_role where user_profile_id = ?", String.class,
                grantee)).isEmpty();
        mvc.perform(post("/user-profile/" + grantee + "/roles").session(chief).with(csrf())
                        .param("version", String.valueOf(version)).param("scope-editors", "core-rulebook"))
                .andExpect(status().is3xxRedirection());

        // Keycloak leads: the group changes there first, then in the profile.
        IDP.verify(putRequestedFor(urlPathEqualTo("/admin/realms/torg/users/profile-grantee/groups/group-core")));
        assertThat(db.queryForList("select role from torg_user_profile_role where user_profile_id = ?", String.class,
                grantee)).containsExactly("editors/core-rulebook");
        // The next sign-in carries the group, which grants exactly that publication; it grants no ownership.
        MockHttpSession editor = browserLogin(mvc, "profile-grantee", "profile-grantee",
                List.of(editorRole("core-rulebook")));
        mvc.perform(get("/admin/catalog/spells").session(editor)).andExpect(status().isOk());
        mvc.perform(get("/admin/system-information").session(editor)).andExpect(status().isForbidden());
        // The stub is shared by the suites; other suites assert that they call no Keycloak Admin REST API.
        IDP.resetRequests();
    }

    @Test
    void theAdminGrantsAPublicationOnTheProfile() throws Exception {
        browserLogin(mvc, "profile-admin-grantee", "profile-admin-grantee", List.of());
        UUID grantee = profileId(db, "profile-admin-grantee");
        MockHttpSession admin = browserLogin(mvc, "profile-granter", "profile-granter", List.of(ADMIN));
        stubKeycloakGroups("profile-admin-grantee", "group-core");
        Long version = db.queryForObject("select version from torg_user_profile where id = ?", Long.class, grantee);

        mvc.perform(post("/user-profile/" + grantee + "/roles").session(admin).with(csrf())
                        .param("version", String.valueOf(version)).param("scope-editors", "core-rulebook"))
                .andExpect(status().is3xxRedirection());

        IDP.verify(putRequestedFor(
                urlPathEqualTo("/admin/realms/torg/users/profile-admin-grantee/groups/group-core")));
        assertThat(db.queryForList("select role from torg_user_profile_role where user_profile_id = ?", String.class,
                grantee)).containsExactly("editors/core-rulebook");
        IDP.resetRequests();
    }

    /** The Keycloak Admin REST API of the realm for one user without groups and the existing group of a publication. */
    private static void stubKeycloakGroups(final String subject, final String groupId) {
        IDP.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(
                        urlEqualTo("/realms/torg/protocol/openid-connect/token"))
                .willReturn(okJson("{\"access_token\":\"service-account\",\"expires_in\":300}")));
        IDP.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(
                        urlPathEqualTo("/admin/realms/torg/users/" + subject + "/groups"))
                .willReturn(okJson("[]")));
        IDP.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(
                        urlPathMatching("/admin/realms/torg/group-by-path/torg-codex/editors/core-rulebook"))
                .willReturn(okJson("{\"id\":\"" + groupId + "\",\"path\":\"/torg-codex/editors/core-rulebook\"}")));
        IDP.stubFor(com.github.tomakehurst.wiremock.client.WireMock.put(
                        urlPathEqualTo("/admin/realms/torg/users/" + subject + "/groups/" + groupId))
                .willReturn(aResponse().withStatus(204)));
    }
}
