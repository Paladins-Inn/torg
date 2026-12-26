/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The state of the profile of a web session is read again (ADR-064): a profile locked or closed during the session
 * loses its roles and its ownership within the maximum age, while a missing profile and other authentications stay as
 * they are; a failed read keeps the last known state and fails closed without one.
 */
@ExtendWith(MockitoExtension.class)
class ProfileSessionStateTest {
    private static final String ISSUER = "https://sso.example.test/realms/syn";
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000d1");
    private static final Instant NOW = Instant.parse("2026-12-26T12:00:00Z");

    @Mock
    private UserProfileQuery query;
    private final AtomicReference<Instant> now = new AtomicReference<>(NOW);
    private ProfileSessionState state;

    @BeforeEach
    void setUp() {
        Clock clock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(final java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now.get();
            }
        };
        state = new ProfileSessionState(query, new SecurityCallerFactory(Fixtures.catalogue()), Fixtures.catalogue(),
                Duration.ofMinutes(1), clock);
    }

    private static OAuth2AuthenticationToken session(final UUID profileId, final boolean active,
                                                     final String subject) {
        List<GrantedAuthority> authorities = new ArrayList<>(List.of(new SimpleGrantedAuthority("OIDC_USER"),
                new SimpleGrantedAuthority(Fixtures.catalogue().authorityOf(Fixtures.ADMIN)),
                new UserProfileAuthority(profileId, active)));
        OidcIdToken token = new OidcIdToken("id", NOW, NOW.plusSeconds(60), Map.of("iss", ISSUER, "sub", subject));
        OAuth2AuthenticationToken session = new OAuth2AuthenticationToken(new DefaultOidcUser(authorities, token),
                authorities, "sso");
        session.setDetails("details");
        return session;
    }

    private static UserProfile profile(final UUID id) {
        return UserProfile.builder().id(id).version(1L).created(NOW).modified(NOW).issuer(ISSUER).subject("syn")
                .userName("syn").name("Syn").timeZone("UTC").roles(Set.of(Fixtures.ADMIN)).build();
    }

    private static Clock fixed() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }

    @Test
    void otherAuthenticationsAndSessionsWithoutAnActiveProfileStayAsTheyAre() {
        Authentication other = new TestingAuthenticationToken("syn", "n/a", List.of(new UserProfileAuthority(PROFILE)));
        OAuth2AuthenticationToken inactive = session(PROFILE, false, "syn");
        OAuth2AuthenticationToken noProfile = new OAuth2AuthenticationToken(inactive.getPrincipal(),
                List.of(new SimpleGrantedAuthority("OIDC_USER")), "sso");

        assertThat(state.current(null)).isNull();
        assertThat(state.current(other)).isSameAs(other);
        assertThat(state.current(inactive)).isSameAs(inactive);
        assertThat(state.current(noProfile)).isSameAs(noProfile);
        verifyNoInteractions(query);
    }

    @Test
    void anActiveProfileKeepsTheSessionAndALockedOneLosesRolesAndOwnership() {
        OAuth2AuthenticationToken session = session(PROFILE, true, "syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile(PROFILE)));
        assertThat(state.current(session)).isSameAs(session);

        now.set(NOW.plusSeconds(61));
        when(query.findOwn(any())).thenReturn(Optional.of(profile(PROFILE).lock(fixed())));
        Authentication current = state.current(session);

        assertThat(current).isInstanceOf(OAuth2AuthenticationToken.class).isNotSameAs(session);
        assertThat(List.<GrantedAuthority>copyOf(current.getAuthorities())).containsExactlyInAnyOrder(new SimpleGrantedAuthority("OIDC_USER"),
                new UserProfileAuthority(PROFILE, false));
        assertThat(current.getPrincipal()).isSameAs(session.getPrincipal());
        assertThat(current.getDetails()).isEqualTo("details");
        assertThat(((OAuth2AuthenticationToken) current).getAuthorizedClientRegistrationId()).isEqualTo("sso");
    }

    @Test
    void theStateIsRememberedForTheMaximumAge() {
        OAuth2AuthenticationToken session = session(PROFILE, true, "syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile(PROFILE).close(Period.ofYears(3), fixed())));

        assertThat(state.current(session)).isNotSameAs(session);
        now.set(NOW.plusSeconds(59));
        assertThat(state.current(session)).isNotSameAs(session);
        verify(query, times(1)).findOwn(any());
        now.set(NOW.plusSeconds(60));
        assertThat(state.current(session)).isNotSameAs(session);
        verify(query, times(2)).findOwn(any());
    }

    @Test
    void aFailedReadKeepsTheLastKnownStateAndFailsClosedWithoutOne() {
        OAuth2AuthenticationToken known = session(PROFILE, true, "syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile(PROFILE)));
        assertThat(state.current(known)).isSameAs(known);

        now.set(NOW.plusSeconds(61));
        when(query.findOwn(any())).thenThrow(new IllegalStateException("synthetic"));
        assertThat(state.current(known)).as("the last known state: active").isSameAs(known);

        OAuth2AuthenticationToken unknown = session(UUID.randomUUID(), true, "syn");
        Authentication current = state.current(unknown);
        assertThat(current).as("no known state: fail closed").isNotSameAs(unknown);
        assertThat(List.<GrantedAuthority>copyOf(current.getAuthorities()))
                .doesNotContain(new SimpleGrantedAuthority(Fixtures.catalogue().authorityOf(Fixtures.ADMIN)));
    }

    @Test
    void aFailedReadKeepsAKnownInactiveState() {
        OAuth2AuthenticationToken session = session(PROFILE, true, "syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile(PROFILE).lock(fixed())));
        assertThat(state.current(session)).isNotSameAs(session);

        now.set(NOW.plusSeconds(61));
        when(query.findOwn(any())).thenThrow(new IllegalStateException("synthetic"));
        assertThat(state.current(session)).isNotSameAs(session);
    }

    @Test
    void aMissingOrForeignProfileChangesNothing() {
        OAuth2AuthenticationToken session = session(PROFILE, true, "syn");
        when(query.findOwn(any())).thenReturn(Optional.empty());
        assertThat(state.current(session)).isSameAs(session);

        OAuth2AuthenticationToken foreign = session(UUID.randomUUID(), true, "syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile(PROFILE).lock(fixed())));
        assertThat(state.current(foreign)).isSameAs(foreign);

    }

    @Test
    void theMemoryIsBoundedAndTheMaximumAgePositive() {
        when(query.findOwn(any())).thenReturn(Optional.empty());
        OAuth2AuthenticationToken first = session(PROFILE, true, "syn");
        state.current(first);
        for (int i = 0; i < ProfileSessionState.DEFAULT_CAPACITY; i++) {
            state.current(session(UUID.randomUUID(), true, "syn"));
        }
        state.current(first);
        verify(query, times(ProfileSessionState.DEFAULT_CAPACITY + 2)).findOwn(any());

        SecurityCallerFactory callers = new SecurityCallerFactory(Fixtures.catalogue());
        assertThatIllegalArgumentException().isThrownBy(() -> new ProfileSessionState(query, callers,
                Fixtures.catalogue(), Duration.ZERO, fixed()));
        assertThatIllegalArgumentException().isThrownBy(() -> new ProfileSessionState(query, callers,
                Fixtures.catalogue(), Duration.ofSeconds(-1), fixed()));
    }

    @Test
    void theFilterSetsTheCurrentAuthenticationForTheRequestOnly() throws Exception {
        OAuth2AuthenticationToken session = session(PROFILE, true, "syn");
        when(query.findOwn(any())).thenReturn(Optional.of(profile(PROFILE).lock(fixed())));
        ProfileSessionStateFilter filter = new ProfileSessionStateFilter(state);
        SecurityContext stored = SecurityContextHolder.createEmptyContext();
        stored.setAuthentication(session);
        SecurityContextHolder.setContext(stored);
        AtomicReference<Authentication> seen = new AtomicReference<>();
        try {
            filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(),
                    (request, response) -> seen.set(SecurityContextHolder.getContext().getAuthentication()));

            assertThat(List.<GrantedAuthority>copyOf(seen.get().getAuthorities())).contains(new UserProfileAuthority(PROFILE, false));
            assertThat(stored.getAuthentication()).as("the context of the session is not changed").isSameAs(session);

            SecurityContextHolder.setContext(stored);
            SecurityContextHolder.getContext().setAuthentication(null);
            filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(),
                    (request, response) -> seen.set(SecurityContextHolder.getContext().getAuthentication()));
            assertThat(seen.get()).isNull();
            assertThat(SecurityContextHolder.getContext()).isSameAs(stored);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
