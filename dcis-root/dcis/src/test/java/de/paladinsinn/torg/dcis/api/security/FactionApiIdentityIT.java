/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.jayway.jsonpath.JsonPath;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Only {@code Orga} and {@code Admin} maintain factions (ADR-043), checked with real signed bearer tokens of an identity
 * provider. The identity provider is a WireMock server with declarative mappings (ADR-012): the token endpoint
 * ({@code mappings/dcis-identity/token-*.json}) issues the tokens of the users {@code orga-member},
 * {@code admin-member}, {@code handler-member}, {@code judge-member}, and {@code player-member}, and the key endpoint
 * ({@code mappings/dcis-identity/jwks.json}) publishes the public key that signed them. The tokens and the key are
 * fixtures under {@code __files/dcis-identity}; the private key was discarded after signing. Because the tokens are
 * fixtures, their issuer is the fixed name {@link #ISSUER}, and the DCIS reads the keys from the WireMock server.
 */
@WireMockTest
@ActiveProfiles("sso")
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
@SpringBootTest(properties = {
        "spring.security.oauth2.resourceserver.jwt.audiences=dcis",
        "spring.security.oauth2.resourceserver.jwt.issuer-uri=" + FactionApiIdentityIT.ISSUER,
        "spring.security.oauth2.client.provider.sso.issuer-uri=" + FactionApiIdentityIT.ISSUER,
        // The profile sso of torg-security needs the client of the login (fail fast, ADR-064).
        "spring.security.oauth2.client.registration.sso.client-id=dcis",
        "spring.security.oauth2.client.registration.sso.client-secret=syn-secret"
})
class FactionApiIdentityIT {
    /** The issuer of the token fixtures. */
    static final String ISSUER = "https://sso.example.invalid/realms/dcis-identity";
    private static final String REALM = "/realms/dcis-identity/protocol/openid-connect";
    private static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String BASE = "/api/faction";

    private static String identityProvider;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;
    private String run;

    @BeforeAll
    static void identityProvider(final WireMockRuntimeInfo wm) {
        identityProvider = wm.getHttpBaseUrl();
    }

    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> identityProvider + REALM + "/certs");
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        run = UUID.randomUUID().toString().substring(0, 8);
    }

    /** Asks the token endpoint of the identity provider for the token of a user (password grant). */
    private static String token(final String user) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(identityProvider + REALM + "/token"))
                .header(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "grant_type=password&client_id=dcis-api-test&username=" + user + "&password=synthetic"))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).as("token of %s", user).isEqualTo(200);
            return JsonPath.read(response.body(), "$.access_token");
        }
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B bearer(final B request, final String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String body(final String slug, final String name) {
        return "{\"slug\":\"" + slug + "\",\"name\":\"" + name + "\",\"cosm\":\"core-earth\"}";
    }

    @Test
    void orgaAndAdminCreateChangeAndDeleteFactions() throws Exception {
        for (String role : List.of("orga", "admin")) {
            String token = token(role + "-member");
            String slug = role + "-" + run;

            mvc.perform(bearer(post(BASE), token).contentType(MEDIA_TYPE).content(body(slug, "Faction " + run)))
                    .andExpect(status().isCreated());
            mvc.perform(bearer(put(BASE + "/" + slug), token).contentType(MEDIA_TYPE)
                            .content(body(slug, "Changed " + run)))
                    .andExpect(status().isOk());
            mvc.perform(bearer(delete(BASE + "/" + slug), token)).andExpect(status().isNoContent());
            mvc.perform(get(BASE + "/" + slug)).andExpect(status().isNotFound());
        }
    }

    @Test
    void handlersJudgesPlayersAndAnonymousCallersMayNotChangeFactions() throws Exception {
        for (String role : List.of("handler", "judge", "player")) {
            String token = token(role + "-member");

            mvc.perform(bearer(post(BASE), token).contentType(MEDIA_TYPE).content(body("denied-" + run, "Denied")))
                    .andExpect(status().isForbidden());
            mvc.perform(bearer(put(BASE + "/delphi-council"), token).contentType(MEDIA_TYPE)
                            .content(body("delphi-council", "Denied")))
                    .andExpect(status().isForbidden());
            mvc.perform(bearer(delete(BASE + "/delphi-council"), token)).andExpect(status().isForbidden());
            // Reading stays open with every token.
            mvc.perform(bearer(get(BASE + "/delphi-council"), token)).andExpect(status().isOk());
        }

        mvc.perform(post(BASE).contentType(MEDIA_TYPE).content(body("denied-" + run, "Denied")))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(BASE + "/delphi-council").contentType(MEDIA_TYPE).content(body("delphi-council", "Denied")))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete(BASE + "/delphi-council")).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE)).andExpect(status().isOk());
        mvc.perform(get(BASE + "/denied-" + run)).andExpect(status().isNotFound());
    }
}
