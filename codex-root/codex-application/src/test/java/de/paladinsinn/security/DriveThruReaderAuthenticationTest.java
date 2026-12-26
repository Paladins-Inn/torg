/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

import java.util.List;

import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DriveThruReaderAuthentication#stored}: only a reader sign-in with reader details and a token
 * counts, whatever its kind (ADR-023, ADR-064).
 */
class DriveThruReaderAuthenticationTest {
    private static final String CONTEXT_KEY = HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY;

    @Test
    void readerSignInsOfEveryKindAreFound() {
        DriveThruUserDetails details = new DriveThruUserDetails(token(null), List.of(CORE));
        for (DriveThruReaderAuthentication reader : List.<DriveThruReaderAuthentication>of(
                ApiKeyAuthenticationToken.authenticated(details), new TestReaderAuthentication(details))) {
            MockHttpSession session = new MockHttpSession();
            session.setAttribute(CONTEXT_KEY, new SecurityContextImpl(reader));

            assertThat(DriveThruReaderAuthentication.stored(session)).containsSame(reader);
        }
    }

    @Test
    void sessionsWithoutAReaderSignInHaveNone() {
        Object[] contexts = {
            null,
            "not-a-context",
            new SecurityContextImpl(new TestingAuthenticationToken("u", null, "ROLE_core-rulebook")),
            new SecurityContextImpl(ApiKeyAuthenticationToken.unauthenticated("raw-key")),
            new SecurityContextImpl(new TestReaderAuthentication(null)),
            new SecurityContextImpl(new TestReaderAuthentication(new DriveThruUserDetails(null, List.of(CORE)))),
        };
        for (Object context : contexts) {
            MockHttpSession session = new MockHttpSession();
            session.setAttribute(CONTEXT_KEY, context);

            assertThat(DriveThruReaderAuthentication.stored(session)).isEmpty();
        }
    }
}
