/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security.editorial;

import de.paladinsinn.security.editorial.EditorialSecurityWebFixtures.ConfiguredIdentityProvider;
import de.paladinsinn.security.editorial.EditorialSecurityWebFixtures.MissingIdentityProvider;
import de.paladinsinn.torg.codex.application.port.out.EditorialIdentityPort;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.Operation;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort.UnavailableException;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationRegistry;
import de.paladinsinn.torg.codex.application.port.out.EditorialPublicationResources;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerProperties;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderFactory;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.AUDIENCE;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.AUTHORIZATION_URI;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.BROWSER_CLIENT;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.ISSUER;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.LIFETIME;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.MINUTE;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.longAgo;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.soon;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.SUBJECT;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.accessToken;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.browser;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.browserLogin;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.protection;
import static de.paladinsinn.security.editorial.EditorialSecurityFixtures.roles;
import static de.paladinsinn.security.editorial.EditorialSecurityWebFixtures.FAIL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the editorial security configuration (ADR-007, ADR-025, ADR-026): the stateless admin API chain with
 * bearer credentials and UMA challenges, the session-based admin browser chain with its OIDC login, and the
 * deny-all behavior without an identity provider. Keycloak is never contacted: permissions, the token endpoint and
 * the ID-token decoder are mocked at their client boundary.
 */
class EditorialSecurityConfigTest {

    private static final String API_MEDIA_TYPE = "application/vnd.1.3.6.1.4.1.33132.1.v1+json";
    private static final String START = "/admin/oauth2/authorization/editorial";
    private static final String CONTEXT_KEY = "EDITORIAL_SECURITY_CONTEXT";
    private static final String SAVED_REQUEST_KEY = "EDITORIAL_SAVED_REQUEST";
    private static final String CSRF_KEY = "EDITORIAL_CSRF";
    private static final String AUTHORIZATION_REQUEST_KEY =
            HttpSessionOAuth2AuthorizationRequestRepository.class.getName() + ".AUTHORIZATION_REQUEST";
    private static final String AUTHORIZED_CLIENTS_KEY =
            HttpSessionOAuth2AuthorizedClientRepository.class.getName() + ".AUTHORIZED_CLIENTS";
    private static final String CHIEF = "ROLE_CHIEF_EDITOR";
    private static final String CORE_EDITOR = "ROLE_EDITOR_core-rulebook";
    private static final KeycloakEditorialPermissions.Eligible CHIEF_ELIGIBLE =
            new KeycloakEditorialPermissions.Eligible(true, Map.of());
    private static final KeycloakEditorialPermissions.Eligible SCOPED_ELIGIBLE =
            new KeycloakEditorialPermissions.Eligible(false, Map.of("core-rulebook", "res-core"));

    private static final int RECONCILED = 3;
    private static final long TIMEOUT_SECONDS = 5;

    private static AnnotationConfigWebApplicationContext configured;
    private static AnnotationConfigWebApplicationContext missing;

    private MockMvc mvc;
    private MockMvc disabledMvc;
    private KeycloakEditorialPermissions permissions;
    private JwtDecoder accessDecoder;
    private JwtDecoderFactory<ClientRegistration> idTokenDecoders;
    private OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest> tokenResponses;

    @BeforeAll
    static void startContexts() {
        configured = EditorialSecurityWebFixtures.start(ConfiguredIdentityProvider.class);
        missing = EditorialSecurityWebFixtures.start(MissingIdentityProvider.class);
    }

    @AfterAll
    static void stopContexts() {
        configured.close();
        missing.close();
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(configured).apply(springSecurity()).build();
        disabledMvc = MockMvcBuilders.webAppContextSetup(missing).apply(springSecurity()).build();
        permissions = configured.getBean(KeycloakEditorialPermissions.class);
        accessDecoder = configured.getBean(JwtDecoder.class);
        idTokenDecoders = configured.getBean(JwtDecoderFactory.class);
        tokenResponses = configured.getBean(OAuth2AccessTokenResponseClient.class);
        reset(permissions, accessDecoder, idTokenDecoders, tokenResponses);
        when(accessDecoder.decode("access-token")).thenReturn(accessToken());
        when(permissions.roles(any())).thenReturn(roles(CORE_EDITOR));
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    // ---- bean methods --------------------------------------------------------------------------------------------

    @Test
    @SuppressWarnings("unchecked")
    void providerBeanSelectsTheEditorialRegistrations() {
        ObjectProvider<ClientRegistrationRepository> clients = mock(ObjectProvider.class);
        when(clients.getIfAvailable()).thenReturn(new InMemoryClientRegistrationRepository(browser(), protection()));
        ObjectProvider<JwtDecoder> decoders = mock(ObjectProvider.class);
        when(decoders.getIfAvailable()).thenReturn(mock(JwtDecoder.class));
        var resources = new OAuth2ResourceServerProperties();
        resources.getJwt().setIssuerUri(ISSUER);
        resources.getJwt().setAudiences(List.of(AUDIENCE));

        var provider = EditorialSecurityConfig.editorialProvider(clients, decoders, resources);

        assertThat(provider.configured()).isTrue();
        assertThat(provider.findByRegistrationId("editorial").getClientId()).isEqualTo(BROWSER_CLIENT);
    }

    @Test
    void permissionsBeanReadsRolesOfTheConfiguredAudience() {
        var config = new EditorialSecurityConfig(EditorialSecurityFixtures.provider(mock(JwtDecoder.class)));

        var bean = config.editorialPermissions(mock(EditorialIdentityPort.class),
                mock(EditorialPublicationResources.class));

        assertThat(bean.roles(Map.of("resource_access", Map.of(AUDIENCE, Map.of("roles", List.of(CHIEF))))))
                .extracting(Object::toString).containsExactly(CHIEF);
    }

    @Test
    void withoutIdentityProviderNothingIsRegistered() {
        var config = new EditorialSecurityConfig(new EditorialProvider(null, null,
                EditorialSecurityFixtures.jwtProperties(), null));

        assertThat(config.editorialPublicationRegistry(mock(EditorialPublicationResources.class)))
                .isSameAs(EditorialPublicationRegistry.NONE);
    }

    @Test
    void withIdentityProviderPublicationsAreRegisteredAtKeycloak() {
        var config = new EditorialSecurityConfig(EditorialSecurityFixtures.provider(mock(JwtDecoder.class)));
        var mappings = mock(EditorialPublicationResources.class);
        UUID publication = UUID.randomUUID();
        when(mappings.resourceOf(publication)).thenReturn(Optional.of("res-core"));

        var registry = config.editorialPublicationRegistry(mappings);

        assertThat(registry).isInstanceOf(KeycloakEditorialPublicationRegistry.class);
        assertThat(registry.register(publication, "core-rulebook")).isTrue();
    }

    @Test
    void reconcilerBeanReconcilesTheGivenRegistry() throws Exception {
        var config = new EditorialSecurityConfig(EditorialSecurityFixtures.provider(mock(JwtDecoder.class)));
        var registry = mock(EditorialPublicationRegistry.class);
        when(registry.reconcile()).thenReturn(RECONCILED);

        var reconciler = config.editorialPublicationReconciler(registry);

        assertThat(reconciler.start().get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(RECONCILED);
    }

    // ---- admin API chain -----------------------------------------------------------------------------------------

    @Test
    void apiWithoutCredentialsAsksForABearerToken() throws Exception {
        mvc.perform(get("/api/admin/races"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(header().string("Cache-Control", "private, no-store"))
                .andExpect(header().string("Content-Type", startsWith(API_MEDIA_TYPE)))
                .andExpect(jsonPath("$.code").value("unauthorized"))
                .andExpect(jsonPath("$.message").value("Editorial access was not granted."));
        verify(permissions, never()).eligible(any());
    }

    @Test
    void apiRejectsInvalidBearerTokens() throws Exception {
        when(accessDecoder.decode("forged")).thenThrow(new BadJwtException("signature"));

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer forged"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer error=\"invalid_token\""))
                .andExpect(jsonPath("$.code").value("invalid-token"));
        verify(permissions, never()).eligible(any());
    }

    @Test
    void apiAdmitsChiefEditorsWithTheirVerifiedRoles() throws Exception {
        when(permissions.roles(any())).thenReturn(roles(CHIEF));
        when(permissions.eligible(any())).thenAnswer(invocation -> {
            var auth = invocation.getArgument(0, org.springframework.security.core.Authentication.class);
            assertThat(auth.getAuthorities()).extracting(Object::toString).containsExactly(CHIEF);
            return CHIEF_ELIGIBLE;
        });

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer access-token"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void apiChallengesScopedEditorsWithAReadTicket() throws Exception {
        when(permissions.eligible(any())).thenReturn(SCOPED_ELIGIBLE);
        when(permissions.ticket(SCOPED_ELIGIBLE, Operation.READ)).thenReturn("read-ticket");

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer access-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate",
                        "UMA as_uri=\"" + ISSUER + "\", ticket=\"read-ticket\""))
                .andExpect(jsonPath("$.code").value("permission-ticket"));
        mvc.perform(head("/api/admin/races").header("Authorization", "Bearer access-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "UMA as_uri=\"" + ISSUER + "\", ticket=\"read-ticket\""));
    }

    @Test
    void apiChallengesScopedEditorsWithAWriteTicketForChanges() throws Exception {
        when(permissions.eligible(any())).thenReturn(SCOPED_ELIGIBLE);
        when(permissions.ticket(SCOPED_ELIGIBLE, Operation.WRITE)).thenReturn("write-ticket");

        mvc.perform(post("/api/admin/races").header("Authorization", "Bearer access-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "UMA as_uri=\"" + ISSUER + "\", ticket=\"write-ticket\""));
        mvc.perform(put("/api/admin/races/1").header("Authorization", "Bearer access-token"))
                .andExpect(status().isUnauthorized());
        verify(permissions, never()).ticket(SCOPED_ELIGIBLE, Operation.READ);
    }

    @Test
    void apiAdmitsScopedEditorsPresentingARequestingPartyToken() throws Exception {
        when(accessDecoder.decode("rpt")).thenReturn(accessToken(b -> b.claim("authorization",
                Map.of("permissions", List.of()))));
        when(permissions.eligible(any())).thenReturn(SCOPED_ELIGIBLE);

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer rpt"))
                .andExpect(status().isOk());
        verify(permissions, never()).ticket(any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/admin/editors", "/api/admin/editors/me"})
    void apiDisplayNamesNeedNoPublicationTicket(String path) throws Exception {
        when(permissions.eligible(any())).thenReturn(SCOPED_ELIGIBLE);

        mvc.perform(get(path).header("Authorization", "Bearer access-token")).andExpect(status().isOk());
        verify(permissions, never()).ticket(any(), any());
    }

    @Test
    void apiPathsMerelyStartingLikeEditorsAreChallenged() throws Exception {
        when(permissions.eligible(any())).thenReturn(SCOPED_ELIGIBLE);
        when(permissions.ticket(SCOPED_ELIGIBLE, Operation.READ)).thenReturn("read-ticket");

        mvc.perform(get("/api/admin/editorship").header("Authorization", "Bearer access-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("permission-ticket"));
    }

    @Test
    void apiDeniesIneligibleCallers() throws Exception {
        when(permissions.eligible(any())).thenThrow(new AccessDeniedException("no"));

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer access-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("denied"));
    }

    @Test
    void apiReportsAnUnavailableAuthorizationService() throws Exception {
        when(permissions.eligible(any())).thenThrow(new UnavailableException());

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer access-token"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("unavailable"));
    }

    @Test
    void apiReportsAuthorizationOutagesRaisedBehindTheFilters() throws Exception {
        when(permissions.eligible(any())).thenReturn(CHIEF_ELIGIBLE);

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer access-token")
                        .header(FAIL, "unavailable"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("unavailable"));
    }

    @Test
    void apiDeniesOperationsRejectedBehindTheFilters() throws Exception {
        when(permissions.eligible(any())).thenReturn(CHIEF_ELIGIBLE);

        mvc.perform(get("/api/admin/races").header("Authorization", "Bearer access-token").header(FAIL, "denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("denied"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"committed", "broken"})
    void apiPropagatesOtherFailuresAndCommittedResponses(String failure) {
        when(permissions.eligible(any())).thenReturn(CHIEF_ELIGIBLE);

        assertThatThrownBy(() -> mvc.perform(get("/api/admin/races").header("Authorization", "Bearer access-token")
                .header(FAIL, failure))).hasRootCauseInstanceOf("committed".equals(failure)
                ? UnavailableException.class : IllegalStateException.class);
    }

    // ---- admin browser chain -------------------------------------------------------------------------------------

    @Test
    void browserWithoutLoginIsSentToTheEditorialLogin() throws Exception {
        var session = new MockHttpSession();

        mvc.perform(get("/admin").session(session)).andExpect(redirectedUrl(START));

        assertThat(session.getAttribute(SAVED_REQUEST_KEY)).isNotNull();
    }

    @Test
    void browserLoginStartsAnOidcAuthorizationRequest() throws Exception {
        var location = mvc.perform(get(START).session(new MockHttpSession()))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();

        var query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        assertThat(location).startsWith(AUTHORIZATION_URI);
        assertThat(query.getFirst("client_id")).isEqualTo(BROWSER_CLIENT);
        assertThat(decode(query.getFirst("redirect_uri"))).isEqualTo("http://localhost/admin/login/oauth2/code/editorial");
        assertThat(query.getFirst("nonce")).isNotBlank();
    }

    @Test
    void browserLoginBindsTheEditorialAccessCredentialToTheSession() throws Exception {
        var session = new MockHttpSession();
        Instant idExpiry = Instant.now().plusSeconds(2 * MINUTE).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        when(permissions.roles(any())).thenReturn(roles(CHIEF));

        mvc.perform(get("/admin/races").session(session)).andExpect(redirectedUrl(START));
        mvc.perform(callback(session, id -> id.expiresAt(idExpiry)))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("http://localhost/admin/races")));

        var user = (EditorialBrowserUser) ((SecurityContext) session.getAttribute(CONTEXT_KEY))
                .getAuthentication().getPrincipal();
        assertThat(user.accessToken).isEqualTo("access-token");
        assertThat(user.deadline).isEqualTo(idExpiry);
        assertThat(user.getSubject()).isEqualTo(SUBJECT);
        assertThat(user.getAuthorities()).extracting(Object::toString).containsExactly(CHIEF);

        mvc.perform(get("/admin/races").session(session)).andExpect(status().isOk())
                .andExpect(content().string("ok"));
        verify(permissions).eligible(any());
    }

    static java.util.stream.Stream<org.junit.jupiter.params.provider.Arguments> rejectedLogins() {
        return java.util.stream.Stream.of(
                org.junit.jupiter.params.provider.Arguments.of("subject mismatch",
                        (Consumer<Jwt.Builder>) id -> id.subject("someone-else"), false, true),
                org.junit.jupiter.params.provider.Arguments.of("expired ID token",
                        (Consumer<Jwt.Builder>) id -> id.issuedAt(longAgo())
                                .expiresAt(Instant.now().minusSeconds(1)), false, true),
                org.junit.jupiter.params.provider.Arguments.of("ID token without expiry",
                        (Consumer<Jwt.Builder>) id -> id.claims(c -> c.remove(JwtClaimNames.EXP)), false, true),
                org.junit.jupiter.params.provider.Arguments.of("invalid access credential",
                        (Consumer<Jwt.Builder>) id -> { }, true, true),
                org.junit.jupiter.params.provider.Arguments.of("no editorial role",
                        (Consumer<Jwt.Builder>) id -> { }, false, false));
    }

    @ParameterizedTest(name = "{0}")
    @org.junit.jupiter.params.provider.MethodSource("rejectedLogins")
    void browserLoginRejectsUnusableCredentials(String reason, Consumer<Jwt.Builder> idToken, boolean badAccess,
                                                boolean hasRoles) throws Exception {
        var session = new MockHttpSession();
        if (badAccess) {
            when(accessDecoder.decode("access-token")).thenThrow(new BadJwtException("expired"));
        }
        if (!hasRoles) {
            when(permissions.roles(any())).thenReturn(List.of());
        }

        mvc.perform(callback(session, idToken)).andExpect(status().isUnauthorized());

        assertThat(session.getAttribute(CONTEXT_KEY)).as(reason).isNull();
        assertThat(session.getAttribute(AUTHORIZATION_REQUEST_KEY)).as(reason).isNull();
    }

    @Test
    void browserLoginCallbacksWithoutSessionAreRejected() throws Exception {
        var result = mvc.perform(get("/admin/login/oauth2/code/editorial").param("code", "c").param("state", "s"))
                .andExpect(status().isUnauthorized()).andReturn();

        assertThat(result.getRequest().getSession(false)).isNull();
    }

    @Test
    void browserAdmitsEligibleEditors() throws Exception {
        mvc.perform(get("/admin").with(authentication(browserLogin(soon(), CORE_EDITOR))))
                .andExpect(status().isOk());
        verify(permissions).eligible(any());
    }

    @Test
    void browserLogsOutEditorsWhoseCredentialExpired() throws Exception {
        var session = populatedSession();

        mvc.perform(get("/admin").session(session)
                        .with(authentication(browserLogin(Instant.now().minusSeconds(1), CORE_EDITOR))))
                .andExpect(redirectedUrl(START));

        assertCleared(session);
        verify(permissions, never()).eligible(any());
    }

    @Test
    void browserDeniesAndLogsOutIneligibleEditors() throws Exception {
        var session = populatedSession();
        when(permissions.eligible(any())).thenThrow(new AccessDeniedException("closed"));

        mvc.perform(get("/admin").session(session)
                        .with(authentication(browserLogin(soon(), CORE_EDITOR))))
                .andExpect(status().isForbidden());

        assertCleared(session);
    }

    @Test
    void browserReportsAnUnavailableAuthorizationServiceWithoutLogout() throws Exception {
        var session = populatedSession();
        when(permissions.eligible(any())).thenThrow(new UnavailableException());

        mvc.perform(get("/admin").session(session)
                        .with(authentication(browserLogin(soon(), CORE_EDITOR))))
                .andExpect(status().isServiceUnavailable());

        assertThat(session.getAttribute(SAVED_REQUEST_KEY)).isNotNull();
    }

    @Test
    void browserDeniesSessionsOfOtherLogins() throws Exception {
        mvc.perform(get("/admin").with(authentication(new TestingAuthenticationToken("reader", "x", "ROLE_Player"))))
                .andExpect(status().isForbidden());
        verify(permissions, never()).eligible(any());
    }

    @Test
    void browserReportsAuthorizationOutagesRaisedBehindTheFilters() throws Exception {
        mvc.perform(get("/admin").header(FAIL, "unavailable")
                        .with(authentication(browserLogin(soon(), CORE_EDITOR))))
                .andExpect(status().isServiceUnavailable());
    }

    @ParameterizedTest
    @ValueSource(strings = {"committed", "broken"})
    void browserPropagatesOtherFailuresAndCommittedResponses(String failure) {
        assertThatThrownBy(() -> mvc.perform(get("/admin").header(FAIL, failure)
                .with(authentication(browserLogin(soon(), CORE_EDITOR)))))
                .hasRootCauseInstanceOf("committed".equals(failure)
                        ? UnavailableException.class : IllegalStateException.class);
    }

    @Test
    void browserLogoutClearsOnlyTheEditorialSessionState() throws Exception {
        var session = populatedSession();
        session.setAttribute("READER_STATE", "kept");

        mvc.perform(post("/admin/logout").session(session).with(csrf())
                        .with(authentication(browserLogin(soon(), CORE_EDITOR))))
                .andExpect(status().isNoContent());

        assertCleared(session);
        assertThat(session.isInvalid()).isFalse();
        assertThat(session.getAttribute("READER_STATE")).isEqualTo("kept");
    }

    @Test
    void browserFilterPassesRequestsWithoutAnyAuthentication() throws Exception {
        Filter editorial = editorialFilter(configured.getBean("browser", SecurityFilterChain.class));
        var chain = new MockFilterChain();

        editorial.doFilter(new MockHttpServletRequest("GET", "/admin"), new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
        verify(permissions, never()).eligible(any());
    }

    // ---- without identity provider -------------------------------------------------------------------------------

    @Test
    void withoutIdentityProviderTheApiDeniesEverything() throws Exception {
        disabledMvc.perform(get("/api/admin/races"))
                .andExpect(status().isUnauthorized()).andExpect(content().string(""));
        disabledMvc.perform(get("/api/admin/races").with(user("admin").roles("Admin")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void withoutIdentityProviderTheBrowserDeniesEverythingWithoutRedirect() throws Exception {
        disabledMvc.perform(get("/admin"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Location"));
        disabledMvc.perform(get("/admin").with(user("admin").roles("Admin")))
                .andExpect(status().isForbidden());
        disabledMvc.perform(get(START)).andExpect(status().isForbidden());
    }

    // ---- helpers -------------------------------------------------------------------------------------------------

    /** Starts the authorization request and answers the IdP callback with mocked token and ID-token handling. */
    private org.springframework.test.web.servlet.RequestBuilder callback(MockHttpSession session,
            Consumer<Jwt.Builder> idToken) throws Exception {
        var location = mvc.perform(get(START).session(session)).andReturn().getResponse().getRedirectedUrl();
        var query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        String nonce = decode(query.getFirst("nonce"));
        var id = Jwt.withTokenValue("id-token").header("alg", "RS256").issuer(ISSUER).subject(SUBJECT)
                .audience(List.of(BROWSER_CLIENT)).claim("nonce", nonce)
                .issuedAt(Instant.now().minusSeconds(MINUTE)).expiresAt(Instant.now().plusSeconds(LIFETIME - MINUTE));
        idToken.accept(id);
        Jwt idJwt = id.build();
        when(idTokenDecoders.createDecoder(any())).thenReturn(token -> idJwt);
        when(tokenResponses.getTokenResponse(any())).thenReturn(OAuth2AccessTokenResponse.withToken("access-token")
                .tokenType(OAuth2AccessToken.TokenType.BEARER).expiresIn(LIFETIME).scopes(Set.of("openid"))
                .additionalParameters(Map.of("id_token", "id-token")).build());
        return get("/admin/login/oauth2/code/editorial").session(session)
                .param("code", "authorization-code").param("state", decode(query.getFirst("state")));
    }

    private static MockHttpSession populatedSession() {
        var session = new MockHttpSession();
        session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(browserLogin(soon())));
        session.setAttribute(SAVED_REQUEST_KEY, "saved");
        session.setAttribute(CSRF_KEY, "csrf");
        session.setAttribute(AUTHORIZATION_REQUEST_KEY, "pending");
        var clients = new HashMap<String, OAuth2AuthorizedClient>();
        clients.put("editorial", new OAuth2AuthorizedClient(browser(), SUBJECT, new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "browser-access", Instant.now(), soon())));
        session.setAttribute(AUTHORIZED_CLIENTS_KEY, clients);
        return session;
    }

    private static void assertCleared(MockHttpSession session) {
        assertThat(session.getAttribute(CONTEXT_KEY)).isNull();
        assertThat(session.getAttribute(SAVED_REQUEST_KEY)).isNull();
        assertThat(session.getAttribute(CSRF_KEY)).isNull();
        assertThat(session.getAttribute(AUTHORIZATION_REQUEST_KEY)).isNull();
        assertThat(session.getAttribute(AUTHORIZED_CLIENTS_KEY)).isNull();
    }

    private static Filter editorialFilter(SecurityFilterChain chain) {
        List<Filter> filters = chain.getFilters();
        int authorization = 0;
        while (!(filters.get(authorization) instanceof AuthorizationFilter)) {
            authorization++;
        }
        Filter editorial = filters.get(authorization - 1);
        assertThat(editorial.getClass().getName()).startsWith(EditorialSecurityConfig.class.getName() + "$");
        return editorial;
    }

    private static String decode(String value) {
        return UriUtils.decode(value, StandardCharsets.UTF_8);
    }
}
