/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.web;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.security.SecurityCallerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The own profile of the current request (ADR-064): it is read once per request and caller, a changed name shows in the
 * next request, the name falls back to the user name, and a page renders without a readable profile.
 */
class OwnProfilesTest {
    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private final OwnProfiles own = new OwnProfiles(new SecurityCallerFactory(Fixtures.catalogue()), query);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private static void signIn(final String subject) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(subject).claim("iss", "https://issuer.test")
                .claim("name", "Name of the token").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of(), subject));
    }

    private static UserProfile profile(final String name) {
        return UserProfile.builder().id(UUID.randomUUID()).version(1L).created(NOW).modified(NOW)
                .issuer("https://issuer.test").subject("syn").userName("syn-user").name(name).timeZone("UTC")
                .roles(Set.of()).build();
    }

    @Test
    void anAnonymousVisitorHasNoProfileAndCausesNoQuery() {
        assertThat(own.find(request)).isEmpty();
        assertThat(own.displayName(request, "fallback")).isEqualTo("fallback");
        verifyNoInteractions(query);
    }

    @Test
    void theProfileIsReadOncePerRequestAndANewNameShowsInTheNextOne() {
        signIn("syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile("Old Name")), Optional.of(profile("New Name")));

        assertThat(own.find(request)).get().extracting(UserProfile::getName).isEqualTo("Old Name");
        assertThat(own.displayName(request, "fallback")).isEqualTo("Old Name");
        verify(query, times(1)).findOwn(any());

        assertThat(own.displayName(new MockHttpServletRequest(), "fallback")).isEqualTo("New Name");
        verify(query, times(2)).findOwn(any());
    }

    @Test
    void anotherCallerInTheSameRequestNeverGetsTheProfileOfTheFirstOne() {
        signIn("syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile("First")), Optional.empty());
        assertThat(own.displayName(request, "fallback")).isEqualTo("First");

        signIn("other");

        assertThat(own.displayName(request, "fallback")).isEqualTo("fallback");
        assertThat(own.find(request)).isEmpty();
        verify(query, times(2)).findOwn(any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void aBlankNameFallsBackToTheUserName(final String name) {
        signIn("syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile(name)));

        assertThat(own.displayName(request, "fallback")).isEqualTo("syn-user");
    }

    @Test
    void aLockedProfileKeepsItsName() {
        signIn("syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile("Locked").lock(Clock.fixed(NOW, ZoneOffset.UTC))));

        assertThat(own.displayName(request, "fallback")).isEqualTo("Locked");
    }

    @Test
    void aFailedReadGivesTheFallbackAndIsNotRepeatedInTheRequest() {
        signIn("syn");
        when(query.findOwn(any())).thenThrow(new IllegalStateException("database"));

        assertThat(own.displayName(request, "fallback")).isEqualTo("fallback");
        assertThat(own.find(request)).isEmpty();
        verify(query, times(1)).findOwn(any());
    }
}
