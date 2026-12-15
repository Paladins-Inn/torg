/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.security;

import de.paladinsinn.drivethru.ApiKeyFingerprint;
import de.paladinsinn.drivethru.resource.DriveThruResource;
import de.paladinsinn.drivethru.token.DrivethruToken;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static de.paladinsinn.security.SecurityTestFixtures.ACCESS_TOKEN;
import static de.paladinsinn.security.SecurityTestFixtures.AYSLE;
import static de.paladinsinn.security.SecurityTestFixtures.CORE;
import static de.paladinsinn.security.SecurityTestFixtures.CUSTOMER_ID;
import static de.paladinsinn.security.SecurityTestFixtures.names;
import static de.paladinsinn.security.SecurityTestFixtures.token;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The HTTP session content of a DriveThruRPG reader survives Java serialization, which a Redis session store
 * (Spring Session, ADR-027) uses, and the stored classes keep a fixed {@code serialVersionUID}, so stored sessions
 * stay readable after a release changes them. Records need none: their {@code serialVersionUID} is not compared.
 */
class SessionSerializationTest {

    @ParameterizedTest
    @ValueSource(classes = {ApiKeyAuthenticationToken.class, DrivethruToken.class, DriveThruResource.class})
    void sessionClassesDeclareAFixedSerialVersionUid(final Class<?> type) {
        assertThat(ObjectStreamClass.lookup(type).getSerialVersionUID()).isEqualTo(1L);
    }

    @Test
    void theSecurityContextOfADriveThruReaderSurvivesSerialization() throws Exception {
        DrivethruToken sessionToken = token(CUSTOMER_ID).sessionCopy();
        sessionToken.setRefreshToken("refresh-jwt");
        SecurityContext context = new SecurityContextImpl(ApiKeyAuthenticationToken.authenticated(
                new DriveThruUserDetails(sessionToken, List.of(CORE, AYSLE))));

        SecurityContext restored = roundTrip(context);

        assertThat(restored.getAuthentication()).isInstanceOf(ApiKeyAuthenticationToken.class);
        assertThat(restored.getAuthentication().isAuthenticated()).isTrue();
        assertThat(names(restored.getAuthentication().getAuthorities()))
                .isEqualTo(names(context.getAuthentication().getAuthorities()));
        DriveThruUserDetails details = (DriveThruUserDetails) restored.getAuthentication().getPrincipal();
        assertThat(details.ownedCodexIds()).containsExactly(CORE, AYSLE);
        assertThat(details.getUsername()).isEqualTo(CUSTOMER_ID);
        assertThat(details.token().getSubject()).isEqualTo(sessionToken.getSubject());
        assertThat(details.token().getAccessToken()).isEqualTo(ACCESS_TOKEN);
        assertThat(details.token().getRefreshToken()).isEqualTo("refresh-jwt");
        assertThat(details.token().getApplicationKey()).isNull();
    }

    @Test
    void theSessionAttributesOfTheLibrarySyncSurviveSerialization() throws Exception {
        ApiKeyFingerprint fingerprint = ApiKeyFingerprint.of("application-key");
        DriveThruSessionSyncState state = DriveThruSessionSyncState.running(UUID.randomUUID(), Instant.now());

        assertThat(roundTrip(fingerprint)).isEqualTo(fingerprint);
        assertThat(roundTrip(state)).isEqualTo(state);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Serializable> T roundTrip(final T value) throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return (T) in.readObject();
        }
    }
}
