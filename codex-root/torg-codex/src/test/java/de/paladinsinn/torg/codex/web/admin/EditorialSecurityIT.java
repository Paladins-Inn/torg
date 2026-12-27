/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.admin;

import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.Date;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_METHOD;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.BEFORE_TEST_METHOD;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Production admin security chains with a WireMock identity provider (annotation-based server, file-based OIDC
 * mappings), the registration {@code sso}, and the user profiles of torg-security (ADR-064). It covers credentials
 * (issuer, audience, expiry, exact group roles), the one session of the reader and the admin surfaces, the profile
 * lifecycle, and the grants of the Keycloak groups; it runs real catalog operations of the {@code secured} fixture
 * suite (seeded and removed around every test, because the issuer is only known once the WireMock server started)
 * for chief, non-editor, editor of an unknown publication, A-only and A+B editors on both surfaces, including
 * marker-free A+B records, foreign positive and negated markers, and expiry and renewal with changed claims.
 */
@WireMockTest
@Import({TestcontainersConfiguration.class, EditorialSecurityIT.Probe.class, AdminNotificationsFixture.class})
@Sql(scripts = {"/sql/editorial-suite-security.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql"}, executionPhase = BEFORE_TEST_METHOD,
        config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED))
@Sql(scripts = {"/sql/editorial-suite-security.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-created-cleanup.sql", "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_METHOD,
        config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED))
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
        "spring.security.oauth2.resourceserver.jwt.audiences=browser",
        "torg.security.enabled=true",
        "torg.encryption.current-key=" + EditorialTestSupport.TEST_KEY_ID,
        "torg.encryption.keys." + EditorialTestSupport.TEST_KEY_ID + "=" + EditorialTestSupport.TEST_KEY})
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialSecurityIT {
    static String issuer;
    static RSAKey key;
    private final WebApplicationContext context;
    MockMvc mvc;
    static final String API = "/api/admin/security-probe";
    static final String START = "/admin/oauth2/authorization/sso";
    final String subject = java.util.UUID.randomUUID().toString();

    @org.springframework.boot.test.context.TestComponent
    @org.springframework.web.bind.annotation.RestController
    record Probe(EditorialPermissionsPort permissions) {
        @org.springframework.web.bind.annotation.GetMapping({"/admin/security-grants", "/api/admin/security-grants"})
        String grants() {
            return String.join(",", permissions.current().publicationIds());
        }
    }

    private final org.springframework.jdbc.core.JdbcTemplate profiles;
    private final AccountLifecycle accounts;
    private final AdminNotificationsFixture notificationFixture;
    private final org.springframework.transaction.support.TransactionTemplate transactions;

    @BeforeAll
    static void configure(WireMockRuntimeInfo wm) throws Exception {
        issuer = wm.getHttpBaseUrl() + "/realms/torg";
        key = new RSAKeyGenerator(2048).keyID("test").generate();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry props) {
        props.add("spring.security.oauth2.client.provider.sso.issuer-uri", () -> issuer);
        props.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> issuer);
    }

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlEqualTo("/jwks"))
                .willReturn(okJson("{\"keys\":[" + key.toPublicJWK() + "]}")));
    }

    @Test
    void unauthenticatedSurfacesRemainDistinct() throws Exception {
        mvc.perform(get(API)).andExpect(status().isUnauthorized()).andExpect(header().doesNotExist("Location"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        mvc.perform(get("/admin/notifications/stream")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    /** Spring Boot's decoder validates issuer, audience, expiry (clock skew 60 seconds), and typ=Bearer (no ID token). */
    @Test
    void verifiesIssuerAudienceExpiryAndExactRoles() throws Exception {
        for (String invalid : List.of(token("browser", "ROLE_CHIEF_EDITOR", 300, "id-token-nonce"),
                token("reader", "ROLE_CHIEF_EDITOR", 300, null),
                token("https://foreign.example.test/realm", "browser", List.of("ROLE_CHIEF_EDITOR"), 300, null),
                token("browser", "ROLE_CHIEF_EDITOR", -EXPIRED_BEYOND_CLOCK_SKEW, null))) {
            mvc.perform(get(API).header("Authorization", "Bearer " + invalid)).andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate", "Bearer error=\"invalid_token\""));
        }
        for (String role : List.of("ROLE_fixture-a", "chief_editor")) {
            mvc.perform(get(API).header("Authorization", "Bearer " + token("browser", role, 300, null)))
                    .andExpect(status().isForbidden());
        }
        profileUnchangedForLong();
        // The group /torg-codex/editors/CHIEF makes an editor of the publication "CHIEF", never the chief editor.
        mvc.perform(get("/api/admin/security-grants")
                        .header("Authorization", "Bearer " + token("browser", "ROLE_EDITOR_CHIEF", 300, null)))
                .andExpect(status().isOk()).andExpect(content().string("CHIEF"));
        profileUnchangedForLong();
        mvc.perform(get(API).header("Authorization", "Bearer " + token("browser", "ROLE_CHIEF_EDITOR", 300, null)))
                .andExpect(status().isNotFound()).andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
    }

    /** One session, one security context (ADR-064): the sign-in lives in the reader context; logout ends it all. */
    @Test
    void oidcSignInUsesTheOneSecurityContextAndLogoutEndsTheWholeSession() throws Exception {
        var session = browserLogin("ROLE_CHIEF_EDITOR", 300);
        assertThat(session.getAttribute("SPRING_SECURITY_CONTEXT")).isNotNull();
        assertThat(session.getAttribute("EDITORIAL_SECURITY_CONTEXT")).isNull();
        // The admin API stays stateless: a browser session is no credential there.
        mvc.perform(get(API).session(session)).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/security-probe").session(session)).andExpect(status().isNotFound());
        // The reader pages see the same sign-in.
        mvc.perform(get("/logout").session(session)).andExpect(status().isOk());
        mvc.perform(post("/admin/logout").session(session)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/logout").session(session)).andExpect(status().isForbidden());
        assertThat(session.isInvalid()).isFalse();
        mvc.perform(post("/logout").session(session)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/admin/security-probe")).andExpect(status().is3xxRedirection());
    }

    /** The first OIDC sign-in creates the user profile (ADR-064); its id is the editor id. */
    @Test
    void theFirstSignInCreatesTheUserProfile() throws Exception {
        assertThat(profiles.queryForList("select id from torg_user_profile where issuer = ? and subject = ?",
                java.util.UUID.class, issuer, subject)).isEmpty();
        browserLogin("ROLE_CHIEF_EDITOR", 300);
        assertThat(profiles.queryForObject("select count(*) from torg_user_profile where issuer = ? and subject = ?",
                Integer.class, issuer, subject)).isEqualTo(1);
        assertThat(profiles.queryForList("select role from torg_user_profile_role r join torg_user_profile p "
                + "on p.id = r.user_profile_id where p.subject = ?", String.class, subject)).containsExactly("chief-editor");
    }

    @Test
    void notificationsUseTheAuthenticatedAdminSession() throws Exception {
        notificationFixture.assertAuthorizedNotifications(mvc, browserLogin("ROLE_CHIEF_EDITOR", 300));
    }

    @Test
    void anEditorOfOnePublicationIsGrantedExactlyThatPublicationOnBothSurfaces() throws Exception {
        String role = "ROLE_EDITOR_security-a";
        var plain = token("browser", role, 300, null);
        mvc.perform(get("/api/admin/security-grants").header("Authorization", "Bearer " + plain))
                .andExpect(status().isOk()).andExpect(content().string("security-a"))
                .andExpect(header().doesNotExist("WWW-Authenticate"));
        var session = browserLogin(role, 300);
        mvc.perform(get("/admin/security-grants").session(session)).andExpect(content().string("security-a"));
        verify(0, postRequestedFor(urlEqualTo("/token")).withRequestBody(containing("uma-ticket")));
        verify(0, postRequestedFor(urlPathMatching("/realms/torg/authz/.*")));
    }

    @Test
    void closingAnAccountDeniesExistingCredentials() throws Exception {
        var session = browserLogin("ROLE_CHIEF_EDITOR",300);
        var id = profiles.queryForObject("select id from torg_user_profile where issuer = ? and subject = ?",
                java.util.UUID.class, issuer, subject);
        assertThat(accounts.close(id)).isTrue();
        mvc.perform(get("/admin/notifications/stream").session(session)).andExpect(status().isForbidden());
        mvc.perform(get(API).header("Authorization","Bearer " + token("browser","ROLE_CHIEF_EDITOR",300,null)))
                .andExpect(status().isForbidden());
    }

    /** The session is no longer bound to the expiry of the tokens (ADR-064); it follows the session timeout. */
    @Test void theSessionOutlivesTheLifetimeOfTheIdToken() throws Exception {
        var session = browserLogin("ROLE_CHIEF_EDITOR",4);
        mvc.perform(get("/admin/security-probe").session(session)).andExpect(status().isNotFound());
        Instant deadline = Instant.now().plusSeconds(5);
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(8)).until(() -> Instant.now().isAfter(deadline));
        mvc.perform(get("/admin/security-probe").session(session)).andExpect(status().isNotFound());
    }

    @Test
    void realOperationsHaveTheSameOutcomesOnBothSurfaces() throws Exception {
        for (var persona : List.of(CHIEF_EDITOR, A_ONLY, A_AND_B)) {
            String token = apiToken(persona);
            var session = browserLogin(persona.roles(), 300);
            var expected = persona.visible().stream().sorted().map(slot -> "Editorial spell " + slot).toList();
            assertThat(apiNames(token)).as("%s API search", persona.label()).containsExactlyElementsOf(expected);
            assertThat(browserNames(session)).as("%s browser search", persona.label()).containsExactlyElementsOf(expected);
            for (int slot = 3; slot <= 8; slot++) {
                int status = persona.visible().contains(slot) ? 200 : 404;
                var api = api("GET", SPELLS + "/" + spell(slot), token, null, null);
                var page = mvc.perform(get(EDITOR + "/" + spell(slot)).session(session)).andReturn().getResponse();
                assertThat(api.getStatus()).as("%s API read %d", persona.label(), slot).isEqualTo(status);
                assertThat(page.getStatus()).as("%s browser read %d", persona.label(), slot).isEqualTo(status);
                if (status == 404) {
                    assertThat(api.getContentAsString()).doesNotContain("draft").doesNotContain("passage");
                    assertThat(page.getContentAsString()).doesNotContain("draft").doesNotContain("passage");
                }
            }
            for (int slot = 4; slot <= 7; slot++) {
                int status = persona.visible().contains(slot) ? 200 : 404;
                var validated = api("POST", SPELLS + "/drafts", token, draft(spell(slot), "Parity draft."), null);
                var previewed = preview(session, slot, "Parity draft.");
                assertThat(validated.getStatus()).as("%s API validation %d", persona.label(), slot).isEqualTo(status);
                assertThat(previewed.getStatus()).as("%s browser preview %d", persona.label(), slot).isEqualTo(status);
                assertThat(previewed.getContentAsString().contains("Simulated reader")).isEqualTo(status == 200);
            }
        }
    }

    @Test
    void savesOfSharedRecordsAndForeignMarkersAreAuthorizedAlike() throws Exception {
        String secret = "Confidential save words";
        String token = apiToken(A_ONLY);
        var session = browserLogin(A_ONLY.roles(), 300);
        for (int slot : List.of(5, 7)) {
            var api = api("PATCH", SPELLS + "/" + spell(slot), token, change("text", secret), "\"0\"");
            var browser = save(session, slot, "0", Map.of("values.text", secret));
            assertThat(api.getStatus()).as("API save %d", slot).isEqualTo(404);
            assertThat(browser.getStatus()).as("browser save %d", slot).isEqualTo(404);
            assertThat(api.getContentAsString() + browser.getContentAsString()).doesNotContain(secret)
                    .doesNotContain("passage").doesNotContain("Plain draft");
        }
        for (String marker : List.of("<IF:" + B + ">", "<IF:!" + B + ">")) {
            String text = "Plain draft. " + marker + secret + "</IF>";
            assertThat(api("POST", SPELLS + "/drafts", token, draft(spell(4), text), null).getStatus()).isEqualTo(403);
            var api = api("PATCH", SPELLS + "/" + spell(4), token, change("text", text), etag(4));
            assertThat(api.getStatus()).as("API %s", marker).isEqualTo(403);
            assertThat(api.getContentAsString()).doesNotContain(secret);
            assertThat(save(session, 4, revisionOf(4), Map.of("values.text", text)).getStatus())
                    .as("browser %s", marker).isEqualTo(403);
            assertThat(preview(session, 4, text).getContentAsString()).doesNotContain(secret)
                    .contains("cannot be previewed");
        }
        assertThat(text(4)).isEqualTo("Plain draft.");

        assertThat(api("PATCH", SPELLS + "/" + spell(4), token, change("castingTime", "1 round"), etag(4)).getStatus())
                .isEqualTo(200);
        assertThat(save(session, 4, revisionOf(4), Map.of("values.castingTime", "2 rounds")).getStatus()).isEqualTo(303);

        String both = apiToken(A_AND_B);
        var bothSession = browserLogin(A_AND_B.roles(), 300);
        String negated = "Plain draft. <IF:!" + B + ">Alternative.</IF>";
        assertThat(api("PATCH", SPELLS + "/" + spell(5), both, change("text", negated), etag(5)).getStatus())
                .isEqualTo(200);
        assertThat(save(bothSession, 5, revisionOf(5), Map.of("values.text", negated + " Saved.")).getStatus())
                .isEqualTo(303);
        assertThat(text(5)).isEqualTo(negated + " Saved.");
    }

    @Test
    void identitiesWithoutUsableEditorialGrantsAreDeniedOnBothSurfaces() throws Exception {
        String reader = token("browser", List.of("ROLE_" + A), 300, null);
        for (String path : List.of(SPELLS, SPELLS + "/" + spell(4))) {
            var denied = api("GET", path, reader, null, null);
            assertThat(denied.getStatus()).as("non-editor %s", path).isEqualTo(403);
            assertThat(denied.getContentAsString()).doesNotContain("Editorial spell");
        }
        // A sign-in without an editorial group succeeds and creates the profile, but the admin pages answer 403.
        var signedIn = callback(List.of("ROLE_" + A), 300);
        assertThat(signedIn.getResponse().getStatus()).isEqualTo(302);
        mvc.perform(get(EDITOR).session((MockHttpSession) signedIn.getRequest().getSession(false)))
                .andExpect(status().isForbidden());

        // An editor group of a publication without records grants access to nothing.
        String unassigned = "ROLE_EDITOR_" + SUITE + "-none";
        String unassignedToken = token("browser", List.of(unassigned), 300, null);
        assertThat(apiNames(unassignedToken)).isEmpty();
        assertThat(api("GET", SPELLS + "/" + spell(4), unassignedToken, null, null).getStatus()).isEqualTo(404);
        var unassignedSession = browserLogin(List.of(unassigned), 300);
        assertThat(browserNames(unassignedSession)).isEmpty();
        assertThat(mvc.perform(get(EDITOR + "/" + spell(4)).session(unassignedSession)).andReturn().getResponse()
                .getStatus()).isEqualTo(404);

        // A record of a foreign publication is indistinguishable from a missing one.
        String plain = token("browser", A_ONLY.roles(), 300, null);
        var hidden = api("GET", SPELLS + "/" + spell(6), plain, null, null);
        var missing = api("GET", SPELLS + "/" + java.util.UUID.randomUUID(), plain, null, null);
        assertThat(hidden.getStatus()).isEqualTo(404);
        assertThat(missing.getStatus()).isEqualTo(404);
        assertThat(hidden.getHeader("WWW-Authenticate")).isNull();
        assertThat(hidden.getContentAsString()).isEqualTo(missing.getContentAsString()).doesNotContain(B);
    }

    @Test
    void expiryAndRenewalAuthorizeOnlyFromCurrentClaims() throws Exception {
        String secret = "Renewal secret words";
        String roleA = A_ONLY.roles().getFirst();
        String roleB = "ROLE_EDITOR_" + B;
        var expired = api("GET", SPELLS + "/" + spell(4), token("browser", List.of(roleA),
                -EXPIRED_BEYOND_CLOCK_SKEW, null), null, null);
        assertThat(expired.getStatus()).isEqualTo(401);
        assertThat(expired.getHeader("Location")).isNull();
        String renewed = token("browser", List.of(roleB), 300, null);
        assertThat(apiNames(renewed)).doesNotContain("Editorial spell 4");
        for (var response : List.of(api("GET", SPELLS + "/" + spell(4), renewed, null, null),
                api("POST", SPELLS + "/drafts", renewed, draft(spell(4), secret), null),
                api("PATCH", SPELLS + "/" + spell(4), renewed, change("text", secret), etag(4)))) {
            assertThat(response.getStatus()).isEqualTo(404);
            assertThat(response.getContentAsString()).doesNotContain(secret).doesNotContain("Plain draft");
        }
        assertThat(api("GET", SPELLS, token("browser", List.of("ROLE_" + B), 300, null), null, null)
                .getStatus()).isEqualTo(403);

        var session = browserLogin(List.of(roleA), 300);
        var opened = mvc.perform(get(EDITOR + "/" + spell(4)).session(session)).andReturn().getResponse();
        assertThat(opened.getStatus()).isEqualTo(200);
        String revision = revision(opened);

        // A new sign-in takes the roles of its own token: the grant of A is gone.
        var renewedSession = browserLogin(List.of(roleB), 300);
        for (var response : List.of(save(renewedSession, 4, revision, Map.of("values.text", secret)),
                preview(renewedSession, 4, secret))) {
            assertThat(response.getStatus()).isEqualTo(404);
            assertThat(response.getContentAsString()).doesNotContain(secret).doesNotContain("Plain draft");
        }
        var readerOnly = callback(List.of("ROLE_" + B), 300);
        assertThat(readerOnly.getResponse().getStatus()).isEqualTo(302);
        mvc.perform(get(EDITOR).session((MockHttpSession) readerOnly.getRequest().getSession(false)))
                .andExpect(status().isForbidden());
        assertThat(text(4)).doesNotContain(secret);

        mvc.perform(get("/login")).andExpect(status().isOk());
        String chief = apiToken(CHIEF_EDITOR);
        var admin = browserLogin(CHIEF_EDITOR.roles(), 300);
        for (int slot : List.of(3, 4)) {
            var anonymous = mvc.perform(get("/api/spells/" + spell(slot))).andReturn().getResponse();
            var bearer = mvc.perform(get("/api/spells/" + spell(slot)).header("Authorization", "Bearer " + chief))
                    .andReturn().getResponse();
            var adminSession = mvc.perform(get("/api/spells/" + spell(slot)).session(admin)).andReturn().getResponse();
            for (var reader : List.of(bearer, adminSession)) {
                assertThat(reader.getStatus()).as("reader API %d", slot).isEqualTo(anonymous.getStatus());
                assertThat(reader.getContentAsString()).isEqualTo(anonymous.getContentAsString());
            }
            assertThat(anonymous.getContentAsString()).doesNotContain("<IF:").doesNotContain(secret);
            assertThat(mvc.perform(get("/spells/" + spell(slot)).session(admin)).andReturn().getResponse().getStatus())
                    .as("reader page %d", slot)
                    .isEqualTo(mvc.perform(get("/spells/" + spell(slot))).andReturn().getResponse().getStatus());
        }
        assertThat(mvc.perform(get(SPELLS).header("Authorization", "ApiKey reader-key")).andReturn().getResponse()
                .getStatus()).isEqualTo(401);
    }

    MockHttpSession browserLogin(String role, long lifetime) throws Exception {
        return browserLogin(List.of(role), lifetime);
    }

    MockHttpSession browserLogin(List<String> roles, long lifetime) throws Exception {
        var callback = callback(roles, lifetime);
        assertThat(callback.getResponse().getStatus()).as("OIDC callback").isEqualTo(302);
        return (MockHttpSession) callback.getRequest().getSession(false);
    }

    /** Runs the production authorization-code callback for an identity carrying {@code roles}. */
    MvcResult callback(List<String> roles, long lifetime) throws Exception {
        var start = mvc.perform(get(START)).andExpect(status().is3xxRedirection()).andReturn();
        var session = (MockHttpSession) start.getRequest().getSession(false);
        var query = UriComponentsBuilder.fromUriString(start.getResponse().getRedirectedUrl()).build().getQueryParams();
        var access = token("browser", roles, 600, null);
        var id = token("browser", roles, lifetime, query.getFirst("nonce"));
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlEqualTo("/token"))
                .withRequestBody(containing("grant_type=authorization_code"))
                .willReturn(okJson("{\"access_token\":\"" + access + "\",\"token_type\":\"Bearer\",\"expires_in\":600,\"id_token\":\"" + id + "\"}")));
        return mvc.perform(get("/admin/login/oauth2/code/sso").session(session).param("code", "fixture-code")
                .param("state", org.springframework.web.util.UriUtils.decode(query.getFirst("state"), java.nio.charset.StandardCharsets.UTF_8)))
                .andReturn();
    }

    String token(String audience, String role, long seconds, String nonce) throws Exception {
        return token(audience, List.of(role), seconds, nonce);
    }

    String token(String audience, List<String> roles, long seconds, String nonce) throws Exception {
        return token(issuer, audience, roles, seconds, nonce);
    }

    /** A token signed with the realm's key; the roles become Keycloak groups. */
    String token(String tokenIssuer, String audience, List<String> roles, long seconds, String nonce) throws Exception {
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer(tokenIssuer).subject(subject).audience(audience)
                .issueTime(Date.from(now.minusSeconds(EXPIRED_BEYOND_CLOCK_SKEW + 30)))
                .expirationTime(Date.from(now.plusSeconds(seconds)))
                .claim("groups", groups(roles))
                // Keycloak marks ID tokens (with a nonce) typ=ID and access tokens typ=Bearer.
                .claim("typ", nonce != null ? "ID" : "Bearer");
        if (nonce != null) claims.claim("nonce", nonce);
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(), claims.build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    static final String SUITE = "secured";
    static final String A = SUITE + "-a";
    static final String B = SUITE + "-b";
    static final String SPELLS = "/api/admin/catalog/spells";
    static final String EDITOR = "/admin/catalog/spells";
    static final String MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    /** Seconds past expiry that exceed the clock skew of 60 seconds of Spring Boot's decoder. */
    static final long EXPIRED_BEYOND_CLOCK_SKEW = 120;
    static final java.util.regex.Pattern REVISION = java.util.regex.Pattern.compile("name=\"revision\" value=\"([^\"]+)\"");
    static final java.util.regex.Pattern HIT = java.util.regex.Pattern.compile("data-record=\"[^\"]+\">([^<]+)<");

    /**
     * An editorial identity of the parity matrix.
     * @param label name in assertion messages
     * @param roles editorial role claims
     * @param visible fixture slots of the spells the identity may edit
     */
    record Persona(String label, List<String> roles, java.util.Set<Integer> visible) { }

    static final Persona CHIEF_EDITOR = new Persona("chief", List.of("ROLE_CHIEF_EDITOR"),
            java.util.Set.of(3, 4, 5, 6, 7, 8));
    static final Persona A_ONLY = new Persona("A-only", List.of("ROLE_EDITOR_" + A), java.util.Set.of(4));
    static final Persona A_AND_B = new Persona("A+B", List.of("ROLE_EDITOR_" + A, "ROLE_EDITOR_" + B),
            java.util.Set.of(4, 5, 6, 7));

    static java.util.UUID spell(int slot) {
        return EditorialTestSupport.fixtureId(SUITE, slot);
    }

    String apiToken(Persona persona) throws Exception {
        return token("browser", persona.roles(), 300, null);
    }

    /**
     * The last change of the profile is long ago: the tokens of these tests stand for the roles that Keycloak has now, and
     * only a token that is newer than the last change synchronizes the profile (ADR-064).
     */
    void profileUnchangedForLong() {
        profiles.update("update torg_user_profile set modified = created - interval '1 day' where subject = ?", subject);
    }

    org.springframework.mock.web.MockHttpServletResponse api(String method, String path, String token, String body,
                                                             String ifMatch) throws Exception {
        profileUnchangedForLong();
        var request = org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .request(org.springframework.http.HttpMethod.valueOf(method), path)
                .header("Authorization", "Bearer " + token).accept(MEDIA_TYPE);
        if (path.equals(SPELLS) && "GET".equals(method)) {
            request.param("q", "Editorial spell");
        }
        if (body != null) {
            request.contentType(MEDIA_TYPE).content(body);
        }
        if (ifMatch != null) {
            request.header("If-Match", ifMatch);
        }
        var response = mvc.perform(request).andReturn().getResponse();
        assertThat(response.getHeader("Location")).as("no interactive redirect").satisfiesAnyOf(
                location -> assertThat(location).isNull(), location -> assertThat(location).startsWith(SPELLS));
        assertThat(response.getHeader("Cache-Control")).contains("no-store");
        return response;
    }

    List<String> apiNames(String token) throws Exception {
        var response = api("GET", SPELLS, token, null, null);
        assertThat(response.getStatus()).isEqualTo(200);
        @SuppressWarnings("unchecked")
        var items = (List<Map<String, Object>>) org.springframework.boot.json.JsonParserFactory.getJsonParser()
                .parseMap(response.getContentAsString()).get("items");
        return items.stream().map(item -> (String) item.get("name")).toList();
    }

    List<String> browserNames(MockHttpSession session) throws Exception {
        var response = mvc.perform(get(EDITOR).param("q", "Editorial spell").session(session)).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        var names = new java.util.ArrayList<String>();
        var matcher = HIT.matcher(response.getContentAsString());
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    org.springframework.mock.web.MockHttpServletResponse save(MockHttpSession session, int slot, String revision,
                                                              Map<String, String> values) throws Exception {
        var request = post(EDITOR + "/" + spell(slot)).session(session).param("revision", revision)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf());
        values.forEach(request::param);
        return mvc.perform(request).andReturn().getResponse();
    }

    org.springframework.mock.web.MockHttpServletResponse preview(MockHttpSession session, int slot, String text)
            throws Exception {
        return mvc.perform(post(EDITOR + "/" + spell(slot) + "/preview").session(session).header("HX-Request", "true")
                .param("values.text", text)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andReturn().getResponse();
    }

    String etag(int slot) throws Exception {
        return api("GET", SPELLS + "/" + spell(slot), apiToken(CHIEF_EDITOR), null, null).getHeader("ETag");
    }

    String revisionOf(int slot) throws Exception {
        return etag(slot).replace("\"", "");
    }

    @SuppressWarnings("unchecked")
    String text(int slot) throws Exception {
        var record = api("GET", SPELLS + "/" + spell(slot), apiToken(CHIEF_EDITOR), null, null);
        return (String) ((Map<String, Object>) org.springframework.boot.json.JsonParserFactory.getJsonParser()
                .parseMap(record.getContentAsString()).get("values")).get("text");
    }

    static String revision(org.springframework.mock.web.MockHttpServletResponse page) throws Exception {
        var matcher = REVISION.matcher(page.getContentAsString());
        assertThat(matcher.find()).as("revision field").isTrue();
        return matcher.group(1);
    }

    static String draft(java.util.UUID record, String text) {
        return "{\"record\":\"" + record + "\",\"change\":" + change("text", text) + "}";
    }

    static String change(String field, String value) {
        return "{\"values\":{\"" + field + "\":" + org.springframework.boot.json.JsonWriter.standard().writeToString(value) + "}}";
    }

    /** The Keycloak group paths of editorial roles (ADR-025); other names become groups that grant nothing. */
    private static List<String> groups(Collection<String> roles) {
        return roles.stream().map(role -> "ROLE_CHIEF_EDITOR".equals(role) ? "/torg-codex/chief-editor"
                : role.startsWith("ROLE_EDITOR_") ? "/torg-codex/editors/" + role.substring("ROLE_EDITOR_".length())
                : "/torg-codex/" + role).toList();
    }
}
