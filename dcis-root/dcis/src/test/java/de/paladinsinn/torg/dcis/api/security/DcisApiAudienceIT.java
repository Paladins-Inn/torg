/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import de.paladinsinn.torg.dcis.TestSsoRegistration;
import de.paladinsinn.torg.dcis.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The REST API accepts only access tokens issued for the DCIS: the resource server validates the {@code aud} claim
 * against the client id of the DCIS, as the microservice Helm chart configures it, and the claim {@code typ} must be
 * {@code Bearer}. Tokens of the same realm for other clients and ID tokens of the DCIS are rejected, even with valid
 * signature and privileged groups. The identity provider is a WireMock server (ADR-012).
 */
@WireMockTest
@ActiveProfiles("sso")
@Import({TestcontainersConfiguration.class, TestSsoRegistration.class})
@SpringBootTest(properties = {"spring.security.oauth2.resourceserver.jwt.audiences=" + DcisApiAudienceIT.CLIENT_ID,
    // The profile sso of torg-security needs the client of the login (fail fast, ADR-064).
    "spring.security.oauth2.client.registration.sso.client-id=" + DcisApiAudienceIT.CLIENT_ID,
    "spring.security.oauth2.client.registration.sso.client-secret=syn-secret"})
class DcisApiAudienceIT {
    /** The client id of the DCIS, the audience of its access tokens. */
    static final String CLIENT_ID = "dcis";

    private static final String OPERATIVE = "/api/operative/" + UUID.randomUUID();

    private static String issuer;
    private static RSAKey key;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeAll
    static void identityProvider(final WireMockRuntimeInfo wm) throws Exception {
        issuer = wm.getHttpBaseUrl() + "/realms/delphi-council";
        key = new RSAKeyGenerator(2048).keyID("test").generate();
    }

    @DynamicPropertySource
    static void properties(final DynamicPropertyRegistry registry) {
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> issuer);
        registry.add("spring.security.oauth2.client.provider.sso.issuer-uri", () -> issuer);
    }

    @BeforeEach
    void setUp(final WireMockRuntimeInfo wm) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        WireMock.stubFor(get(urlEqualTo("/realms/delphi-council/.well-known/openid-configuration"))
                .willReturn(okJson("""
                        {"issuer":"%s","jwks_uri":"%s/jwks","subject_types_supported":["public"],
                         "response_types_supported":["code"],"id_token_signing_alg_values_supported":["RS256"]}
                        """.formatted(issuer, wm.getHttpBaseUrl()))));
        WireMock.stubFor(get(urlEqualTo("/jwks")).willReturn(okJson("{\"keys\":[" + key.toPublicJWK() + "]}")));
    }

    @Test
    void accessTokensForTheDcisAreAccepted() throws Exception {
        mvc.perform(delete(OPERATIVE).header("Authorization", "Bearer " + token(List.of(CLIENT_ID))))
                .andExpect(status().isNotFound());
        mvc.perform(delete(OPERATIVE).header("Authorization", "Bearer " + token(List.of("account", CLIENT_ID))))
                .andExpect(status().isNotFound());
    }

    @Test
    void tokensOfTheRealmForOtherClientsAreRejected() throws Exception {
        for (List<String> audience : List.of(List.of("account"), List.of("other-client"), List.<String>of())) {
            mvc.perform(delete(OPERATIVE).header("Authorization", "Bearer " + token(audience)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void idTokensAndTokensWithoutTypeAreRejected() throws Exception {
        for (String type : Arrays.asList("ID", null)) {
            mvc.perform(delete(OPERATIVE).header("Authorization", "Bearer " + token(List.of(CLIENT_ID), type)))
                    .andExpect(status().isUnauthorized());
        }
    }

    private static String token(final List<String> audience) throws Exception {
        return token(audience, "Bearer");
    }

    private static String token(final List<String> audience, final String type) throws Exception {
        Instant now = Instant.now();
        // Every token has an identity of its own: a user name belongs to one identity only (ADR-056).
        String subject = UUID.randomUUID().toString();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject(subject)
                .audience(audience)
                .issueTime(Date.from(now.minusSeconds(30)))
                .expirationTime(Date.from(now.plusSeconds(300)))
                .claim("preferred_username", "audience-" + subject)
                .claim("groups", List.of("/orga"))
                .claim("typ", type)
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}
