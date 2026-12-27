/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.Fixtures;
import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileQuery;
import de.paladinsinn.torg.core.security.domain.RoleCatalogue;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.IdTokenClaimNames;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The roles of a web session (ADR-064): a role that the stored profile no longer holds is gone within the maximum age,
 * a role that was granted later never appears, a scoped role counts exactly, and an authority that is no role stays.
 * The profiles, scopes, and publications are synthetic.
 */
class ProfileSessionRolesTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final UUID PROFILE = UUID.fromString("00000000-0000-4000-8000-0000000000d2");
    private static final Duration MAX_AGE = Duration.ofMinutes(1);
    /** The reader ownership of a synthetic publication: an authority of the application, no role. */
    private static final String OWNERSHIP = "ROLE_syn-publication";
    private static final String EDITOR_A = "ROLE_EDITOR_SYN-A";

    private final MovingClock clock = new MovingClock();
    private final UserProfileQuery query = mock(UserProfileQuery.class);
    private ProfileSessionState state;

    @BeforeEach
    void setUp() {
        state = state(Fixtures.catalogue());
    }

    private ProfileSessionState state(final RoleCatalogue catalogue) {
        return new ProfileSessionState(query, new SecurityCallerFactory(catalogue), catalogue, MAX_AGE, clock);
    }

    private void stored(final String... roles) {
        when(query.findOwn(any())).thenReturn(Optional.of(UserProfile.newFor(PROFILE,
                new UserProfile.Identity(ISSUER, "syn"), "syn", null, null, Set.of(roles), null, clock)));
    }

    private static List<GrantedAuthority> authorities(final String... roles) {
        List<GrantedAuthority> result = new ArrayList<>(List.of(new SimpleGrantedAuthority("OIDC_USER"),
                new UserProfileAuthority(PROFILE, true)));
        for (String role : roles) {
            result.add(new SimpleGrantedAuthority(role));
        }
        return result;
    }

    private static OAuth2AuthenticationToken session(final Instant login, final String... roles) {
        Map<String, Object> claims = new HashMap<>(Map.of(IdTokenClaimNames.ISS, ISSUER, IdTokenClaimNames.SUB,
                "syn"));
        List<GrantedAuthority> authorities = authorities(roles);
        OAuth2AuthenticationToken session = new OAuth2AuthenticationToken(new DefaultOidcUser(authorities,
                new OidcIdToken("id", login, login == null ? null : login.plusSeconds(60), claims)), authorities,
                "sso");
        session.setDetails("details");
        return session;
    }

    private static Collection<String> names(final Authentication authentication) {
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(name -> name.startsWith("ROLE_")).toList();
    }

    @Test
    void aRevokedRoleIsGoneWithinTheMaximumAgeAndTheOwnershipStays() {
        OAuth2AuthenticationToken session = session(clock.instant().minusSeconds(3600), "ROLE_ADMIN", EDITOR_A,
                OWNERSHIP);
        stored(Fixtures.ADMIN, Fixtures.EDITOR_A);
        assertThat(state.current(session)).isSameAs(session);

        stored(Fixtures.EDITOR_A);
        clock.advance(MAX_AGE.minusMillis(1));
        assertThat(state.current(session)).as("the remembered state still counts").isSameAs(session);
        clock.advance(Duration.ofMillis(1));
        Authentication current = state.current(session);

        assertThat(names(current)).containsExactlyInAnyOrder(EDITOR_A, OWNERSHIP);
        assertThat(List.<GrantedAuthority>copyOf(current.getAuthorities()))
                .as("the profile stays active, so the user keeps the own profile")
                .contains(new UserProfileAuthority(PROFILE, true), new SimpleGrantedAuthority("OIDC_USER"));
        assertThat(current.getPrincipal()).isSameAs(session.getPrincipal());
        assertThat(current.getDetails()).isEqualTo("details");
        assertThat(names(session)).as("the session is not changed").contains("ROLE_ADMIN");
        verify(query, times(2)).findOwn(any());
    }

    @Test
    void aRoleGrantedLaterNeverAppears() {
        OAuth2AuthenticationToken session = session(clock.instant().minusSeconds(3600), EDITOR_A);
        stored(Fixtures.ADMIN, Fixtures.CHIEF, Fixtures.EDITOR_A);
        assertThat(state.current(session)).isSameAs(session);

        stored(Fixtures.ADMIN, Fixtures.EDITOR_B);
        clock.advance(MAX_AGE);
        assertThat(names(state.current(session))).as("neither admin nor the other scope").isEmpty();
    }

    @Test
    void aScopedRoleAndTheFixedRoleOfTheSameNameCountExactly() {
        ProfileSessionState news = state(new RoleCatalogue(List.of("admin", "editor"),
                Map.of("editor", "ROLE_EDITOR_"), Map.of("editor", List.of("syn-faction", "syn-faction-two"))));
        OAuth2AuthenticationToken session = session(null, "ROLE_EDITOR", "ROLE_EDITOR_syn-faction",
                "ROLE_EDITOR_syn-faction-two");

        stored("editor/syn-faction");
        assertThat(names(news.current(session))).containsExactly("ROLE_EDITOR_syn-faction");
        stored("editor");
        clock.advance(MAX_AGE);
        assertThat(names(news.current(session))).containsExactly("ROLE_EDITOR");
    }

    @Test
    void anActiveStateCountsDuringAFailureWithinTheGraceOnly() {
        OAuth2AuthenticationToken session = session(null, "ROLE_ADMIN", EDITOR_A, OWNERSHIP);
        stored(Fixtures.EDITOR_A);
        state.current(session);
        when(query.findOwn(any())).thenThrow(new IllegalStateException("synthetic"));

        clock.advance(ProfileSessionState.DEFAULT_FAILURE_GRACE.minusMillis(1));
        assertThat(names(state.current(session))).containsExactlyInAnyOrder(EDITOR_A, OWNERSHIP);
        clock.advance(Duration.ofMillis(1));
        Authentication current = state.current(session);
        assertThat(names(current)).containsExactly(OWNERSHIP);
        assertThat(List.<GrantedAuthority>copyOf(current.getAuthorities()))
                .contains(new UserProfileAuthority(PROFILE, false));
    }

    @Test
    void anInactiveStateCountsDuringAFailureAtAnyAge() {
        OAuth2AuthenticationToken session = session(null, "ROLE_ADMIN");
        when(query.findOwn(any())).thenReturn(Optional.of(UserProfile.newFor(PROFILE,
                new UserProfile.Identity(ISSUER, "syn"), "syn", null, null, Set.of(Fixtures.ADMIN), null, clock)
                .lock(clock)));
        assertThat(names(state.current(session))).isEmpty();

        when(query.findOwn(any())).thenThrow(new IllegalStateException("synthetic"));
        clock.advance(Duration.ofDays(30));
        assertThat(names(state.current(session))).isEmpty();
    }

    @Test
    void aForgottenProfileIsReadAgainAtOnceAndCountsForNoFailure() {
        OAuth2AuthenticationToken session = session(clock.instant().minusSeconds(3600), "ROLE_ADMIN", EDITOR_A);
        stored(Fixtures.ADMIN, Fixtures.EDITOR_A);
        state.current(session);

        stored(Fixtures.EDITOR_A);
        state.forget(PROFILE);
        assertThat(names(state.current(session))).containsExactly(EDITOR_A);

        when(query.findOwn(any())).thenThrow(new IllegalStateException("synthetic"));
        state.forget(PROFILE);
        assertThat(names(state.current(session))).isEmpty();
    }

    private static Optional<UserProfile> profile(final String... roles) {
        return Optional.of(UserProfile.newFor(PROFILE, new UserProfile.Identity(ISSUER, "syn"), "syn", null, null,
                Set.of(roles), null, new MovingClock()));
    }

    @Test
    void aRevocationDuringTheReadNeverLeavesTheOldRolesBehind() {
        OAuth2AuthenticationToken session = session(null, "ROLE_ADMIN", EDITOR_A);
        when(query.findOwn(any())).thenAnswer(call -> {
            // The read has the old roles, and the revocation ends before the read does.
            state.forget(PROFILE);
            return profile(Fixtures.ADMIN, Fixtures.EDITOR_A);
        }).thenReturn(profile(Fixtures.EDITOR_A));

        assertThat(names(state.current(session))).containsExactly(EDITOR_A);
        assertThat(names(state.current(session))).containsExactly(EDITOR_A);
        verify(query, times(2)).findOwn(any());
    }

    @Test
    void aFailedReadDuringARevocationDoesNotUseTheForgottenState() {
        OAuth2AuthenticationToken session = session(null, "ROLE_ADMIN");
        stored(Fixtures.ADMIN);
        assertThat(state.current(session)).isSameAs(session);

        clock.advance(MAX_AGE);
        when(query.findOwn(any())).thenAnswer(call -> {
            state.forget(PROFILE);
            throw new IllegalStateException("synthetic");
        });
        assertThat(names(state.current(session))).isEmpty();
    }

    @Test
    void theGraceIsNeverNegative() {
        RoleCatalogue catalogue = Fixtures.catalogue();
        SecurityCallerFactory callers = new SecurityCallerFactory(catalogue);
        assertThatIllegalArgumentException().isThrownBy(() -> new ProfileSessionState(query, callers, catalogue,
                MAX_AGE, Duration.ofSeconds(-1), clock));
    }

    @Test
    void aFailedReadKeepsTheLastKnownRoles() {
        OAuth2AuthenticationToken session = session(null, "ROLE_ADMIN", EDITOR_A);
        stored(Fixtures.EDITOR_A);
        assertThat(names(state.current(session))).containsExactly(EDITOR_A);

        clock.advance(MAX_AGE);
        when(query.findOwn(any())).thenThrow(new IllegalStateException("synthetic"));
        assertThat(names(state.current(session))).containsExactly(EDITOR_A);
    }

    @Test
    void aNewLoginNeverLosesItsNewRoleToAStateFromBeforeTheLogin() {
        stored(Fixtures.EDITOR_A);
        assertThat(names(state.current(session(clock.instant().minusSeconds(3600), EDITOR_A))))
                .containsExactly(EDITOR_A);

        // The role is granted, and the user signs in again within the maximum age.
        stored(Fixtures.ADMIN, Fixtures.EDITOR_A);
        clock.advance(Duration.ofSeconds(20));
        OAuth2AuthenticationToken renewed = session(clock.instant(), "ROLE_ADMIN", EDITOR_A);
        assertThat(state.current(renewed)).isSameAs(renewed);
        verify(query, times(2)).findOwn(any());
    }

    @Test
    void aStateReadAfterTheLoginSettledIsRemembered() {
        OAuth2AuthenticationToken session = session(clock.instant(), "ROLE_ADMIN");
        stored();
        assertThat(names(state.current(session))).isEmpty();
        clock.advance(ProfileSessionState.LOGIN_SETTLES);
        assertThat(names(state.current(session))).isEmpty();
        verify(query, times(2)).findOwn(any());

        clock.advance(MAX_AGE.minusMillis(1));
        assertThat(names(state.current(session))).isEmpty();
        verify(query, times(2)).findOwn(any());
    }

    @Test
    void aSessionWithoutTheTimeOfItsLoginUsesTheRememberedState() {
        stored();
        List<GrantedAuthority> authorities = authorities("ROLE_ADMIN");
        OAuth2AuthenticationToken plain = new OAuth2AuthenticationToken(new DefaultOAuth2User(authorities,
                Map.of("sub", "syn"), "sub"), authorities, "sso");

        assertThat(names(state.current(plain))).isEmpty();
        assertThat(names(state.current(plain))).isEmpty();
        assertThat(names(state.current(session(null, "ROLE_ADMIN")))).isEmpty();
        verify(query, times(1)).findOwn(any());
    }
}
