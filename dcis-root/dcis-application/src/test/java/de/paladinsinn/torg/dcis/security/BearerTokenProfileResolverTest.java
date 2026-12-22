/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.SignedIn;
import de.paladinsinn.torg.dcis.application.port.in.UserNameTakenException;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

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
 * The profile of a bearer token of the REST API, created just in time and remembered by the identity (ADR-056). All
 * identities are synthetic.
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

    @Mock
    private UserProfileLogin login;

    private static LoginIdentity identity(final String name) {
        return new LoginIdentity(ISSUER, "sub-" + name, "syn-" + name, null, null, Set.of("HANDLER"));
    }

    private static SignedIn signedIn(final UUID profile) {
        return new SignedIn(profile, Set.of());
    }

    @Test
    void theLoginIsRequiredAndTheCapacityIsAtLeastOne() {
        assertThatNullPointerException().isThrownBy(() -> new BearerTokenProfileResolver(null));
        assertThatNullPointerException().isThrownBy(() -> new BearerTokenProfileResolver(null, 2));
        assertThatIllegalArgumentException().isThrownBy(() -> new BearerTokenProfileResolver(login, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> new BearerTokenProfileResolver(login, -1));
        assertThat(BearerTokenProfileResolver.DEFAULT_CAPACITY).isPositive();
    }

    @Test
    void aMissIsSignedInAndARepeatedIdentityIsServedFromTheMemory() {
        when(login.signInWithBearerToken(A)).thenReturn(signedIn(PROFILE_A));
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login);

        assertThat(resolver.resolve(A)).contains(PROFILE_A);
        assertThat(resolver.resolve(A)).contains(PROFILE_A);

        verify(login, times(1)).signInWithBearerToken(A);
        verify(login, never()).signIn(any());
    }

    @Test
    void theLeastRecentlyUsedIdentityIsForgottenAtCapacity() {
        when(login.signInWithBearerToken(A)).thenReturn(signedIn(PROFILE_A));
        when(login.signInWithBearerToken(B)).thenReturn(signedIn(PROFILE_B));
        when(login.signInWithBearerToken(C)).thenReturn(signedIn(PROFILE_C));
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login, 2);

        resolver.resolve(A);
        resolver.resolve(B);
        resolver.resolve(A); // A is the most recently used now
        resolver.resolve(C); // forgets B
        assertThat(resolver.resolve(A)).contains(PROFILE_A);
        assertThat(resolver.resolve(B)).contains(PROFILE_B);

        verify(login, times(1)).signInWithBearerToken(A);
        verify(login, times(2)).signInWithBearerToken(B);
        verify(login, times(1)).signInWithBearerToken(C);
        verifyNoMoreInteractions(login);
    }

    @Test
    void aUserNameOfAnotherIdentityRefusesTheRequestAndIsNotRemembered() {
        UserNameTakenException taken = new UserNameTakenException();
        when(login.signInWithBearerToken(A)).thenThrow(taken);
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login);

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
        BearerTokenProfileResolver resolver = new BearerTokenProfileResolver(login);

        assertThat(resolver.resolve(A)).isEmpty();
        assertThat(resolver.resolve(A)).contains(PROFILE_A);
    }
}
