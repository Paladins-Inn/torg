/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries.Resolution;
import de.paladinsinn.torg.codex.api.security.CodexMcpLibraries.State;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The reader ownership of the MCP profile callers: an active profile with a stored key owns its library, a locked
 * profile, a profile without a key, and an unreadable profile own nothing, and the state of the library is shown. The
 * ownership is only {@code ROLE_<codex-id>} authorities, which the single censoring mechanism reads (constitution V).
 */
@ExtendWith(OutputCaptureExtension.class)
class CodexMcpReaderOwnershipTest {
    private static final String KEY = "synthetic-stored-drivethru-key";
    private final UserProfileQuery profiles = mock(UserProfileQuery.class);
    private final SecurityCallerFactory callers = new SecurityCallerFactory(SignInFixtures.CATALOGUE);
    private final CodexMcpLibraries libraries = mock(CodexMcpLibraries.class);
    private final UserProfile profile = mock(UserProfile.class);
    private final CodexMcpReaderOwnership filter = new CodexMcpReaderOwnership(profiles, callers, libraries);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private void storedKey(final String key) {
        when(profiles.findOwn(any())).thenReturn(Optional.of(profile));
        when(profile.isActive()).thenReturn(true);
        when(profile.hasDriveThruRpgApiKey()).thenReturn(key != null);
        when(profile.getDriveThruRpgApiKey()).thenReturn(key);
    }

    private static Authentication current() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Test
    void aBearerTokenOwnsTheLibraryOfItsStoredKey() throws Exception {
        storedKey(KEY);
        when(libraries.resolve(KEY)).thenReturn(new Resolution(State.OWNED, Set.of("paid", "ADMIN")));
        Authentication bearer = SignInFixtures.bearer("ROLE_EDITOR_paid");
        SecurityContextHolder.getContext().setAuthentication(bearer);
        MockHttpServletRequest request = new MockHttpServletRequest();

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(request.getAttribute(CodexMcpReaderOwnership.ATTRIBUTE)).isEqualTo(State.OWNED);
        assertThat(current()).isInstanceOf(JwtAuthenticationToken.class).isNotSameAs(bearer);
        assertThat(AuthorityUtils.authorityListToSet(current().getAuthorities()))
                .contains("ROLE_paid", "ROLE_EDITOR_paid").doesNotContain("ROLE_ADMIN");
        assertThat(current().getName()).isEqualTo(bearer.getName());
        assertThat(CodexSignIns.editorial(current())).isTrue();
    }

    @Test
    void aProfileApiKeyOwnsTheLibraryOfItsStoredKey() {
        storedKey(KEY);
        when(libraries.resolve(KEY)).thenReturn(new Resolution(State.OWNED, Set.of("paid")));

        assertThat(filter.expand(SignInFixtures.apiKey())).isEqualTo(State.OWNED);

        assertThat(current()).isInstanceOf(CodexMcpReaderAuthentication.class);
        assertThat(AuthorityUtils.authorityListToSet(current().getAuthorities())).contains("ROLE_paid");
    }

    @Test
    void whileTheLibraryLoadsTheCallerReadsTheFreeTier() {
        storedKey(KEY);
        when(libraries.resolve(KEY)).thenReturn(new Resolution(State.LOADING, Set.of()));
        Authentication bearer = SignInFixtures.bearer();
        SecurityContextHolder.getContext().setAuthentication(bearer);

        assertThat(filter.expand(bearer)).isEqualTo(State.LOADING);
        assertThat(current()).isSameAs(bearer);
    }

    @Test
    void withoutAStoredKeyOrWithABlankOneTheCallerOwnsNothing() {
        storedKey(null);
        assertThat(filter.expand(SignInFixtures.bearer())).isEqualTo(State.FREE);
        storedKey(" ");
        assertThat(filter.expand(SignInFixtures.bearer())).isEqualTo(State.FREE);
        when(profile.isActive()).thenReturn(false);
        storedKey(KEY);
        when(profile.isActive()).thenReturn(false);
        assertThat(filter.expand(SignInFixtures.apiKey())).isEqualTo(State.FREE);
        verifyNoInteractions(libraries);
    }

    @Test
    void aLockedProfileAndOtherCallersOwnNothing() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("s").claim("iss", "i").build();
        Authentication locked = new JwtAuthenticationToken(jwt,
                List.of(new UserProfileAuthority(SignInFixtures.PROFILE, false)), "locked");

        assertThat(filter.expand(locked)).isEqualTo(State.FREE);
        assertThat(filter.expand(new JwtAuthenticationToken(jwt, List.of(), "no profile"))).isEqualTo(State.FREE);
        assertThat(filter.expand(null)).isEqualTo(State.FREE);
        assertThat(filter.expand(new AnonymousAuthenticationToken("k", "anonymous",
                AuthorityUtils.createAuthorityList("ROLE_core-rulebook")))).isEqualTo(State.FREE);
        verifyNoInteractions(profiles, libraries);
    }

    @Test
    void theDriveThruKeyAlreadyOwnsItsLibrary() {
        assertThat(filter.expand(driveThru())).isEqualTo(State.OWNED);
        verifyNoInteractions(profiles, libraries);
    }

    @Test
    void anUnreadableProfileOwnsNothingAndTheKeyNeverReachesTheLog(final CapturedOutput output) {
        when(profiles.findOwn(any())).thenThrow(new IllegalStateException(KEY));

        assertThat(filter.expand(SignInFixtures.bearer())).isEqualTo(State.FREE);
        assertThat(output.getAll()).contains("mcp-reader-ownership").doesNotContain(KEY);
    }

    @Test
    void theStateOfTheRequestIsShown() {
        assertThat(CodexMcpReaderOwnership.current()).isEqualTo(State.FREE);
        SecurityContextHolder.getContext().setAuthentication(driveThru());
        assertThat(CodexMcpReaderOwnership.current()).isEqualTo(State.OWNED);
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        assertThat(CodexMcpReaderOwnership.current()).isEqualTo(State.OWNED);
        SecurityContextHolder.clearContext();
        assertThat(CodexMcpReaderOwnership.current()).isEqualTo(State.FREE);
        request.setAttribute(CodexMcpReaderOwnership.ATTRIBUTE, State.LOADING);
        assertThat(CodexMcpReaderOwnership.current()).isEqualTo(State.LOADING);
    }

    private static Authentication driveThru() {
        return ApiKeyAuthenticationToken.authenticated(new DriveThruUserDetails(new DrivethruToken(),
                List.of("paid")));
    }
}
