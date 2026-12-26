/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilter;
import de.paladinsinn.torg.core.security.security.ApiKeyAuthenticationFilterFactory;
import de.paladinsinn.torg.core.security.security.RoleGroupJwtAuthenticationConverter;
import de.paladinsinn.torg.core.security.security.UserProfileLoginAuthoritiesMapper;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The filter chain of the REST API always adds the API key filter of torg-security before the bearer token (ADR-061,
 * ADR-064), and with the profile {@code sso} it refuses to start without the audience of the bearer tokens, without
 * their decoder, or without the client registration of the login (fail fast, constitution V).
 */
class DcisSecurityConfigApiKeysTest {
    private static final String AUDIENCES = "spring.security.oauth2.resourceserver.jwt.audiences";

    private final DcisSecurityConfig config = new DcisSecurityConfig();

    @SuppressWarnings("unchecked")
    private HttpSecurity chain(final boolean bearer, final MockEnvironment environment) {
        HttpSecurity http = mock(HttpSecurity.class, Answers.RETURNS_SELF);
        ObjectProvider<JwtDecoder> decoders = mock(ObjectProvider.class);
        when(decoders.getIfAvailable()).thenReturn(bearer ? mock(JwtDecoder.class) : null);
        ApiKeyAuthenticationFilterFactory apiKeys = mock(ApiKeyAuthenticationFilterFactory.class);
        when(apiKeys.create()).thenReturn(mock(ApiKeyAuthenticationFilter.class));

        config.dcisApiSecurityFilterChain(http, decoders, mock(RoleGroupJwtAuthenticationConverter.class), apiKeys,
                environment);
        return http;
    }

    private static MockEnvironment sso(final String audience) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("sso");
        if (audience != null) {
            environment.setProperty(AUDIENCES, audience);
        }
        return environment;
    }

    @Test
    void theApiKeyFilterComesBeforeTheBearerToken() {
        HttpSecurity with = chain(true, new MockEnvironment());
        HttpSecurity without = chain(false, new MockEnvironment());

        verify(with, times(1)).addFilterBefore(any(ApiKeyAuthenticationFilter.class),
                eq(BearerTokenAuthenticationFilter.class));
        verify(with).oauth2ResourceServer(any());
        verify(without, times(1)).addFilterBefore(any(ApiKeyAuthenticationFilter.class), any());
        verify(without, never()).oauth2ResourceServer(any());
        verify(without).exceptionHandling(any());
    }

    @Test
    void theProfileSsoNeedsTheAudienceAndTheDecoder() {
        assertThatNoException().isThrownBy(() -> chain(true, sso("dcis-client")));
        assertThatIllegalStateException().isThrownBy(() -> chain(true, sso(null))).withMessageContaining(AUDIENCES);
        assertThatIllegalStateException().isThrownBy(() -> chain(true, sso(" "))).withMessageContaining(AUDIENCES);
        assertThatIllegalStateException().isThrownBy(() -> chain(false, sso("dcis-client")))
                .withMessageContaining("JWT decoder");
    }

    @Test
    @SuppressWarnings("unchecked")
    void theProfileSsoNeedsTheClientRegistrationOfTheLogin() {
        HttpSecurity http = mock(HttpSecurity.class, Answers.RETURNS_SELF);
        ObjectProvider<ClientRegistrationRepository> registrations = mock(ObjectProvider.class);

        assertThatIllegalStateException().isThrownBy(() -> config.dcisSecurityFilterChain(http, registrations,
                mock(UserProfileLoginAuthoritiesMapper.class), sso("dcis-client")))
                .withMessageContaining("client registration");
        assertThatNoException().isThrownBy(() -> config.dcisSecurityFilterChain(http, registrations,
                mock(UserProfileLoginAuthoritiesMapper.class), new MockEnvironment()));
    }
}
