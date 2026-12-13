/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.command;

import de.paladinsinn.drivethru.token.DrivethruToken;
import de.paladinsinn.security.ApiKeyAuthenticationToken;
import de.paladinsinn.security.DriveThruUserDetails;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Registration of DriveThruRPG API keys by Discord users (ADR-038, SE07).
 */
@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class DiscordRegistrationServiceTest {

    private static final String API_KEY = "sentinel-api-key-0123456789abcdef";

    @Mock
    private AuthenticationManager authenticationManager;

    private final DiscordSessionRegistry sessions = new DiscordSessionRegistry(Duration.ofHours(12), () -> 0L);

    @Test
    void storesTheAuthenticationWithoutTheKeyAndReportsUnlockedPublications(final CapturedOutput output) {
        DrivethruToken token = new DrivethruToken();
        Authentication authenticated = ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(token, List.of("core-rulebook", "sourcebook-aysle")));
        when(authenticationManager.authenticate(any())).thenReturn(authenticated);

        DiscordRegistrationService.Outcome outcome = new DiscordRegistrationService(authenticationManager, sessions)
                .register("42", "  " + API_KEY + " ");

        assertThat(outcome).isEqualTo(new DiscordRegistrationService.Outcome.Registered(2));
        assertThat(sessions.find("42")).contains(authenticated);
        assertThat(authenticated.getCredentials()).as("the stored authentication carries no key").isNull();
        ArgumentCaptor<Authentication> request = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(request.capture());
        assertThat(request.getValue().getPrincipal()).as("the key is stripped before authentication").isEqualTo(API_KEY);
        assertThat(output.getAll()).doesNotContain(API_KEY);
    }

    @Test
    void countsNoPublicationsForAPrincipalWithoutOwnership() {
        when(authenticationManager.authenticate(any())).thenReturn(new TestingAuthenticationToken("someone", null));

        assertThat(new DiscordRegistrationService(authenticationManager, sessions).register("42", API_KEY))
                .isEqualTo(new DiscordRegistrationService.Outcome.Registered(0));
    }

    @Test
    void reportsRejectedKeysWithoutStoringAnything(final CapturedOutput output) {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("rejected " + API_KEY));

        assertThat(new DiscordRegistrationService(authenticationManager, sessions).register("42", API_KEY))
                .isEqualTo(new DiscordRegistrationService.Outcome.InvalidKey());
        assertThat(sessions.find("42")).isEmpty();
        assertThat(output.getAll()).doesNotContain(API_KEY);
    }

    @Test
    void reportsUnavailableDriveThruRpgWithoutStoringAnything(final CapturedOutput output) {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new AuthenticationServiceException("upstream said " + API_KEY));

        assertThat(new DiscordRegistrationService(authenticationManager, sessions).register("42", API_KEY))
                .isEqualTo(new DiscordRegistrationService.Outcome.Unavailable());
        assertThat(sessions.find("42")).isEmpty();
        assertThat(output.getAll()).doesNotContain(API_KEY);
    }
}
