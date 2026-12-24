/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.application.port.in.ApiKeyLogin;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The filter chain of the REST API adds the API key filter only if API keys are configured, and creates a rate limiter
 * with the system clock if none is configured (ADR-061).
 */
class DcisSecurityConfigApiKeysTest {
    private final DcisSecurityConfig config = new DcisSecurityConfig();

    @SuppressWarnings("unchecked")
    private HttpSecurity chain(final ApiKeyLogin login, final ApiKeyRateLimiter limiter, final boolean bearer) {
        HttpSecurity http = mock(HttpSecurity.class, Answers.RETURNS_SELF);
        ObjectProvider<JwtDecoder> decoders = mock(ObjectProvider.class);
        ObjectProvider<ApiKeyLogin> logins = mock(ObjectProvider.class);
        ObjectProvider<ApiKeyRateLimiter> limits = mock(ObjectProvider.class);
        when(decoders.getIfAvailable()).thenReturn(bearer ? mock(JwtDecoder.class) : null);
        when(logins.getIfAvailable()).thenReturn(login);
        when(limits.getIfAvailable(any(Supplier.class))).thenAnswer(invocation -> limiter != null ? limiter
                : ((Supplier<ApiKeyRateLimiter>) invocation.getArgument(0)).get());

        config.dcisApiSecurityFilterChain(http, decoders, mock(KeycloakGroupJwtAuthenticationConverter.class), logins,
                limits);
        return http;
    }

    @Test
    void theApiKeyFilterComesBeforeTheBearerTokenOnlyWithApiKeys() {
        HttpSecurity with = chain(mock(ApiKeyLogin.class), null, true);
        HttpSecurity configured = chain(mock(ApiKeyLogin.class), mock(ApiKeyRateLimiter.class), false);
        HttpSecurity without = chain(null, null, true);

        verify(with, times(1)).addFilterBefore(any(ApiKeyAuthenticationFilter.class), eq(
                org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter
                        .class));
        verify(configured, times(1)).addFilterBefore(any(ApiKeyAuthenticationFilter.class), any());
        verify(without, never()).addFilterBefore(any(), any());
    }
}
