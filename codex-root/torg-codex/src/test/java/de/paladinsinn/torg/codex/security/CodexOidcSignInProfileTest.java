/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeySessionAuthentication;
import de.paladinsinn.security.DriveThruReaderAuthentication;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.security.GenerationAwareSecurityContextRepository;
import de.paladinsinn.torg.codex.api.security.CodexOidcAuthoritiesMapper;
import de.paladinsinn.torg.codex.api.security.CodexReaderOidcAuthentication;
import de.paladinsinn.torg.core.security.security.UserProfileAuthority;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The OIDC sign-in of a user profile hands the profile to the library load of its stored key, so a failure of the
 * background run reaches the user by the preferred notification channel (ADR-055).
 */
class CodexOidcSignInProfileTest {
    private static final String KEY = "synthetic-profile-key";
    private static final UUID PROFILE = UUID.randomUUID();

    private final CodexOidcAuthoritiesMapper mapper = mock(CodexOidcAuthoritiesMapper.class);
    private final ApiKeySessionAuthentication sessionAuthentication = mock(ApiKeySessionAuthentication.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    @SuppressWarnings("unchecked")
    void theStoredKeyLoadsTheLibraryForTheProfile() {
        OidcIdToken token = new OidcIdToken("id", Instant.EPOCH, Instant.EPOCH.plusSeconds(60), Map.of("sub", "s"));
        List<GrantedAuthority> authorities = List.of(new UserProfileAuthority(PROFILE),
                AuthorityUtils.createAuthorityList("SSO").getFirst());
        OAuth2AuthenticationToken signIn = new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token),
                authorities, "sso");
        when(mapper.storedKey(signIn)).thenReturn(Optional.of(KEY));
        when(sessionAuthentication.authenticateStoredKey(eq(KEY), isNull(), eq(signIn), any(), eq(request),
                eq(response), eq(PROFILE))).thenReturn(signIn);

        CodexOidcSignIn signIns = new CodexOidcSignIn(mock(GenerationAwareSecurityContextRepository.class), mapper,
                sessionAuthentication, null);

        assertThat(signIns.store(signIn, request, response)).isSameAs(signIn);
        ArgumentCaptor<Function<DriveThruUserDetails, ? extends DriveThruReaderAuthentication>> factory =
                ArgumentCaptor.forClass(Function.class);
        verify(sessionAuthentication).authenticateStoredKey(eq(KEY), isNull(), eq(signIn), factory.capture(),
                eq(request), eq(response), eq(PROFILE));
        assertThat(factory.getValue().apply(new DriveThruUserDetails(new DrivethruToken(), List.of())))
                .isInstanceOf(CodexReaderOidcAuthentication.class);
    }
}
