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
import de.paladinsinn.torg.codex.web.notification.WebNotificationSupport;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The OIDC sign-in hands a DriveThruRPG key of the profile to the asynchronous library load of the key sign-in, on a
 * notification channel registered before the redirect (ADR-023, ADR-064); without a key it is stored as it is.
 */
class CodexOidcSignInTest {
    private static final String KEY = "synthetic-profile-key";
    private static final String CHANNEL = "channel-1";

    private final GenerationAwareSecurityContextRepository contextRepository =
            mock(GenerationAwareSecurityContextRepository.class);
    private final CodexOidcAuthoritiesMapper mapper = mock(CodexOidcAuthoritiesMapper.class);
    private final ApiKeySessionAuthentication sessionAuthentication = mock(ApiKeySessionAuthentication.class);
    private final WebNotificationSupport notifications = mock(WebNotificationSupport.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    private static OAuth2AuthenticationToken oidc() {
        OidcIdToken token = new OidcIdToken("id", Instant.EPOCH, Instant.EPOCH.plusSeconds(60), Map.of("sub", "s"));
        return new OAuth2AuthenticationToken(new DefaultOidcUser(AuthorityUtils.createAuthorityList("SSO"), token),
                AuthorityUtils.createAuthorityList("SSO"), "sso");
    }

    @Test
    void collaboratorsAreRequiredExceptTheNotifications() {
        assertThatThrownBy(() -> new CodexOidcSignIn(null, mapper, sessionAuthentication, notifications))
                .hasMessage("contextRepository");
        assertThatThrownBy(() -> new CodexOidcSignIn(contextRepository, null, sessionAuthentication, notifications))
                .hasMessage("mapper");
        assertThatThrownBy(() -> new CodexOidcSignIn(contextRepository, mapper, null, notifications))
                .hasMessage("sessionAuthentication");
        assertThat(new CodexOidcSignIn(contextRepository, mapper, sessionAuthentication, null)).isNotNull();
    }

    @Test
    void aSignInWithoutKeyOrOfAnotherKindIsStoredAsItIs() {
        CodexOidcSignIn signIns = new CodexOidcSignIn(contextRepository, mapper, sessionAuthentication, notifications);
        OAuth2AuthenticationToken withoutKey = oidc();
        Authentication other = new TestingAuthenticationToken("other", null, "SSO");
        when(mapper.storedKey(withoutKey)).thenReturn(Optional.empty());

        assertThat(signIns.store(withoutKey, request, response)).isSameAs(withoutKey);
        assertThat(signIns.store(other, request, response)).isSameAs(other);

        verify(contextRepository).saveSignIn(withoutKey, request, response);
        verify(contextRepository).saveSignIn(other, request, response);
        verifyNoInteractions(sessionAuthentication, notifications);
    }

    @Test
    @SuppressWarnings("unchecked")
    void aStoredKeyLoadsTheLibraryLikeTheKeySignIn() {
        CodexOidcSignIn signIns = new CodexOidcSignIn(contextRepository, mapper, sessionAuthentication, notifications);
        OAuth2AuthenticationToken signIn = oidc();
        Authentication stored = new TestingAuthenticationToken("stored", null);
        when(mapper.storedKey(signIn)).thenReturn(Optional.of(KEY));
        when(notifications.getOrCreateChannelId(request, true)).thenReturn(CHANNEL);
        when(sessionAuthentication.authenticateStoredKey(eq(KEY), eq(CHANNEL), eq(signIn), any(), eq(request),
                eq(response))).thenReturn(stored);

        assertThat(signIns.store(signIn, request, response)).isSameAs(stored);

        ArgumentCaptor<Function<DriveThruUserDetails, ? extends DriveThruReaderAuthentication>> factory =
                ArgumentCaptor.forClass(Function.class);
        verify(sessionAuthentication).authenticateStoredKey(eq(KEY), eq(CHANNEL), eq(signIn), factory.capture(),
                eq(request), eq(response));
        DriveThruReaderAuthentication reader = factory.getValue()
                .apply(new DriveThruUserDetails(new DrivethruToken(), List.of("sourcebook-aysle")));
        assertThat(reader).isInstanceOf(CodexReaderOidcAuthentication.class);
        assertThat(reader.getPrincipal()).isSameAs(signIn.getPrincipal());
        assertThat(AuthorityUtils.authorityListToSet(reader.getAuthorities()))
                .containsExactlyInAnyOrder("SSO", "ROLE_sourcebook-aysle");
        verifyNoInteractions(contextRepository);
    }

    @Test
    void withoutNotificationsTheKeyLoadsWithoutAChannelOfItsOwn() {
        CodexOidcSignIn signIns = new CodexOidcSignIn(contextRepository, mapper, sessionAuthentication, null);
        OAuth2AuthenticationToken signIn = oidc();
        when(mapper.storedKey(signIn)).thenReturn(Optional.of(KEY));
        when(sessionAuthentication.authenticateStoredKey(eq(KEY), isNull(), eq(signIn), any(), eq(request),
                eq(response))).thenReturn(signIn);

        assertThat(signIns.store(signIn, request, response)).isSameAs(signIn);
    }
}
