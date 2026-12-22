/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web;

import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.security.UserProfileAuthority;
import de.paladinsinn.torg.dcis.security.UserProfileSyncAuthoritiesMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The user profile pages of the UI (ADR-056): the visibility of profiles and fields per viewer, editing, deactivating,
 * restoring, the role forms, and the history. The profiles are created through the login use case with synthetic
 * identities; every test uses names of its own, so the shared database needs no cleanup. The test configuration has no
 * Keycloak admin client, so every change of roles at Keycloak fails with 503.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
class UserProfileWebIT {
    private static final String LIST = "/user-profile";
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserProfileLogin login;
    @Autowired
    private UserProfileQuery query;
    @Autowired
    private UserProfileSyncAuthoritiesMapper syncMapper;

    private MockMvc mvc;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    private String name(final String role) {
        return "syn-" + role + "-" + run;
    }

    /** Signs in the user once, so the profile exists, and returns it. */
    private UserProfile profile(final String userName, final String... roles) {
        login.signIn(new LoginIdentity(ISSUER, "sub-" + userName, userName, "SYN " + userName,
                userName + "@example.invalid", Set.of(roles)));
        return query.findOwn(caller(userName, roles)).orElseThrow();
    }

    private static OperativeCaller caller(final String userName, final String... roles) {
        Set<String> withBase = new java.util.HashSet<>(Set.of(roles));
        withBase.add("HANDLER");
        return new OperativeCaller(userName, withBase, ISSUER, "sub-" + userName, null);
    }

    /** The web login; like the login mapper, it carries the id of the user profile if the user has one (ADR-056). */
    private RequestPostProcessor as(final String userName, final String... roles) {
        List<GrantedAuthority> authorities = new java.util.ArrayList<>(Arrays.stream(roles)
                .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
        authorities.add(new SimpleGrantedAuthority("ROLE_HANDLER"));
        query.findOwn(caller(userName, roles))
                .ifPresent(profile -> authorities.add(new UserProfileAuthority(profile.getId())));
        return oidcLogin().idToken(token -> token.subject("sub-" + userName).claim("iss", ISSUER)
                .claim("preferred_username", userName)).authorities(authorities);
    }

    private UserProfile visible(final UserProfile profile, final String userName) throws Exception {
        mvc.perform(post(LIST + "/" + profile.getId() + "/edit").with(as(userName)).with(csrf())
                        .param("version", String.valueOf(profile.getVersion())).param("name", profile.getName())
                        .param("publiclyVisible", "true"))
                .andExpect(status().isSeeOther());
        return query.findOwn(caller(userName)).orElseThrow();
    }

    @Test
    void anonymousVisitorsSeePublicProfilesOnlyAndNoPrivateFields() throws Exception {
        UserProfile shown = visible(profile(name("public"), "COMMANDER"), name("public"));
        UserProfile hidden = profile(name("private"));

        MvcResult result = mvc.perform(get(LIST))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.VARY, hasItem("HX-Request")))
                .andExpect(content().string(containsString("href=\"/user-profile/" + shown.getId() + "\"")))
                .andExpect(content().string(not(containsString(hidden.getId().toString()))))
                .andExpect(content().string(not(containsString("includeDeleted"))))
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNull();

        mvc.perform(get(LIST).queryParam("view", "tiles").queryParam("role", "commander"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("dcis-tile-grid")))
                .andExpect(content().string(containsString(shown.getName())));
        mvc.perform(get(LIST).queryParam("role", "admin").queryParam("page", "-1").header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<html"))))
                .andExpect(content().string(not(containsString(shown.getName()))));

        mvc.perform(get(LIST + "/" + shown.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(shown.getName())))
                .andExpect(content().string(containsString("hx-get=\"/user-profile/" + shown.getId() + "/history\"")))
                .andExpect(content().string(not(containsString("@example.invalid"))))
                .andExpect(content().string(not(containsString(ISSUER))))
                .andExpect(content().string(not(containsString("/edit"))));
        mvc.perform(get(LIST + "/" + shown.getId() + "/history"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"dcis-history\"")));
        // A profile the viewer may not see answers like an unknown one, and so does every part of it.
        mvc.perform(get(LIST + "/" + hidden.getId())).andExpect(status().isNotFound())
                .andExpect(content().string(containsString("href=\"/user-profile\"")))
                .andExpect(content().string(not(containsString(hidden.getName()))));
        mvc.perform(get(LIST + "/" + hidden.getId() + "/history")).andExpect(status().isNotFound());
        mvc.perform(get(LIST + "/" + hidden.getId() + "/operatives").with(as(name("stranger"))))
                .andExpect(status().isNotFound());
        mvc.perform(get(LIST + "/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void theOwnerSeesContactDataAndBlacklistButNoIdentityAndNoAdminRoleForm() throws Exception {
        String owner = name("owner");
        UserProfile profile = profile(owner);

        mvc.perform(get(LIST + "/me").with(as(owner)))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + profile.getId()));
        mvc.perform(get(LIST + "/" + profile.getId()).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(owner + "@example.invalid")))
                .andExpect(content().string(containsString("Nobody is on the blacklist.")))
                .andExpect(content().string(containsString("href=\"/user-profile/" + profile.getId() + "/edit\"")))
                .andExpect(content().string(not(containsString(ISSUER))))
                // The owner gets the self-service of the own roles, not the role form of the admins (ADR-056).
                .andExpect(content().string(not(containsString(
                        "action=\"/user-profile/" + profile.getId() + "/roles\""))))
                .andExpect(content().string(containsString(
                        "action=\"/user-profile/" + profile.getId() + "/own-roles\"")))
                .andExpect(content().string(not(containsString("/roles/reload"))));
        mvc.perform(get(LIST + "/me").with(as(name("nobody")))).andExpect(status().isNotFound());
        mvc.perform(get(LIST + "/me")).andExpect(status().is3xxRedirection());
    }

    @Test
    void adminsSeeTheIdentityAndTheRoleFormJudgesTheReload() throws Exception {
        UserProfile profile = profile(name("target"), "COMMANDER");

        mvc.perform(get(LIST + "/" + profile.getId()).with(as(name("admin"), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(ISSUER)))
                .andExpect(content().string(containsString("sub-" + profile.getUserName())))
                .andExpect(content().string(containsString("@example.invalid")))
                .andExpect(content().string(containsString("name=\"roles\"")))
                .andExpect(content().string(containsString("/roles/reload")));
        mvc.perform(get(LIST + "/" + profile.getId()).with(as(name("judge"), "JUDGE")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(ISSUER))))
                .andExpect(content().string(not(containsString("@example.invalid"))))
                .andExpect(content().string(not(containsString("name=\"roles\""))))
                .andExpect(content().string(containsString("/roles/reload")))
                .andExpect(content().string(containsString("/edit")));
        // ORGA does not manage profiles: a private profile is hidden from it like an unknown one.
        mvc.perform(get(LIST + "/" + profile.getId()).with(as(name("orga"), "ORGA")))
                .andExpect(status().isNotFound());
    }

    @Test
    void theOwnerEditsNameVisibilityAndBlacklist() throws Exception {
        String owner = name("editor");
        UserProfile other = visible(profile(name("blocked")), name("blocked"));
        UserProfile profile = profile(owner);
        String url = LIST + "/" + profile.getId() + "/edit";

        mvc.perform(get(url).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Modified user profile\"")))
                .andExpect(content().string(containsString("value=\"" + other.getId() + "\"")))
                .andExpect(content().string(containsString("name=\"version\" value=\"" + profile.getVersion() + "\"")));
        mvc.perform(post(url).with(as(owner)).with(csrf()).param("version", String.valueOf(profile.getVersion()))
                        .param("name", "SYN Renamed").param("publiclyVisible", "true")
                        .param("blacklist", other.getId().toString()).param("historyEntry", ""))
                .andExpect(status().isSeeOther())
                .andExpect(redirectedUrl(LIST + "/" + profile.getId()));

        UserProfile changed = query.findOwn(caller(owner)).orElseThrow();
        assertThat(changed.getName()).isEqualTo("SYN Renamed");
        assertThat(changed.isPubliclyVisible()).isTrue();
        assertThat(changed.getBlacklist()).containsExactly(other.getId());
        assertThat(changed.getRoles()).containsExactly(UserRole.HANDLER);
        mvc.perform(get(LIST + "/" + profile.getId()).with(as(owner)))
                .andExpect(content().string(containsString(other.getName())));

        mvc.perform(post(url).with(as(owner)).with(csrf()).param("version", String.valueOf(changed.getVersion()))
                        .param("name", " ").param("lang", "en"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("Please correct the following:")));
        mvc.perform(post(url).with(as(owner)).with(csrf()).param("version", String.valueOf(profile.getVersion()))
                        .param("name", "Stale"))
                .andExpect(status().isConflict())
                .andExpect(content().string(containsString("Changed by another user")));
    }

    @Test
    void otherUsersAndOrgasMayNotEdit() throws Exception {
        UserProfile profile = visible(profile(name("victim")), name("victim"));
        String url = LIST + "/" + profile.getId() + "/edit";

        mvc.perform(get(url).with(as(name("other"))))
                .andExpect(status().isForbidden());
        mvc.perform(get(url).with(as(name("orga"), "ORGA"))).andExpect(status().isForbidden());
        mvc.perform(post(url).with(as(name("orga"), "ORGA")).with(csrf()).param("name", "Hijacked"))
                .andExpect(status().isForbidden());
        mvc.perform(post(url).with(as(profile.getUserName())).param("name", "No CSRF"))
                .andExpect(status().isForbidden());
        // The same user name with another identity owns nothing.
        mvc.perform(get(url).with(oidcLogin().idToken(token -> token.subject("sub-impostor").claim("iss", ISSUER)
                        .claim("preferred_username", profile.getUserName()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void theOwnerDeactivatesAndRestoresTheProfile() throws Exception {
        String owner = name("closer");
        UserProfile profile = visible(profile(owner), owner);
        String url = LIST + "/" + profile.getId();

        mvc.perform(post(url + "/delete").with(as(owner)).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
        mvc.perform(get(url)).andExpect(status().isNotFound());
        mvc.perform(get(url).with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(url + "/restore")));
        mvc.perform(get(LIST).queryParam("includeDeleted", "true").with(as(owner))).andExpect(status().isForbidden());
        // The list is ordered by name and shared with the profiles of other tests, so the profile may be on a later
        // page.
        assertThat(listedPages(as(name("judge"), "JUDGE")))
                .anySatisfy(page -> assertThat(page).contains(profile.getName(), "Deactivated"));

        mvc.perform(post(url + "/restore").with(as(owner)).with(csrf()))
                .andExpect(status().isSeeOther()).andExpect(redirectedUrl(url));
        mvc.perform(get(url)).andExpect(status().isOk());
        mvc.perform(post(url + "/delete").with(as(name("orga"), "ORGA")).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleChangesNeedAnAdminAndAReachableKeycloak() throws Exception {
        String admin = name("admin");
        UserProfile own = profile(admin, "ADMIN");
        UserProfile target = profile(name("promoted"));

        mvc.perform(post(LIST + "/" + target.getId() + "/roles").with(as(name("judge"), "JUDGE")).with(csrf())
                        .param("roles", "HANDLER", "JUDGE"))
                .andExpect(status().isForbidden());
        mvc.perform(post(LIST + "/" + target.getId() + "/roles").with(as(admin, "ADMIN")).with(csrf())
                        .param("roles", "HANDLER", "COMMANDER", "unknown")
                        .param("version", String.valueOf(target.getVersion())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().string(containsString("Identity provider unavailable")));
        mvc.perform(post(LIST + "/" + own.getId() + "/roles").with(as(admin, "ADMIN")).with(csrf())
                        .param("roles", "HANDLER").param("historyEntry", "Step down"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(containsString("value=\"Step down\"")))
                .andExpect(content().string(containsString("alert-danger")));
        // No role checked removes every role, HANDLER included; that needs Keycloak, which the test lacks.
        mvc.perform(post(LIST + "/" + target.getId() + "/roles").with(as(admin, "ADMIN")).with(csrf()))
                .andExpect(status().isServiceUnavailable());
        mvc.perform(post(LIST + "/" + target.getId() + "/roles/reload").with(as(name("judge"), "JUDGE")).with(csrf()))
                .andExpect(status().isServiceUnavailable());
        // ORGA may not see the private target, so the reload answers like an unknown profile.
        mvc.perform(post(LIST + "/" + target.getId() + "/roles/reload").with(as(name("orga"), "ORGA")).with(csrf()))
                .andExpect(status().isNotFound());
        assertThat(query.findOwn(caller(target.getUserName())).orElseThrow().getRoles())
                .containsExactly(UserRole.HANDLER);
    }

    @Test
    void anOrgaAppointsJudgesButNoOrgasOrAdminsAndAJudgeAppointsNobody() throws Exception {
        String targetName = name("appointed");
        UserProfile target = visible(profile(targetName), targetName);
        String url = LIST + "/" + target.getId() + "/roles";

        // An orga may appoint a judge; the change reaches Keycloak, which the test configuration lacks (503).
        mvc.perform(post(url).with(as(name("orga"), "ORGA")).with(csrf()).param("roles", "JUDGE"))
                .andExpect(status().isServiceUnavailable());
        for (String role : List.of("ORGA", "ADMIN", "COMMANDER")) {
            mvc.perform(post(url).with(as(name("orga"), "ORGA")).with(csrf()).param("roles", "HANDLER", role))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post(url).with(as(name("judge"), "JUDGE")).with(csrf()).param("roles", "HANDLER", "JUDGE"))
                .andExpect(status().isForbidden());
        mvc.perform(post(url).with(as(name("handler"))).with(csrf()).param("roles", "HANDLER", "JUDGE"))
                .andExpect(status().isForbidden());
        // The role form of an orga shows only the box of the role judge.
        mvc.perform(get(LIST + "/" + target.getId()).with(as(name("orga"), "ORGA")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"up-role-JUDGE\"")))
                .andExpect(content().string(not(containsString("id=\"up-role-ORGA\""))));
        assertThat(query.findOwn(caller(targetName)).orElseThrow().getRoles()).containsExactly(UserRole.HANDLER);
    }

    @Test
    void handlersAddHistoryEntriesToProfilesTheySee() throws Exception {
        String owner = name("chronicle");
        UserProfile profile = visible(profile(owner), owner);
        String url = LIST + "/" + profile.getId() + "/history";

        mvc.perform(post(url).with(as(owner)).with(csrf()).param("type", "private").param("data", "Own note"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Own note")));
        mvc.perform(post(url).with(as(owner)).with(csrf()).param("type", "public").param("data", " "))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post(url).with(as(owner)).with(csrf()).header("HX-Request", "true").param("type", "public")
                        .param("data", " "))
                .andExpect(status().isOk());
        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Own note"))))
                .andExpect(content().string(containsString("Modified user profile")));
    }

    @Test
    void aBlacklistNeverRevealsAProfileTheOwnerMayNotSee() throws Exception {
        String owner = name("cautious");
        UserProfile hidden = profile(name("hidden"));
        UserProfile profile = profile(owner);

        mvc.perform(get(LIST + "/" + profile.getId() + "/edit").with(as(owner)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(hidden.getId().toString()))));
        mvc.perform(post(LIST + "/" + profile.getId() + "/edit").with(as(owner)).with(csrf())
                        .param("version", String.valueOf(profile.getVersion())).param("name", "SYN Cautious")
                        .param("blacklist", hidden.getId().toString()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(not(containsString(hidden.getName()))));
        assertThat(query.findOwn(caller(owner)).orElseThrow().getBlacklist()).isEmpty();
    }

    @Test
    void privateHistoryEntriesOfAProfileNeedItsIdentityNotItsUserName() throws Exception {
        String owner = name("diarist");
        UserProfile profile = visible(profile(owner), owner);
        String url = LIST + "/" + profile.getId() + "/history";
        // A manual entry names its creator, so the judge writes it with a user profile (ADR-053, ADR-056).
        profile(name("judge"), "JUDGE");
        mvc.perform(post(url).with(as(name("judge"), "JUDGE")).with(csrf()).param("type", "private")
                .param("data", "Judge note")).andExpect(status().isOk());

        mvc.perform(get(url).with(as(owner)))
                .andExpect(content().string(containsString("Judge note")));
        mvc.perform(get(url).with(oidcLogin().idToken(token -> token.subject("sub-impostor").claim("iss", ISSUER)
                        .claim("preferred_username", owner))))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Judge note"))));
    }

    @Test
    void theLoginCreatesTheProfileAndAddsTheBaseRoleToTheSession() {
        String userName = name("first-login");
        OidcIdToken token = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("iss", ISSUER, "sub", "sub-" + userName, "preferred_username", userName,
                        "groups", List.of("/commander", "/team/admin")));

        var authorities = syncMapper.mapAuthorities(List.of(new OidcUserAuthority(token)));

        assertThat(authorities).extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_HANDLER", "ROLE_COMMANDER").doesNotContain("ROLE_ADMIN");
        UserProfile created = query.findOwn(caller(userName)).orElseThrow();
        assertThat(created.getRoles()).containsExactlyInAnyOrder(UserRole.HANDLER, UserRole.COMMANDER);
        assertThat(created.isPubliclyVisible()).isFalse();
    }

    /** The pages of the list with the deactivated profiles, as the reader sees them. */
    private List<String> listedPages(final RequestPostProcessor reader) throws Exception {
        List<String> pages = new java.util.ArrayList<>();
        for (int page = 1; page <= 50; page++) {
            String html = mvc.perform(get(LIST).queryParam("includeDeleted", "true")
                            .queryParam("page", String.valueOf(page)).with(reader))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            pages.add(html);
            if (!html.contains("page=" + (page + 1) + "\"")) {
                return pages;
            }
        }
        return pages;
    }
}
