/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.dcis.api.BearerTokenApiTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The shared REST contract of the user profiles of torg-security with the configuration of the DCIS (ADR-056,
 * ADR-064): the rules of ADR-056 hold through the options of torg-security. Active public profiles are visible to
 * everyone, a hidden profile answers {@code 404}, only judges and admins list closed profiles, the own profile needs a
 * token, an orga appoints judges of other users that it sees but never itself or other orgas, the owner uses the self-service of
 * {@code handler} and {@code commander}, and the owner closes and restores the own profile. A role change that the
 * policy allows reaches the identity provider, which the test configuration does not have ({@code 503}). The profiles
 * come just in time from bearer tokens {@code <user>_<groups>_<realm>}; all users are synthetic and removed afterwards.
 */
class DcisUserProfileApiIT extends BearerTokenApiTestSupport {
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/user-profile";
    private static final String REALM = "dcis-profile-api";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    @AfterEach
    void removeCreatedProfiles() {
        // The roles, the history, and the API keys of the shared profiles go with them (ON DELETE CASCADE).
        jdbc.update("delete from torg_user_profile where issuer = ?", ISSUER_PREFIX + REALM);
    }

    private static MockHttpServletRequestBuilder as(final MockHttpServletRequestBuilder request, final String user,
                                                    final String groups) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + groups + "_" + REALM)
                .accept(MEDIA_TYPE);
    }

    private MockHttpServletResponse call(final MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    /** Signs the user in with a token, which creates the profile, and returns its id. */
    private String profile(final String user, final String groups) throws Exception {
        MockHttpServletResponse own = call(as(get(BASE + "/me"), user, groups));
        assertThat(own.getStatus()).as(own.getContentAsString()).isEqualTo(200);
        return JsonPath.read(own.getContentAsString(), "$.id");
    }

    private void publish(final String id, final String user, final String groups) throws Exception {
        MockHttpServletResponse changed = call(as(put(BASE + "/" + id), user, groups).contentType(MEDIA_TYPE)
                .content("{\"name\":\"SYN " + user + "\",\"publiclyVisible\":true}"));
        assertThat(changed.getStatus()).as(changed.getContentAsString()).isEqualTo(200);
    }

    @Test
    void activePublicProfilesAreVisibleToEveryoneAndAHiddenProfileAnswers404() throws Exception {
        String visibleUser = "pub" + run;
        String hiddenUser = "hid" + run;
        String visible = profile(visibleUser, "handler");
        String hidden = profile(hiddenUser, "handler");
        publish(visible, visibleUser, "handler");

        assertThat(call(get(BASE + "/" + visible).accept(MEDIA_TYPE)).getStatus()).isEqualTo(200);
        assertThat(call(get(BASE + "/" + hidden).accept(MEDIA_TYPE)).getStatus()).isEqualTo(404);
        assertThat(call(as(get(BASE + "/" + hidden), "other" + run, "handler")).getStatus()).isEqualTo(404);
        assertThat(call(as(get(BASE + "/" + hidden), "orga" + run, "orga")).getStatus()).isEqualTo(404);
        assertThat(call(as(get(BASE + "/" + hidden), hiddenUser, "handler")).getStatus()).isEqualTo(200);
        assertThat(call(as(get(BASE + "/" + hidden), "judge" + run, "judge")).getStatus())
                .as("the judge manages every profile").isEqualTo(200);

        List<String> listed = JsonPath.read(call(get(BASE).accept(MEDIA_TYPE)).getContentAsString(),
                "$.content[*].id");
        assertThat(listed).contains(visible).doesNotContain(hidden);
    }

    @Test
    void onlyJudgesAndAdminsListClosedProfilesAndTheOwnProfileNeedsAToken() throws Exception {
        assertThat(call(as(get(BASE).queryParam("includeClosed", "true"), "plain" + run, "handler")).getStatus())
                .isEqualTo(403);
        assertThat(call(as(get(BASE).queryParam("includeClosed", "true"), "judge" + run, "judge")).getStatus())
                .isEqualTo(200);
        assertThat(call(as(get(BASE).queryParam("includeClosed", "true"), "admin" + run, "admin")).getStatus())
                .isEqualTo(200);
        assertThat(call(get(BASE + "/me").accept(MEDIA_TYPE)).getStatus()).isEqualTo(401);
    }

    @Test
    void anOrgaAppointsJudgesOfOtherUsersButNeitherItselfNorOrgas() throws Exception {
        String orgaUser = "orga" + run;
        String orga = profile(orgaUser, "orga");
        String candidate = "cand" + run;
        String other = profile(candidate, "handler");
        // An orga sees only public profiles of other users (ADR-056).
        publish(other, candidate, "handler");

        // The policy allows it, so the change goes to Keycloak first, which the tests do not have.
        assertThat(call(as(put(BASE + "/" + other + "/roles"), orgaUser, "orga").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"handler\",\"judge\"]}")).getStatus()).isEqualTo(503);
        assertThat(call(as(put(BASE + "/" + other + "/roles"), orgaUser, "orga").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"handler\",\"orga\"]}")).getStatus()).isEqualTo(403);
        assertThat(call(as(put(BASE + "/" + orga + "/roles"), orgaUser, "orga").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"orga\",\"judge\"]}")).getStatus()).as("never on the own profile")
                .isEqualTo(403);
        assertThat(call(as(put(BASE + "/" + other + "/roles"), "judge" + run, "judge").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"handler\",\"judge\"]}")).getStatus()).as("a judge grants nothing")
                .isEqualTo(403);
    }

    @Test
    void theOwnerUsesTheSelfServiceAndClosesAndRestoresTheOwnProfile() throws Exception {
        String user = "self" + run;
        String own = profile(user, "handler");

        assertThat(call(as(put(BASE + "/" + own + "/roles"), user, "handler").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"handler\",\"commander\"]}")).getStatus())
                .as("self-service allowed; Keycloak missing").isEqualTo(503);
        assertThat(call(as(put(BASE + "/" + own + "/roles"), user, "handler").contentType(MEDIA_TYPE)
                .content("{\"roles\":[\"handler\",\"judge\"]}")).getStatus()).isEqualTo(403);

        assertThat(call(as(post(BASE + "/" + own + "/close"), user, "handler")).getStatus()).isEqualTo(200);
        assertThat(call(as(post(BASE + "/" + own + "/restore"), "other" + run, "handler")).getStatus())
                .isIn(403, 404);
        assertThat(call(as(post(BASE + "/" + own + "/restore"), user, "handler")).getStatus())
                .as("the owner restores the own profile").isEqualTo(200);
    }
}
