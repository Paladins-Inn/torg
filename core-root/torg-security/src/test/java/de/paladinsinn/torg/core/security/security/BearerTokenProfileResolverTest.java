/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.security;

import de.paladinsinn.torg.core.security.MovingClock;
import de.paladinsinn.torg.core.security.application.port.in.LoginIdentity;
import de.paladinsinn.torg.core.security.application.port.in.SignedIn;
import de.paladinsinn.torg.core.security.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.core.security.application.port.in.UserProfileLogin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * The profile of a bearer token, created just in time and remembered by the identity for a limited time (ADR-056,
 * ADR-064), adapted from the DCIS test of the same name. All identities are synthetic.
 */
@ExtendWith(MockitoExtension.class)
class BearerTokenProfileResolverTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";
    private static final UUID PROFILE_A = UUID.fromString("00000000-0000-4000-8000-0000000000f1");
    private static final UUID PROFILE_B = UUID.fromString("00000000-0000-4000-8000-0000000000f2");
    private static final UUID PROFILE_C = UUID.fromString("00000000-0000-4000-8000-0000000000f3");
    private static final LoginIdentity A = identity("a");
    private static final LoginIdentity B = identity("b");
    private static final LoginIdentity C = identity("c");

    private final MovingClock clock = new MovingClock();

    @Mock
    private UserProfileLogin login;

    private static LoginIdentity identity(final String name) {
        return new LoginIdentity(ISSUER, "sub-" + name, "syn-" + name, null, null, Set.of("admin"), null);
    }

    private static SignedIn signedIn(final UUID profile) {
        return new SignedIn(profile, Set.of(), true);
    }

    @Test
    void theCollaboratorsAreRequiredAndTheLimitsPositive() {
        Duration minute = Duration.ofMinutes(1);
        assertThatNullPointerException().isThrownBy(() -> new BearerTokenProfileResolver(null, clock));
        assertThatNullPointerException().isThrownBy(() -> new BearerTokenProfileResolver(login, null));
        assertThatNullPointerException().isThrownBy(() -> new BearerTokenProfileResolver(login, 2, null, clock));
        assertThatIllegalArgumentException().isThrownBy(() -> new BearerTokenProfileResolver(login, 0, minute, clock));
        assertThatIllegalArgumentException().isThrownBy(() -> new BearerTokenProfileResolver(login, 1,
                Duration.ZERO, clock));
        assertThatIllegalArgumentException().isThrownBy(() -> new BearerTokenProfileResolver(login, 1,
                Duration.ofSeconds(-1), clock));
        assertThat(BearerTokenProfileResolver.DEFAULT_CAPACITY).isPositive();
    }

    @Test
    void aMissIsSignedInAndARepeatedIdentityIsServedFromTheMemory() {
        when(login.signInWithBearerToken(A)).thenReturn(signedIn(PROFILE_A));
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login, clock);

        assertThat(resolver.resolve(A)).contains(signedIn(PROFILE_A));
        assertThat(resolver.resolve(A)).contains(signedIn(PROFILE_A));

        verify(login, times(1)).signInWithBearerToken(A);
        verify(login, never()).signIn(any());
    }

    @Test
    void aRememberedResultCountsForTheMaximumAgeOnly() {
        when(login.signInWithBearerToken(A)).thenReturn(signedIn(PROFILE_A))
                .thenReturn(new SignedIn(PROFILE_A, Set.of(), false));
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login, clock);

        resolver.resolve(A);
        clock.advance(BearerTokenProfileResolver.DEFAULT_MAX_AGE.minusSeconds(1));
        assertThat(resolver.resolve(A)).map(SignedIn::active).contains(true);
        clock.advance(Duration.ofSeconds(1));
        assertThat(resolver.resolve(A)).as("a lock takes effect").map(SignedIn::active).contains(false);

        verify(login, times(2)).signInWithBearerToken(A);
    }

    @Test
    void theLeastRecentlyUsedIdentityIsForgottenAtCapacity() {
        when(login.signInWithBearerToken(A)).thenReturn(signedIn(PROFILE_A));
        when(login.signInWithBearerToken(B)).thenReturn(signedIn(PROFILE_B));
        when(login.signInWithBearerToken(C)).thenReturn(signedIn(PROFILE_C));
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login, 2, Duration.ofMinutes(1), clock);

        resolver.resolve(A);
        resolver.resolve(B);
        resolver.resolve(A); // A is the most recently used now
        resolver.resolve(C); // forgets B
        assertThat(resolver.resolve(A)).map(SignedIn::profileId).contains(PROFILE_A);
        assertThat(resolver.resolve(B)).map(SignedIn::profileId).contains(PROFILE_B);

        verify(login, times(1)).signInWithBearerToken(A);
        verify(login, times(2)).signInWithBearerToken(B);
        verify(login, times(1)).signInWithBearerToken(C);
        verifyNoMoreInteractions(login);
    }

    @Test
    void aUserNameOfAnotherIdentityRefusesTheRequestAndIsNotRemembered() {
        UserNameTakenException taken = new UserNameTakenException();
        when(login.signInWithBearerToken(A)).thenThrow(taken);
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login, clock);

        for (int attempt = 0; attempt < 2; attempt++) {
            assertThatThrownBy(() -> resolver.resolve(A))
                    .isInstanceOfSatisfying(OAuth2AuthenticationException.class, refused -> {
                        assertThat(refused.getError().getErrorCode()).isEqualTo("user_name_taken");
                        assertThat(refused).hasCause(taken);
                    });
        }
        verify(login, times(2)).signInWithBearerToken(A);
    }

    @Test
    void anyOtherFailureRunsTheRequestWithoutAProfileAndIsNotRemembered() {
        when(login.signInWithBearerToken(A)).thenThrow(new IllegalStateException("database down"))
                .thenReturn(signedIn(PROFILE_A));
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login, clock);

        assertThat(resolver.resolve(A)).isEmpty();
        assertThat(resolver.resolve(A)).map(SignedIn::profileId).contains(PROFILE_A);
    }
}
