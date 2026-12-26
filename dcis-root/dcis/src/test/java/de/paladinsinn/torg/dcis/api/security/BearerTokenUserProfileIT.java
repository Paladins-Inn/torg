/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.api.BearerTokenApiTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The shared user profile of a bearer token, just in time (ADR-056, ADR-064): the first request of a token creates the
 * profile of its identity, a later one finds it again, a user name of another identity is refused with 401, and the
 * ownership of an operative follows the id of the profile, never the user name. The SSO client of torg-security, whose
 * service account changes the roles at Keycloak, is configured against a WireMock server without stubs (ADR-012): the
 * REST API writes no role to Keycloak, so the server never receives a request.
 */
@WireMockTest
class BearerTokenUserProfileIT extends BearerTokenApiTestSupport {
    private static final String REALM = "just-in-time";
    private static final String ISSUER = ISSUER_PREFIX + REALM;
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";

    private static String keycloak;

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbc;

    private MockMvc mvc;
    private String run;

    @BeforeAll
    static void keycloak(final WireMockRuntimeInfo wm) {
        keycloak = wm.getHttpBaseUrl();
    }

    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.client.provider.sso.issuer-uri", () -> keycloak + "/realms/" + REALM);
        registry.add("spring.security.oauth2.client.registration.sso.client-id", () -> "dcis-admin-test");
        registry.add("spring.security.oauth2.client.registration.sso.client-secret", () -> "syn-secret");
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
        WireMock.resetAllRequests();
    }

    /** A token {@code <user>_<groups>_<realm>} of the identity (issuer of the realm, subject {@code sub-<user>}). */
    private static MockHttpServletRequestBuilder token(
            final MockHttpServletRequestBuilder request, final String user, final String groups, final String realm) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_" + groups + "_" + realm);
    }

    private List<Map<String, Object>> profilesOf(final String issuer, final String subject) {
        return jdbc.queryForList("select id, user_name, name, publicly_visible from torg_user_profile "
                + "where issuer = ? and subject = ?", issuer, subject);
    }

    private long profilesNamed(final String userName) {
        return jdbc.queryForObject("select count(*) from torg_user_profile where user_name = ?", Long.class, userName);
    }

    private List<String> rolesOf(final Object profile) {
        return jdbc.queryForList("select role from torg_user_profile_role where user_profile_id = ? order by role",
                String.class, profile);
    }

    @Test
    void theFirstRequestCreatesTheProfileAndALaterOneFindsItWithoutWritingRolesToKeycloak() throws Exception {
        String user = "jit" + run;
        assertThat(profilesOf(ISSUER, "sub-" + user)).isEmpty();

        String first = mvc.perform(token(get("/api/user-profile/me"), user, "commander", REALM).accept(MEDIA_TYPE))
                .andReturn().getResponse().getContentAsString();

        List<Map<String, Object>> created = profilesOf(ISSUER, "sub-" + user);
        assertThat(created).singleElement().satisfies(row -> {
            assertThat(row.get("user_name")).isEqualTo(user);
            assertThat(row.get("name")).isEqualTo(user);
            assertThat(row.get("publicly_visible")).isEqualTo(false);
        });
        Object id = created.getFirst().get("id");
        assertThat((String) JsonPath.read(first, "$.id")).isEqualTo(id.toString());
        // The roles of the profile are exactly the roles of the token: the REST API adds no role (ADR-056).
        assertThat(rolesOf(id)).containsExactly("commander");

        String second = mvc.perform(token(get("/api/user-profile/me"), user, "commander", REALM).accept(MEDIA_TYPE))
                .andReturn().getResponse().getContentAsString();
        // A token with changed roles synchronizes the same profile; it creates no second one.
        mvc.perform(token(get("/api/user-profile/me"), user, "handler", REALM).accept(MEDIA_TYPE));

        assertThat((String) JsonPath.read(second, "$.id")).isEqualTo(id.toString());
        assertThat(profilesOf(ISSUER, "sub-" + user)).hasSize(1);
        assertThat(profilesNamed(user)).isEqualTo(1);
        assertThat(rolesOf(id)).containsExactly("handler");
        // The REST API neither writes nor reads roles at Keycloak, not even the group handler.
        WireMock.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void aTokenWhoseUserNameBelongsToAnotherIdentityIsRefused() throws Exception {
        String user = "taken" + run;
        mvc.perform(token(get("/api/user-profile/me"), user, "handler", REALM));
        assertThat(profilesNamed(user)).isEqualTo(1);

        MockHttpServletResponse refused = mvc.perform(token(get("/api/user-profile/me"), user, "handler",
                "another-realm")).andReturn().getResponse();
        MockHttpServletResponse refusedRead = mvc.perform(token(get("/api/operative"), user, "handler",
                "another-realm")).andReturn().getResponse();

        assertThat(refused.getStatus()).isEqualTo(401);
        assertThat(refusedRead.getStatus()).as("even a public read is refused with the token").isEqualTo(401);
        assertThat(profilesOf(ISSUER_PREFIX + "another-realm", "sub-" + user)).isEmpty();
        assertThat(profilesNamed(user)).isEqualTo(1);
        WireMock.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void theOwnershipOfAnOperativeFollowsTheProfileNotTheUserName() throws Exception {
        String user = "owner" + run;
        MockHttpServletResponse created = mvc.perform(token(post("/api/operative"), user, "handler", REALM)
                .contentType(MEDIA_TYPE).accept(MEDIA_TYPE)
                .content("{\"name\":\"Op-" + run + "\",\"cosm\":\"core-earth\"}")).andReturn().getResponse();
        assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
        String url = "/api/operative/" + JsonPath.read(created.getContentAsString(), "$.id");
        String profile = profilesOf(ISSUER, "sub-" + user).getFirst().get("id").toString();

        // The owner reads the owner and changes the operative.
        String own = mvc.perform(token(get(url), user, "handler", REALM).accept(MEDIA_TYPE)).andReturn()
                .getResponse().getContentAsString();
        assertThat((String) JsonPath.read(own, "$.owner")).isEqualTo(profile);
        assertThat((String) JsonPath.read(own, "$.ownerName")).isEqualTo(user);
        assertThat(mvc.perform(token(put(url), user, "handler", REALM).contentType(MEDIA_TYPE)
                .content("{\"name\":\"Renamed-" + run + "\"}")).andReturn().getResponse().getStatus()).isEqualTo(200);

        // A token with the user name of the owner but without the identity of the owner (no issuer, so no profile)
        // sees no owner and changes nothing.
        String impostor = mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_handler")
                .accept(MEDIA_TYPE)).andReturn().getResponse().getContentAsString();
        assertThat(impostor).doesNotContain("\"owner\"").doesNotContain("\"ownerName\"").contains("Renamed-" + run);
        assertThat(mvc.perform(put(url).header(HttpHeaders.AUTHORIZATION, "Bearer " + user + "_handler")
                        .contentType(MEDIA_TYPE).content("{\"name\":\"Hijacked-" + run + "\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(403);
        // A token with the user name of the owner and another identity is refused before it reaches the operative.
        assertThat(mvc.perform(token(put(url), user, "handler", "another-realm").contentType(MEDIA_TYPE)
                .content("{\"name\":\"Hijacked-" + run + "\"}")).andReturn().getResponse().getStatus()).isEqualTo(401);

        assertThat((String) JsonPath.read(mvc.perform(get(url).accept(MEDIA_TYPE)).andReturn().getResponse()
                .getContentAsString(), "$.name")).isEqualTo("Renamed-" + run);
        WireMock.verify(0, anyRequestedFor(anyUrl()));
    }

    /** The client registration {@code sso} as a bean, so Spring Boot asks no identity provider at the start. */
    @TestConfiguration(proxyBeanMethods = false)
    @Import(TestSsoRegistration.class)
    static class Sso {
    }
}
