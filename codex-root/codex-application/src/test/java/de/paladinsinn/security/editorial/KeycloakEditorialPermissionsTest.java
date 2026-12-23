/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.Operation;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.UnavailableException;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.AUDIENCE;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.ISSUER;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.longAgo;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.soon;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.PROTECTION_SECRET;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.SUBJECT;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.TOKEN_URI;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.accessToken;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.browserLogin;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.roles;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Verifies role extraction, eligibility, effective grants and UMA permission tickets of
 * {@link KeycloakEditorialPermissions}. The Keycloak token and Protection API endpoints are simulated with
 * {@link MockRestServiceServer}; no network access is made.
 */
class KeycloakEditorialPermissionsTest {

    private static final String PERMISSION_URI = ISSUER + "/authz/protection/permission";
    private static final String CHIEF = "ROLE_CHIEF_EDITOR";
    private static final String CORE_EDITOR = "ROLE_EDITOR_core-rulebook";
    private static final String ORRORSH_EDITOR = "ROLE_EDITOR_sourcebook-orrorsh";

    private final EditorialIdentityPort identities = mock(EditorialIdentityPort.class);
    private final EditorialPublicationResources publications = mock(EditorialPublicationResources.class);
    private final UUID editor = UUID.randomUUID();
    private MockRestServiceServer server;
    private KeycloakEditorialPermissions permissions;

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        permissions = new KeycloakEditorialPermissions(EditorialSecurityFixtures.provider(mock(JwtDecoder.class)),
                identities, publications, builder.build());
        when(identities.resolveActive(ISSUER, SUBJECT, "editor")).thenReturn(Optional.of(editor));
        when(publications.registered(any())).thenReturn(Map.of());
        when(publications.registered(Set.of("core-rulebook", "sourcebook-orrorsh")))
                .thenReturn(Map.of("core-rulebook", "res-core", "sourcebook-orrorsh", "res-orrorsh"));
        when(publications.registered(Set.of("core-rulebook"))).thenReturn(Map.of("core-rulebook", "res-core"));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ---- roles ---------------------------------------------------------------------------------------------------

    @Test
    void rolesAreTakenOnlyFromTheEditorialClient() {
        Map<String, Object> claims = Map.of("resource_access", Map.of(
                AUDIENCE, Map.of("roles", Arrays.asList(CHIEF, CORE_EDITOR, CORE_EDITOR, "ROLE_EDITOR_", "ROLE_ADMIN",
                        Boolean.TRUE)),
                "other-client", Map.of("roles", List.of("ROLE_EDITOR_foreign"))));

        assertThat(permissions.roles(claims)).extracting(GrantedAuthority::getAuthority)
                .containsExactly(CHIEF, CORE_EDITOR);
    }

    @Test
    void malformedRoleClaimsGrantNothing() {
        assertThat(permissions.roles(Map.of())).isEmpty();
        assertThat(permissions.roles(Map.of("resource_access", "nope"))).isEmpty();
        assertThat(permissions.roles(Map.of("resource_access", Map.of("other-client", Map.of())))).isEmpty();
        assertThat(permissions.roles(Map.of("resource_access", Map.of(AUDIENCE, "nope")))).isEmpty();
        assertThat(permissions.roles(Map.of("resource_access", Map.of(AUDIENCE, Map.of("roles", "x"))))).isEmpty();
    }

    // ---- current editor ------------------------------------------------------------------------------------------

    @Test
    void currentEditorResolvesTheVerifiedBearerIdentity() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CORE_EDITOR));

        assertThat(permissions.currentEditor()).contains(editor);
    }

    @Test
    void currentEditorResolvesTheVerifiedBrowserIdentity() {
        SecurityContextHolder.getContext().setAuthentication(browserLogin(soon(), CHIEF));

        assertThat(permissions.currentEditor()).contains(editor);
    }

    @Test
    void currentEditorIsEmptyWithoutValidCredentials() {
        assertThat(permissions.currentEditor()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(browserLogin(Instant.now().minusSeconds(1), CHIEF));
        assertThat(permissions.currentEditor()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(b -> b
                .issuedAt(longAgo()).expiresAt(Instant.now().minusSeconds(1))), CHIEF));
        assertThat(permissions.currentEditor()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("u", "p", CHIEF));
        assertThat(permissions.currentEditor()).isEmpty();
        verify(identities, never()).resolveActive(anyString(), anyString(), any());
    }

    // ---- eligibility ---------------------------------------------------------------------------------------------

    @Test
    void chiefsAreEligibleWithoutPublicationLookup() {
        var eligible = permissions.eligible(bearer(accessToken(), CHIEF, CORE_EDITOR));

        assertThat(eligible.chief()).isTrue();
        assertThat(eligible.resources()).isEmpty();
        verify(publications, never()).registered(any());
    }

    @Test
    void scopedEditorsAreEligibleForTheirRegisteredPublications() {
        var eligible = permissions.eligible(bearer(accessToken(), CORE_EDITOR, ORRORSH_EDITOR));

        assertThat(eligible.chief()).isFalse();
        assertThat(eligible.resources()).containsOnlyKeys("core-rulebook", "sourcebook-orrorsh");
    }

    @Test
    void callersWithoutEditorialRolesAreDeniedBeforeIdentityResolution() {
        assertThatThrownBy(() -> permissions.eligible(bearer(accessToken(), "ROLE_ADMIN")))
                .isInstanceOf(AccessDeniedException.class);
        verify(identities, never()).resolveActive(anyString(), anyString(), any());
    }

    @Test
    void closedAccountsAreDenied() {
        when(identities.resolveActive(ISSUER, SUBJECT, "editor")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> permissions.eligible(bearer(accessToken(), CHIEF)))
                .isInstanceOf(AccessDeniedException.class).hasMessage("Editorial access denied");
    }

    @Test
    void scopedEditorsWithoutRegisteredPublicationsAreDenied() {
        assertThatThrownBy(() -> permissions.eligible(bearer(accessToken(), "ROLE_EDITOR_unregistered")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void chiefReflectsTheCurrentCaller() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CHIEF));
        assertThat(permissions.chief()).isTrue();

        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CORE_EDITOR));
        assertThat(permissions.chief()).isFalse();
    }

    // ---- effective grants ----------------------------------------------------------------------------------------

    @Test
    void currentRequiresAnOperation() {
        assertThatThrownBy(() -> permissions.current(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void chiefsAreGrantedEverythingWithoutUmaExchange() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CHIEF));

        assertThat(permissions.current(Operation.WRITE)).isEqualTo(new EditorialScope.Grants(true, Set.of()));
        server.verify();
    }

    @Test
    void bearerGrantsComeFromTheRequestingPartyTokenForTheRequestedScopeOnly() {
        var permissionsClaim = Map.of("permissions", Arrays.asList(
                "not-a-map",
                Map.of("rsid", Boolean.TRUE, "scopes", List.of("publication:read")),
                Map.of("rsid", "res-orrorsh", "scopes", "publication:read"),
                Map.of("rsid", "res-orrorsh", "scopes", List.of("publication:write")),
                Map.of("rsid", "res-core", "scopes", List.of("publication:read", "publication:write"))));
        SecurityContextHolder.getContext().setAuthentication(bearer(
                accessToken(b -> b.claim("authorization", permissionsClaim)), CORE_EDITOR, ORRORSH_EDITOR));

        assertThat(permissions.current(Operation.READ)).isEqualTo(new EditorialScope.Grants(false,
                Set.of("core-rulebook")));
        assertThat(permissions.current(Operation.WRITE)).isEqualTo(new EditorialScope.Grants(false,
                Set.of("core-rulebook", "sourcebook-orrorsh")));
    }

    @Test
    void bearerTokensWithoutUsablePermissionsAreDenied() {
        SecurityContextHolder.getContext().setAuthentication(bearer(accessToken(), CORE_EDITOR));
        assertThatThrownBy(() -> permissions.current(Operation.READ)).isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.getContext().setAuthentication(bearer(
                accessToken(b -> b.claim("authorization", "opaque")), CORE_EDITOR));
        assertThatThrownBy(() -> permissions.current(Operation.READ)).isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.getContext().setAuthentication(bearer(
                accessToken(b -> b.claim("authorization", Map.of("permissions", "all"))), CORE_EDITOR));
        assertThatThrownBy(() -> permissions.current(Operation.READ)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void browserGrantsAreExchangedWithTheEditorsOwnAccessCredential() {
        SecurityContextHolder.getContext().setAuthentication(
                browserLogin(soon(), CORE_EDITOR));
        server.expect(requestTo(TOKEN_URI)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer browser-access"))
                .andExpect(content().formData(form(Map.of(
                        "grant_type", List.of("urn:ietf:params:oauth:grant-type:uma-ticket"),
                        "audience", List.of(AUDIENCE),
                        "response_mode", List.of("permissions"),
                        "permission", List.of("res-core#publication:write")))))
                .andRespond(withSuccess("[{\"rsid\":\"res-core\",\"scopes\":[\"publication:write\"]}]",
                        MediaType.APPLICATION_JSON));

        assertThat(permissions.current(Operation.WRITE)).isEqualTo(new EditorialScope.Grants(false,
                Set.of("core-rulebook")));
        server.verify();
    }

    @Test
    void refusedUmaExchangesGrantNothing() {
        SecurityContextHolder.getContext().setAuthentication(
                browserLogin(soon(), CORE_EDITOR));
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThat(permissions.current(Operation.READ)).isEqualTo(new EditorialScope.Grants(false, Set.of()));
    }

    @Test
    void failedUmaExchangesReportAnUnavailableService() {
        SecurityContextHolder.getContext().setAuthentication(
                browserLogin(soon(), CORE_EDITOR));
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> permissions.current(Operation.READ)).isInstanceOf(UnavailableException.class);
    }

    @Test
    void emptyUmaResponsesAreDenied() {
        SecurityContextHolder.getContext().setAuthentication(
                browserLogin(soon(), CORE_EDITOR));
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess());

        assertThatThrownBy(() -> permissions.current(Operation.READ)).isInstanceOf(AccessDeniedException.class);
    }

    // ---- permission tickets --------------------------------------------------------------------------------------

    @Test
    void ticketsCoverOnlyTheEligibleResourcesAndTheOperation() {
        var basic = Base64.getEncoder().encodeToString((AUDIENCE + ":" + PROTECTION_SECRET)
                .getBytes(StandardCharsets.UTF_8));
        server.expect(requestTo(TOKEN_URI)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic " + basic))
                .andExpect(content().formData(form(Map.of("grant_type", List.of("client_credentials")))))
                .andRespond(withSuccess("{\"access_token\":\"pat\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(PERMISSION_URI)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer pat"))
                .andExpect(jsonPath("$[0].resource_id").value("res-core"))
                .andExpect(jsonPath("$[0].resource_scopes[0]").value("publication:read"))
                .andRespond(withSuccess("{\"ticket\":\"abc.DEF-1_~\"}", MediaType.APPLICATION_JSON));

        var ticket = permissions.ticket(new KeycloakEditorialPermissions.Eligible(false, Map.of("core-rulebook",
                "res-core")), Operation.READ);

        assertThat(ticket).isEqualTo("abc.DEF-1_~");
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"access_token\":7}", "{\"access_token\":\" \"}"})
    void unusableProtectionTokensMakeTicketsUnavailable(String body) {
        server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> permissions.ticket(new KeycloakEditorialPermissions.Eligible(false,
                Map.of("core-rulebook", "res-core")), Operation.WRITE)).isInstanceOf(UnavailableException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"ticket\":1}", "{\"ticket\":\"bad ticket\\\"\"}"})
    void unusableTicketsAreUnavailable(String body) {
        server.expect(requestTo(TOKEN_URI))
                .andRespond(withSuccess("{\"access_token\":\"pat\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(PERMISSION_URI)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> permissions.ticket(new KeycloakEditorialPermissions.Eligible(false,
                Map.of("core-rulebook", "res-core")), Operation.WRITE)).isInstanceOf(UnavailableException.class);
    }

    @Test
    void protectionApiFailuresMakeTicketsUnavailable() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> permissions.ticket(new KeycloakEditorialPermissions.Eligible(false,
                Map.of("core-rulebook", "res-core")), Operation.READ)).isInstanceOf(UnavailableException.class);
    }

    @Test
    void missingBrowserRegistrationMakesTicketsUnavailable() {
        var unconfigured = new KeycloakEditorialPermissions(new EditorialProvider(null,
                EditorialSecurityFixtures.protection(), EditorialSecurityFixtures.jwtProperties(), mock(JwtDecoder.class)),
                identities, publications, RestClient.builder().build());

        assertThatThrownBy(() -> unconfigured.ticket(new KeycloakEditorialPermissions.Eligible(false,
                Map.of("core-rulebook", "res-core")), Operation.READ)).isInstanceOf(UnavailableException.class);
    }

    private static Authentication bearer(Jwt jwt, String... roles) {
        return new JwtAuthenticationToken(jwt, roles(roles));
    }

    private static org.springframework.util.MultiValueMap<String, String> form(Map<String, List<String>> values) {
        return new org.springframework.util.LinkedMultiValueMap<>(values);
    }
}
