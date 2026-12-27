/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shared context, identity-provider stub and test-only credentials for the editorial integration suites.
 *
 * <p>The stub serves the file-based OIDC mappings under {@code src/test/resources/mappings} and is started once
 * per JVM, so suites extending this class share one application context. Subjects must be unique per suite.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "spring.liquibase.change-log=classpath:liquibase/catalog-schema-only.yaml",
        "spring.security.oauth2.client.registration.sso.provider=sso",
        "spring.security.oauth2.client.registration.sso.authorization-grant-type=authorization_code",
        "spring.security.oauth2.client.registration.sso.client-authentication-method=client_secret_post",
        "spring.security.oauth2.client.registration.sso.client-id=browser",
        "spring.security.oauth2.client.registration.sso.client-secret=fixture",
        "spring.security.oauth2.client.registration.sso.redirect-uri={baseUrl}/admin/login/oauth2/code/sso",
        "spring.security.oauth2.client.registration.sso.scope[0]=openid",
        "spring.security.oauth2.client.registration.sso.scope[1]=profile",
        "spring.security.oauth2.client.registration.sso.scope[2]=email",
        "spring.security.oauth2.resourceserver.jwt.audiences=" + EditorialTestSupport.API_AUDIENCE,
        // The user profiles of torg-security (ADR-064), as with the profile sso; synthetic test key only.
        "torg.security.enabled=true",
        "torg.security.web.enabled=true",
        "torg.security.api.enabled=true",
        "torg.security.role-policy.profile-list-roles=chief-editor",
        "torg.encryption.current-key=" + EditorialTestSupport.TEST_KEY_ID,
        "torg.encryption.keys." + EditorialTestSupport.TEST_KEY_ID + "=" + EditorialTestSupport.TEST_KEY})
public abstract class EditorialTestSupport {
    /** The id of the synthetic key of the field encryption of the tests. */
    public static final String TEST_KEY_ID = "test";
    /** A synthetic key of the field encryption: 32 bytes, Base64; tests only. */
    public static final String TEST_KEY = "dGVzdC1vbmx5LWZpZWxkLWVuY3J5cHRpb24ta2V5ISE=";
    public static final String ADMIN = "ROLE_ADMIN";
    public static final String CHIEF = "ROLE_CHIEF_EDITOR";
    /** The audience of the admin API, separate from the client id {@code browser} of the sign-in. */
    public static final String API_AUDIENCE = "browser";
    public static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String START = "/admin/oauth2/authorization/sso";
    private static final int ID_TOKEN_SECONDS = 600;
    private static final String PREFERRED_USERNAME = "preferred_username";
    protected static final WireMockServer IDP = startIdentityProvider();
    private static final RSAKey KEY = signingKey();

    @DynamicPropertySource
    static void identityProvider(DynamicPropertyRegistry props) {
        props.add("spring.security.oauth2.client.provider.sso.issuer-uri", EditorialTestSupport::issuer);
        props.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", EditorialTestSupport::issuer);
        // The same stub plays DriveThruRPG for the key stored in a profile (file-based mappings, ADR-012).
        props.add("drivethru.base-url", () -> IDP.baseUrl() + "/api/vBeta");
    }

    public static String issuer() {
        return IDP.baseUrl() + "/realms/torg";
    }

    public static String editorRole(String codexId) {
        return "ROLE_EDITOR_" + codexId;
    }

    /** Fixture UUID of a slot, as computed by {@code editorial-fixture-keys.sql}. */
    public static UUID fixtureId(String suite, int slot) {
        return md5Uuid("editorial:" + suite + ":" + slot);
    }

    /** Fixture UUID of a named extra record, as computed by suite-specific seeds such as the collection seed. */
    public static UUID fixtureId(String suite, String key) {
        return md5Uuid("editorial:" + suite + ":" + key);
    }

    /** A validated admin access token for the API audience; the roles become Keycloak groups. */
    public static String accessToken(String subject, Collection<String> roles) {
        return accessToken(subject, null, roles);
    }

    /** Like {@link #accessToken(String, Collection)} with a {@code preferred_username} claim unless {@code null}. */
    public static String accessToken(String subject, String preferredUsername, Collection<String> roles) {
        Map<String, Object> claims = new HashMap<>();
        if (preferredUsername != null) {
            claims.put(PREFERRED_USERNAME, preferredUsername);
        }
        return sign(subject, API_AUDIENCE, roles, ID_TOKEN_SECONDS, null, claims);
    }

    /** Performs the production OIDC authorization-code callback and returns the admin session. */
    public static MockHttpSession browserLogin(MockMvc mvc, String subject, Collection<String> roles) throws Exception {
        return browserLogin(mvc, subject, null, roles);
    }

    /** Like {@link #browserLogin(MockMvc, String, Collection)} with a {@code preferred_username} unless {@code null}. */
    public static MockHttpSession browserLogin(MockMvc mvc, String subject, String preferredUsername,
                                               Collection<String> roles) throws Exception {
        var start = mvc.perform(MockMvcRequestBuilders.get(START)).andExpect(status().is3xxRedirection()).andReturn();
        var session = (MockHttpSession) start.getRequest().getSession(false);
        var query = UriComponentsBuilder.fromUriString(start.getResponse().getRedirectedUrl()).build().getQueryParams();
        String code = UUID.randomUUID().toString();
        String access = accessToken(subject, preferredUsername, roles);
        String id = sign(subject, "browser", roles, ID_TOKEN_SECONDS, query.getFirst("nonce"),
                preferredUsername == null ? Map.of() : Map.of(PREFERRED_USERNAME, preferredUsername));
        IDP.stubFor(post(urlEqualTo("/token")).withRequestBody(containing("code=" + code))
                .willReturn(okJson("{\"access_token\":\"" + access + "\",\"token_type\":\"Bearer\",\"expires_in\":600,"
                        + "\"id_token\":\"" + id + "\"}")));
        mvc.perform(MockMvcRequestBuilders.get("/admin/login/oauth2/code/sso").session(session).param("code", code)
                        .param("state", UriUtils.decode(query.getFirst("state"), StandardCharsets.UTF_8)))
                .andExpect(status().is3xxRedirection());
        return session;
    }

    /**
     * Starts the OIDC sign-in at {@code start} (for example with the parameter {@code returnTo}) in the given session,
     * performs the production callback, and returns its result, whose redirect is the landing page.
     */
    public static MvcResult signInFrom(MockMvc mvc, String start, MockHttpSession session, String subject,
                                       Collection<String> roles) throws Exception {
        var request = MockMvcRequestBuilders.get(java.net.URI.create(start));
        if (session != null) {
            request.session(session);
        }
        var started = mvc.perform(request).andExpect(status().is3xxRedirection()).andReturn();
        var signIn = (MockHttpSession) started.getRequest().getSession(false);
        var query = UriComponentsBuilder.fromUriString(started.getResponse().getRedirectedUrl()).build()
                .getQueryParams();
        String code = UUID.randomUUID().toString();
        String id = sign(subject, "browser", roles, ID_TOKEN_SECONDS, query.getFirst("nonce"), Map.of());
        IDP.stubFor(post(urlEqualTo("/token")).withRequestBody(containing("code=" + code))
                .willReturn(okJson("{\"access_token\":\"" + accessToken(subject, roles) + "\",\"token_type\":\"Bearer\","
                        + "\"expires_in\":600,\"id_token\":\"" + id + "\"}")));
        return mvc.perform(MockMvcRequestBuilders.get("/admin/login/oauth2/code/sso").session(signIn)
                        .param("code", code)
                        .param("state", UriUtils.decode(query.getFirst("state"), StandardCharsets.UTF_8)))
                .andExpect(status().is3xxRedirection()).andReturn();
    }

    private static String sign(String subject, String audience, Collection<String> roles, long seconds,
                               String nonce, Map<String, ?> extraClaims) {
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer(issuer()).subject(subject).audience(audience)
                .issueTime(Date.from(now.minusSeconds(30))).expirationTime(Date.from(now.plusSeconds(seconds)))
                .claim("groups", groups(roles))
                // Keycloak marks ID tokens (with a nonce) typ=ID and access tokens typ=Bearer.
                .claim("typ", nonce != null ? "ID" : "Bearer");
        if (nonce != null) {
            claims.claim("nonce", nonce);
        }
        extraClaims.forEach(claims::claim);
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("editorial-test").build(), claims.build());
        try {
            jwt.sign(new RSASSASigner(KEY));
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
        return jwt.serialize();
    }

    private static UUID md5Uuid(String value) {
        try {
            String hex = HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8)));
            return UUID.fromString(hex.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static WireMockServer startIdentityProvider() {
        var server = new WireMockServer(wireMockConfig().dynamicPort().usingFilesUnderDirectory("src/test/resources"));
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        return server;
    }

    private static RSAKey signingKey() {
        try {
            var key = new RSAKeyGenerator(2048).keyID("editorial-test").generate();
            IDP.stubFor(get(urlEqualTo("/jwks")).willReturn(okJson("{\"keys\":[" + key.toPublicJWK() + "]}")));
            return key;
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** The Keycloak group paths of the roles (ADR-025, ADR-064); other names become groups that grant nothing. */
    private static List<String> groups(Collection<String> roles) {
        return roles.stream().map(role -> "ROLE_CHIEF_EDITOR".equals(role) ? "/torg-codex/chief-editor"
                : ADMIN.equals(role) ? "/torg-codex/admin"
                : role.startsWith("ROLE_EDITOR_") ? "/torg-codex/editors/" + role.substring("ROLE_EDITOR_".length())
                : "/torg-codex/" + role).toList();
    }

    /**
     * @param db      the database of the test.
     * @param subject the subject of a user who signed in.
     * @return the id of the user profile of the subject, which is the editor id of the audit (ADR-064).
     */
    public static UUID profileId(org.springframework.jdbc.core.JdbcTemplate db, String subject) {
        return db.queryForObject("select id from torg_user_profile where issuer = ? and subject = ?", UUID.class,
                issuer(), subject);
    }

    /**
     * The editor id of a subject for audit rows written by the test itself: the id of its user profile, which a
     * synthetic profile provides if the subject never signed in (ADR-064).
     *
     * @param db      the database of the test.
     * @param subject the subject of the editor.
     * @return the id of the user profile.
     */
    public static UUID actor(org.springframework.jdbc.core.JdbcTemplate db, String subject) {
        var ids = db.queryForList("select id from torg_user_profile where issuer = ? and subject = ?", UUID.class,
                issuer(), subject);
        if (!ids.isEmpty()) {
            return ids.getFirst();
        }
        UUID id = UUID.randomUUID();
        db.update("insert into torg_user_profile (id, version, created, modified, issuer, subject, user_name) "
                + "values (?, 0, now(), now(), ?, ?, ?)", id, issuer(), subject, "syn-" + subject);
        return id;
    }
}
