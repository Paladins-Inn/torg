/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.DriveThruRPGService;
import de.paladinsinn.drivethru.token.NoValidTokenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import java.util.Optional;
import java.util.UUID;

import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The DriveThruRPG key of a user profile starts the background run for the profile, so a failure of the run reaches the
 * user by the preferred notification channel of the profile (ADR-055).
 */
class ApiKeySessionAuthenticationProfileRunTest {
    private static final String API_KEY = "syn-api-key";
    private static final ApiKeyFingerprint FINGERPRINT = ApiKeyFingerprint.of(API_KEY);
    private static final UUID PROFILE = UUID.randomUUID();

    private final DriveThruRPGService driveThru = mock(DriveThruRPGService.class);
    private final DriveThruLibrarySynchronizer synchronizer = mock(DriveThruLibrarySynchronizer.class);
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private MockHttpServletRequest request;
    private ApiKeySessionAuthentication subject;

    @BeforeEach
    void setUp() {
        subject = new ApiKeySessionAuthentication(mock(AuthenticationManager.class),
                new HttpSessionCsrfTokenRepository(), new GenerationAwareSecurityContextRepository());
        subject.setDriveThruRPGService(driveThru);
        subject.setSynchronizer(synchronizer);
        MockHttpSession session = new MockHttpSession();
        request = new MockHttpServletRequest();
        request.setSession(session);
    }

    @Test
    void theRunOfTheStoredKeyCarriesTheProfile() throws NoValidTokenException {
        when(driveThru.getToken(API_KEY)).thenReturn(token(null));
        when(synchronizer.resolveCachedLibrary(FINGERPRINT)).thenReturn(Optional.empty());
        Authentication signIn = new TestingAuthenticationToken("sso-user", null, "SSO");

        subject.authenticateStoredKey(API_KEY, "syn-channel", signIn, TestReaderAuthentication::new, request,
                response, PROFILE);

        verify(synchronizer).startRun(any(), eq("syn-channel"), eq(FINGERPRINT), any(), eq(PROFILE));
        verify(synchronizer, never()).startRun(any(), any(), any(), any());
    }
}
