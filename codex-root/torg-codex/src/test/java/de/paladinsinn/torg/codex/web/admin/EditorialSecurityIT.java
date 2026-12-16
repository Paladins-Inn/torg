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
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import de.paladinsinn.torg.codex.data.repository.editorial.EditorialIdentityRepository;
import de.paladinsinn.torg.codex.data.repository.PublicationRepository;
import de.paladinsinn.torg.codex.data.model.Publication;
import org.springframework.transaction.annotation.Transactional;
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
 * Production admin security chains with a WireMock identity provider (annotation-based server, file-based OIDC and
 * UMA mappings). T007 covers credentials, sessions and the UMA exchange; T037 runs real catalog operations of the
 * {@code secured} fixture suite (seeded and removed around every test, because the issuer is only known once the
 * WireMock server started) for chief, non-editor, editor without usable publications, A-only and A+B editors on
 * both surfaces, including marker-free A+B records, foreign positive and negated markers, a role without its UMA
 * permission, an unavailable permission service, and expiry and renewal with changed claims.
 */
@WireMockTest
@Import({TestcontainersConfiguration.class, EditorialSecurityIT.Probe.class, AdminNotificationsFixture.class})
@Sql(scripts = {"/sql/editorial-suite-security.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-catalog-seed.sql", "/sql/editorial-resource-seed.sql"}, executionPhase = BEFORE_TEST_METHOD,
        config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED))
@Sql(scripts = {"/sql/editorial-suite-security.sql", "/sql/editorial-fixture-keys.sql",
        "/sql/editorial-created-cleanup.sql", "/sql/editorial-resource-cleanup.sql",
        "/sql/editorial-catalog-cleanup.sql"}, executionPhase = AFTER_TEST_METHOD,
        config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED))
@SpringBootTest(properties = {
        "spring.liquibase.change-log=classpath:liquibase/catalog-schema-only.yaml",
        "spring.security.oauth2.client.registration.editorial.provider=keycloak",
        "spring.security.oauth2.client.registration.editorial.authorization-grant-type=authorization_code",
        "spring.security.oauth2.client.registration.editorial.client-id=browser",
        "spring.security.oauth2.client.registration.editorial.client-secret=fixture",
        "spring.security.oauth2.client.registration.editorial.redirect-uri={baseUrl}/admin/login/oauth2/code/editorial",
        "spring.security.oauth2.client.registration.editorial.scope[0]=openid",
        "spring.security.oauth2.client.registration.editorial-protection.provider=keycloak",
        "spring.security.oauth2.client.registration.editorial-protection.client-id=editor-api",
        "spring.security.oauth2.client.registration.editorial-protection.client-secret=fixture",
        "spring.security.oauth2.client.registration.editorial-protection.authorization-grant-type=client_credentials",
        "spring.security.oauth2.resourceserver.jwt.audiences=editor-api"})
@lombok.RequiredArgsConstructor(onConstructor_ = @Autowired)
class EditorialSecurityIT {
    static String issuer;
    static RSAKey key;
    private final WebApplicationContext context;
    MockMvc mvc;
    static final String API = "/api/admin/security-probe";
    static final String START = "/admin/oauth2/authorization/editorial";
    final String subject = java.util.UUID.randomUUID().toString();

    @org.springframework.boot.test.context.TestComponent
    @org.springframework.web.bind.annotation.RestController
    record Probe(EditorialPermissionsPort permissions) {
        @org.springframework.web.bind.annotation.GetMapping({"/admin/security-grants", "/api/admin/security-grants"})
        String grants() {
            return String.join(",", permissions.current(EditorialPermissionsPort.Operation.READ).publicationIds());
        }
    }

    private final EditorialIdentityPort identities;
    private final EditorialIdentityRepository accounts;
    private final PublicationRepository publications;
    private final EditorialPublicationResources mappings;
    private final AdminNotificationsFixture notificationFixture;
    private final org.springframework.transaction.support.TransactionTemplate transactions;

    @BeforeAll
    static void configure(WireMockRuntimeInfo wm) throws Exception {
        issuer = wm.getHttpBaseUrl() + "/realm";
        key = new RSAKeyGenerator(2048).keyID("test").generate();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry props) {
        props.add("spring.security.oauth2.client.provider.keycloak.issuer-uri", () -> issuer);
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

    @Test
    void verifiesTokenUseAudienceExpiryAndExactRoles() throws Exception {
        for (String invalid : List.of(token("ID", "editor-api", "ROLE_CHIEF_EDITOR", 300, null),
                token("Bearer", "reader", "ROLE_CHIEF_EDITOR", 300, null),
                token("Bearer", "editor-api", "ROLE_CHIEF_EDITOR", -1, null))) {
            mvc.perform(get(API).header("Authorization", "Bearer " + invalid)).andExpect(status().isUnauthorized());
        }
        for (String role : List.of("ROLE_EDITOR_CHIEF", "ROLE_fixture-a", "chief_editor")) {
            mvc.perform(get(API).header("Authorization", "Bearer " + token("Bearer", "editor-api", role, 300, null)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(get(API).header("Authorization", "Bearer " + token("Bearer", "editor-api", "ROLE_CHIEF_EDITOR", 300, null)))
                .andExpect(status().isNotFound()).andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
    }

    @Test
    void oidcCallbackEstablishesOnlyAdminStateAndLogoutRequiresCsrf() throws Exception {
        var session = browserLogin("ROLE_CHIEF_EDITOR", 300);
        session.setAttribute("reader-sentinel","reader");
        mvc.perform(get(API).session(session)).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/security-probe").session(session)).andExpect(status().isNotFound());
        mvc.perform(post("/admin/logout").session(session)).andExpect(status().isForbidden());
        assertThat(session.getAttribute("SPRING_SECURITY_CONTEXT")).isNull();
        mvc.perform(post("/admin/logout").session(session)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isNoContent());
        assertThat(session.getAttribute("reader-sentinel")).isEqualTo("reader");
        mvc.perform(get("/admin/security-probe").session(session)).andExpect(status().is3xxRedirection());
    }

    @Test
    void notificationsUseTheAuthenticatedAdminSession() throws Exception {
        notificationFixture.assertAuthorizedNotifications(mvc, browserLogin("ROLE_CHIEF_EDITOR", 300));
    }

    @Test
    @Transactional
    void scopedOperationUsesResourceAndScopeOnBothSurfaces() throws Exception {
        var publication = new Publication();
        publication.setId(java.util.UUID.randomUUID());
        publication.setCodexId("security-a");
        publication.setName("Security A");
        publication.setPrimaryProductId(830007);
        publications.saveAndFlush(publication);
        mappings.register(publication.getId(), "registered-a");
        String role = "ROLE_EDITOR_security-a";
        var plain = token("Bearer","editor-api",role,300,null);
        mvc.perform(get(API).header("Authorization","Bearer " + plain)).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate",org.hamcrest.Matchers.containsString("ticket=\"fixture-ticket\"")));
        verify(postRequestedFor(urlEqualTo("/realm/authz/protection/permission")).withRequestBody(
                equalToJson("[{\"resource_id\":\"registered-a\",\"resource_scopes\":[\"publication:read\"]}]")));
        var session = browserLogin(role,300);
        mvc.perform(get("/admin/security-grants").session(session)).andExpect(content().string("security-a"));
        verify(1,postRequestedFor(urlEqualTo("/token")).withRequestBody(containing("permission=registered-a%23publication%3Aread")));
        var rpt = token("Bearer","editor-api",role,300,null, Map.of("permissions", List.of(
                Map.of("rsid","other-id","scopes",List.of("publication:read")),
                Map.of("rsid","registered-a","scopes",List.of("publication:write")))));
        mvc.perform(get("/api/admin/security-grants").header("Authorization","Bearer " + rpt))
                .andExpect(status().isOk()).andExpect(content().string(""));
        var readRpt = token("Bearer","editor-api",role,300,null, Map.of("permissions", List.of(
                Map.of("rsid","registered-a","scopes",List.of("publication:read")))));
        mvc.perform(get("/api/admin/security-grants").header("Authorization","Bearer " + readRpt))
                .andExpect(status().isOk()).andExpect(content().string("security-a"));
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlEqualTo("/token")).atPriority(1)
                .willReturn(aResponse().withStatus(503)));
        mvc.perform(get("/admin/security-grants").session(session)).andExpect(status().isServiceUnavailable());
        mvc.perform(get(API).header("Authorization","Bearer " + plain)).andExpect(status().isServiceUnavailable());
    }

    @Test
    void closingAnAccountDeniesExistingCredentials() throws Exception {
        var session = browserLogin("ROLE_CHIEF_EDITOR",300);
        var id = identities.resolveActive(issuer, subject, null).orElseThrow();
        var closedAt = Instant.now();
        transactions.executeWithoutResult(tx -> accounts.close(id, closedAt, closedAt.plus(java.time.Duration.ofDays(1095))));
        mvc.perform(get("/admin/notifications/stream").session(session)).andExpect(status().isForbidden());
        mvc.perform(get(API).header("Authorization","Bearer " + token("Bearer","editor-api","ROLE_CHIEF_EDITOR",300,null)))
                .andExpect(status().isForbidden());
    }

    @Test void liveSessionActivityCannotRenewRoleSnapshot() throws Exception {
        var session = browserLogin("ROLE_CHIEF_EDITOR",4);
        mvc.perform(get("/admin/security-probe").session(session)).andExpect(status().isNotFound());
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(8)).until(() ->
                mvc.perform(get("/admin/security-probe").session(session)).andReturn().getResponse().getStatus() == 302);
        assertThat(session.getAttribute("EDITORIAL_SECURITY_CONTEXT")).isNull();
    }

    @Test
    void realOperationsHaveTheSameOutcomesOnBothSurfaces() throws Exception {
        for (var persona : List.of(CHIEF_EDITOR, A_ONLY, A_AND_B)) {
            String token = apiToken(persona);
            var session = browserLogin(persona.roles(), 300);
            grantBrowser(persona.publications());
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
        grantBrowser(A_ONLY.publications());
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
        grantBrowser(A_AND_B.publications());
        String negated = "Plain draft. <IF:!" + B + ">Alternative.</IF>";
        assertThat(api("PATCH", SPELLS + "/" + spell(5), both, change("text", negated), etag(5)).getStatus())
                .isEqualTo(200);
        assertThat(save(bothSession, 5, revisionOf(5), Map.of("values.text", negated + " Saved.")).getStatus())
                .isEqualTo(303);
        assertThat(text(5)).isEqualTo(negated + " Saved.");
    }

    @Test
    void identitiesWithoutUsableEditorialGrantsAreDeniedOnBothSurfaces() throws Exception {
        String reader = token("Bearer", "editor-api", List.of("ROLE_" + A), 300, null, null);
        for (String path : List.of(SPELLS, SPELLS + "/" + spell(4))) {
            var denied = api("GET", path, reader, null, null);
            assertThat(denied.getStatus()).as("non-editor %s", path).isEqualTo(403);
            assertThat(denied.getContentAsString()).doesNotContain("Editorial spell");
        }
        var refused = callback(List.of("ROLE_" + A), 300);
        assertThat(refused.getResponse().getStatus()).isEqualTo(401);
        mvc.perform(get(EDITOR).session((MockHttpSession) refused.getRequest().getSession(false)))
                .andExpect(status().is3xxRedirection());

        String unassigned = "ROLE_EDITOR_" + SUITE + "-none";
        assertThat(api("GET", SPELLS, token("Bearer", "editor-api", List.of(unassigned), 300, null, null), null, null)
                .getStatus()).isEqualTo(403);
        mvc.perform(get(EDITOR).session(browserLogin(List.of(unassigned), 300))).andExpect(status().isForbidden());

        String withoutPermission = token("Bearer", "editor-api", A_ONLY.roles(), 300, null,
                Map.of("permissions", List.of()));
        assertThat(apiNames(withoutPermission)).isEmpty();
        assertThat(api("GET", SPELLS + "/" + spell(4), withoutPermission, null, null).getStatus()).isEqualTo(404);
        String readOnly = token("Bearer", "editor-api", A_ONLY.roles(), 300, null, Map.of("permissions",
                List.of(Map.of("rsid", resource(1), "scopes", List.of("publication:read")))));
        assertThat(api("GET", SPELLS + "/" + spell(4), readOnly, null, null).getStatus()).isEqualTo(200);
        assertThat(api("PATCH", SPELLS + "/" + spell(4), readOnly, change("castingTime", "3 rounds"), etag(4))
                .getStatus()).isEqualTo(404);
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlEqualTo("/token")).atPriority(1)
                .withRequestBody(containing("response_mode=permissions"))
                .willReturn(aResponse().withStatus(403).withHeader("Content-Type", "application/json")
                        .withBody("{\"error\":\"access_denied\"}")));
        var unpermitted = browserLogin(A_ONLY.roles(), 300);
        assertThat(browserNames(unpermitted)).isEmpty();
        assertThat(mvc.perform(get(EDITOR + "/" + spell(4)).session(unpermitted)).andReturn().getResponse().getStatus())
                .isEqualTo(404);

        String plain = token("Bearer", "editor-api", A_ONLY.roles(), 300, null, null);
        var hidden = api("GET", SPELLS + "/" + spell(6), plain, null, null);
        var missing = api("GET", SPELLS + "/" + java.util.UUID.randomUUID(), plain, null, null);
        assertThat(hidden.getStatus()).isEqualTo(401);
        assertThat(hidden.getHeader("WWW-Authenticate")).isEqualTo(missing.getHeader("WWW-Authenticate"));
        assertThat(hidden.getContentAsString()).isEqualTo(missing.getContentAsString()).doesNotContain(B);
    }

    @Test
    void anUnavailablePermissionServiceFailsClosedWithoutDisclosure() throws Exception {
        String secret = "Outage draft words";
        var session = browserLogin(A_ONLY.roles(), 300);
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlEqualTo("/token")).atPriority(1)
                .willReturn(aResponse().withStatus(503)));
        var list = mvc.perform(get(EDITOR).session(session)).andReturn().getResponse();
        var page = mvc.perform(get(EDITOR + "/" + spell(4)).session(session)).andReturn().getResponse();
        var saved = save(session, 4, "0", Map.of("values.text", secret));
        for (var response : List.of(list, page, saved)) {
            assertThat(response.getStatus()).isEqualTo(503);
            assertThat(response.getContentAsString()).doesNotContain(secret).doesNotContain("Plain draft");
        }
        var plain = api("GET", SPELLS + "/" + spell(4), token("Bearer", "editor-api", A_ONLY.roles(), 300, null, null),
                null, null);
        assertThat(plain.getStatus()).isEqualTo(503);
        assertThat(plain.getHeader("WWW-Authenticate")).isNull();
        assertThat(plain.getContentAsString()).contains("\"unavailable\"");
        assertThat(api("GET", SPELLS + "/" + spell(4), apiToken(A_ONLY), null, null).getStatus()).isEqualTo(200);
        assertThat(text(4)).doesNotContain(secret);
    }

    @Test
    void expiryAndRenewalAuthorizeOnlyFromCurrentClaims() throws Exception {
        String secret = "Renewal secret words";
        String roleA = A_ONLY.roles().getFirst();
        String roleB = "ROLE_EDITOR_" + B;
        var expired = api("GET", SPELLS + "/" + spell(4), token("Bearer", "editor-api", List.of(roleA), -1, null,
                Map.of("permissions", permissions(List.of(1)))), null, null);
        assertThat(expired.getStatus()).isEqualTo(401);
        assertThat(expired.getHeader("Location")).isNull();
        String renewed = rpt(List.of(roleB), List.of(2));
        assertThat(apiNames(renewed)).doesNotContain("Editorial spell 4");
        for (var response : List.of(api("GET", SPELLS + "/" + spell(4), renewed, null, null),
                api("POST", SPELLS + "/drafts", renewed, draft(spell(4), secret), null),
                api("PATCH", SPELLS + "/" + spell(4), renewed, change("text", secret), etag(4)))) {
            assertThat(response.getStatus()).isEqualTo(404);
            assertThat(response.getContentAsString()).doesNotContain(secret).doesNotContain("Plain draft");
        }
        assertThat(api("GET", SPELLS, token("Bearer", "editor-api", List.of("ROLE_" + B), 300, null, null), null, null)
                .getStatus()).isEqualTo(403);

        grantBrowser(List.of(1));
        var session = browserLogin(List.of(roleA), 3);
        Instant deadline = Instant.now().plusSeconds(3);
        var opened = mvc.perform(get(EDITOR + "/" + spell(4)).session(session)).andReturn().getResponse();
        assertThat(opened.getStatus()).isEqualTo(200);
        String revision = revision(opened);
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(8))
                .until(() -> Instant.now().isAfter(deadline.plusMillis(500)));
        var late = save(session, 4, revision, Map.of("values.text", secret));
        assertThat(late.getStatus()).isEqualTo(302);
        assertThat(late.getRedirectedUrl()).endsWith(START);
        assertThat(late.getContentAsString()).doesNotContain(secret);

        var renewedSession = browserLogin(List.of(roleB), 300);
        grantBrowser(List.of(2));
        for (var response : List.of(save(renewedSession, 4, revision, Map.of("values.text", secret)),
                preview(renewedSession, 4, secret))) {
            assertThat(response.getStatus()).isEqualTo(404);
            assertThat(response.getContentAsString()).doesNotContain(secret).doesNotContain("Plain draft");
        }
        assertThat(callback(List.of("ROLE_" + B), 300).getResponse().getStatus()).isEqualTo(401);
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
        var access = token("Bearer", "editor-api", roles, 600, null, null);
        var id = token("ID", "browser", roles, lifetime, query.getFirst("nonce"), null);
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlEqualTo("/token"))
                .withRequestBody(containing("grant_type=authorization_code"))
                .willReturn(okJson("{\"access_token\":\"" + access + "\",\"token_type\":\"Bearer\",\"expires_in\":600,\"id_token\":\"" + id + "\"}")));
        return mvc.perform(get("/admin/login/oauth2/code/editorial").session(session).param("code", "fixture-code")
                .param("state", org.springframework.web.util.UriUtils.decode(query.getFirst("state"), java.nio.charset.StandardCharsets.UTF_8)))
                .andReturn();
    }

    String token(String use, String audience, String role, long seconds, String nonce) throws Exception {
        return token(use,audience,role,seconds,nonce,null);
    }

    String token(String use, String audience, String role, long seconds, String nonce, Map<String,?> authorization) throws Exception {
        return token(use, audience, List.of(role), seconds, nonce, authorization);
    }

    String token(String use, String audience, List<String> roles, long seconds, String nonce, Map<String,?> authorization) throws Exception {
        var now = Instant.now();
        var claims = new JWTClaimsSet.Builder().issuer(issuer).subject(subject).audience(audience)
                .issueTime(Date.from(now.minusSeconds(30))).expirationTime(Date.from(now.plusSeconds(seconds)))
                .claim("typ", use).claim("resource_access", Map.of("editor-api", Map.of("roles", List.copyOf(roles))));
        if (nonce != null) claims.claim("nonce", nonce);
        if (authorization != null) claims.claim("authorization",authorization);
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
    static final java.util.regex.Pattern REVISION = java.util.regex.Pattern.compile("name=\"revision\" value=\"([^\"]+)\"");
    static final java.util.regex.Pattern HIT = java.util.regex.Pattern.compile("data-record=\"[^\"]+\">([^<]+)<");

    /**
     * An editorial identity of the parity matrix.
     * @param label name in assertion messages
     * @param roles editorial role claims
     * @param publications fixture slots of the publications whose UMA permissions the identity holds
     * @param visible fixture slots of the spells the identity may edit
     */
    record Persona(String label, List<String> roles, List<Integer> publications, java.util.Set<Integer> visible) { }

    static final Persona CHIEF_EDITOR = new Persona("chief", List.of("ROLE_CHIEF_EDITOR"), List.of(),
            java.util.Set.of(3, 4, 5, 6, 7, 8));
    static final Persona A_ONLY = new Persona("A-only", List.of("ROLE_EDITOR_" + A), List.of(1), java.util.Set.of(4));
    static final Persona A_AND_B = new Persona("A+B", List.of("ROLE_EDITOR_" + A, "ROLE_EDITOR_" + B), List.of(1, 2),
            java.util.Set.of(4, 5, 6, 7));

    static java.util.UUID spell(int slot) {
        return EditorialTestSupport.fixtureId(SUITE, slot);
    }

    static String resource(int slot) {
        return EditorialTestSupport.resourceId(SUITE, slot);
    }

    static List<Map<String, Object>> permissions(List<Integer> publications) {
        return publications.stream().map(slot -> Map.<String, Object>of("rsid", resource(slot),
                "scopes", List.of("publication:read", "publication:write"))).toList();
    }

    String apiToken(Persona persona) throws Exception {
        return persona.publications().isEmpty() ? token("Bearer", "editor-api", persona.roles(), 300, null, null)
                : rpt(persona.roles(), persona.publications());
    }

    String rpt(List<String> roles, List<Integer> publications) throws Exception {
        return token("Bearer", "editor-api", roles, 300, null, Map.of("permissions", permissions(publications)));
    }

    /** Lets the browser's UMA batch exchange grant read and write on the given fixture publications. */
    void grantBrowser(List<Integer> publications) {
        String body = publications.stream().map(slot -> "{\"rsid\":\"" + resource(slot)
                + "\",\"scopes\":[\"publication:read\",\"publication:write\"]}").collect(java.util.stream.Collectors.joining(",", "[", "]"));
        stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlEqualTo("/token")).atPriority(1)
                .withRequestBody(containing("response_mode=permissions")).willReturn(okJson(body)));
    }

    org.springframework.mock.web.MockHttpServletResponse api(String method, String path, String token, String body,
                                                             String ifMatch) throws Exception {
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
}
