/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The building blocks of the admin security chains (ADR-064) that the integration tests do not reach: the audience
 * check, the answer of an unavailable authorization service, and the check of the active profile.
 */
class CodexAdminSecurityConfigTest {
    private static final UUID PROFILE = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final SecurityCallerFactory callers = new SecurityCallerFactory(
            new RoleCatalogue(List.of("admin", "chief-editor"), Map.of("editors", "ROLE_EDITOR_")));

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theAdminApiNeedsTheAudience() {
        assertThatThrownBy(() -> CodexAdminSecurityConfig.requireAudience(new MockEnvironment()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining(CodexAdminSecurityConfig.AUDIENCES);
        assertThatThrownBy(() -> CodexAdminSecurityConfig.requireAudience(
                new MockEnvironment().withProperty(CodexAdminSecurityConfig.AUDIENCES, " ")))
                .isInstanceOf(IllegalStateException.class);
        CodexAdminSecurityConfig.requireAudience(
                new MockEnvironment().withProperty(CodexAdminSecurityConfig.AUDIENCES, "torg-codex"));
    }

    @Test
    void theAdminApiReadsTheAudienceAsYamlList() {
        CodexAdminSecurityConfig.requireAudience(
                new MockEnvironment().withProperty(CodexAdminSecurityConfig.AUDIENCES + "[0]", "torg-codex"));
        assertThatThrownBy(() -> CodexAdminSecurityConfig.requireAudience(
                new MockEnvironment().withProperty(CodexAdminSecurityConfig.AUDIENCES + "[0]", "")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void theAdminBrowserNeedsTheClientRegistration() {
        var clients = org.mockito.Mockito.mock(org.springframework.beans.factory.ObjectProvider.class);

        assertThatThrownBy(() -> new CodexAdminSecurityConfig.Sso().adminBrowser(null, null, null, null, null, null,
                null, null, null, null, null, null, clients, new MockEnvironment()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("client registration sso");
    }

    @Test
    void anUnavailableAuthorizationServiceAnswers503() throws Exception {
        FilterChain unavailable = (req, res) -> {
            throw new IllegalStateException(new EditorialPermissionsPort.UnavailableException());
        };
        var api = new MockHttpServletResponse();
        new CodexAdminSecurityConfig.UnavailableFilter(true).doFilter(new MockHttpServletRequest(), api, unavailable);
        var browser = new MockHttpServletResponse();
        new CodexAdminSecurityConfig.UnavailableFilter(false).doFilter(new MockHttpServletRequest(), browser,
                unavailable);

        assertThat(api.getStatus()).isEqualTo(503);
        assertThat(api.getContentAsString()).contains("\"code\":\"unavailable\"");
        assertThat(api.getHeader("Cache-Control")).contains("no-store");
        assertThat(browser.getStatus()).isEqualTo(503);
    }

    @Test
    void otherFailuresAndCommittedResponsesPassThrough() {
        FilterChain failing = (req, res) -> {
            throw new ServletException("other");
        };
        assertThatThrownBy(() -> new CodexAdminSecurityConfig.UnavailableFilter(true)
                .doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), failing))
                .isInstanceOf(ServletException.class);

        var committed = new MockHttpServletResponse();
        committed.setCommitted(true);
        assertThatThrownBy(() -> new CodexAdminSecurityConfig.UnavailableFilter(false)
                .doFilter(new MockHttpServletRequest(), committed, (req, res) -> {
                    throw new EditorialPermissionsPort.UnavailableException();
                })).isInstanceOf(EditorialPermissionsPort.UnavailableException.class);
    }

    @Test
    void anActiveProfilePasses() throws Exception {
        signIn(true);
        when(profiles.findOwn(any())).thenReturn(Optional.of(profile(false)));
        var chain = new MockFilterChain();

        new CodexAdminSecurityConfig.ActiveProfileFilter(profiles, callers)
                .doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void aLockedOrMissingProfileIsRefused() throws Exception {
        signIn(true);
        when(profiles.findOwn(any())).thenReturn(Optional.of(profile(true))).thenReturn(Optional.empty());
        for (int attempt = 0; attempt < 2; attempt++) {
            var response = new MockHttpServletResponse();
            var chain = new MockFilterChain();
            new CodexAdminSecurityConfig.ActiveProfileFilter(profiles, callers)
                    .doFilter(new MockHttpServletRequest(), response, chain);

            assertThat(response.getStatus()).isEqualTo(403);
            assertThat(chain.getRequest()).isNull();
        }
    }

    @Test
    void anUnreadableProfileFailsClosed() throws Exception {
        signIn(true);
        when(profiles.findOwn(any())).thenThrow(new IllegalStateException("database"));
        var response = new MockHttpServletResponse();

        new CodexAdminSecurityConfig.ActiveProfileFilter(profiles, callers)
                .doFilter(new MockHttpServletRequest(), response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(503);
    }

    @Test
    void requestsWithoutProfileAreNotChecked() throws Exception {
        signIn(false);
        var chain = new MockFilterChain();
        new CodexAdminSecurityConfig.ActiveProfileFilter(profiles, callers)
                .doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);
        SecurityContextHolder.clearContext();
        var anonymous = new MockFilterChain();
        new CodexAdminSecurityConfig.ActiveProfileFilter(profiles, callers)
                .doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), anonymous);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(anonymous.getRequest()).isNotNull();
        verifyNoInteractions(profiles);
    }

    @Test
    void theRuleDecidesOnTheAuthentication() {
        var decision = CodexAdminSecurityConfig.allow(auth -> auth == null).authorize(() -> null, null);

        assertThat(decision).isNotNull();
        assertThat(decision.isGranted()).isTrue();
    }

    private static void signIn(final boolean withProfile) {
        List<GrantedAuthority> authorities = new ArrayList<>(AuthorityUtils.createAuthorityList("ROLE_CHIEF_EDITOR"));
        if (withProfile) {
            authorities.add(new UserProfileAuthority(PROFILE));
        }
        var id = new OidcIdToken("id", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "synthetic-subject", "iss", "https://issuer.example.test/realm"));
        SecurityContextHolder.getContext().setAuthentication(
                new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, id), authorities, "sso"));
    }

    private static UserProfile profile(final boolean locked) {
        UserProfile profile = UserProfile.newFor(PROFILE, new UserProfile.Identity(
                        "https://issuer.example.test/realm", "synthetic-subject"), "quinn", null, null, Set.of(), null,
                Clock.systemUTC());
        return locked ? profile.lock(Clock.systemUTC()) : profile;
    }
}
