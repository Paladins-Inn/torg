/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.security;

import de.paladinsinn.torg.dcis.application.port.in.LoginIdentity;
import de.paladinsinn.torg.dcis.application.port.in.SignedIn;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileLogin;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The login hands the time zone of the browser to the use case, which creates a new profile in it (ADR-044). All
 * identities are synthetic.
 */
@ExtendWith(MockitoExtension.class)
class UserProfileSyncTimeZoneTest {
    private static final String ISSUER = "https://sso.example.invalid/realms/syn";

    @Mock
    private UserProfileLogin login;

    private static OidcUserAuthority authority() {
        return new OidcUserAuthority(new OidcIdToken("token", Instant.parse("2026-12-24T10:00:00Z"),
                Instant.parse("2026-12-24T11:00:00Z"), Map.of("iss", ISSUER, "sub", "sub-syn",
                "preferred_username", "syn-user")));
    }

    private LoginIdentity signedIn() {
        ArgumentCaptor<LoginIdentity> identity = ArgumentCaptor.forClass(LoginIdentity.class);
        verify(login).signIn(identity.capture());
        return identity.getValue();
    }

    @Test
    void theZoneOfTheBrowserGoesWithTheLogin() {
        when(login.signIn(any())).thenReturn(new SignedIn(UUID.randomUUID(), Set.of(UserRole.HANDLER)));

        new UserProfileSyncAuthoritiesMapper(new KeycloakGroupAuthoritiesMapper(), login, "preferred_username",
                () -> Optional.of("Europe/Berlin")).mapAuthorities(List.of(authority()));

        assertThat(signedIn().timeZone()).isEqualTo("Europe/Berlin");
    }

    @Test
    void withoutZoneOfTheBrowserTheZoneIsUnknown() {
        when(login.signIn(any())).thenReturn(new SignedIn(UUID.randomUUID(), Set.of(UserRole.HANDLER)));

        new UserProfileSyncAuthoritiesMapper(new KeycloakGroupAuthoritiesMapper(), login, "preferred_username",
                Optional::empty).mapAuthorities(List.of(authority()));

        assertThat(signedIn().timeZone()).isNull();
    }

    @Test
    void theSourceOfTheZoneIsRequired() {
        assertThatNullPointerException().isThrownBy(() -> new UserProfileSyncAuthoritiesMapper(
                new KeycloakGroupAuthoritiesMapper(), login, "preferred_username", null));
    }
}
