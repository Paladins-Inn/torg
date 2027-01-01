/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.drivethru.token;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reading the access token expiry from the JWT {@code exp} claim (ADR-023, early renewal before library loads).
 */
class DrivethruTokenExpiryTest {

    private static final long EXPIRY = 1_765_620_000L;

    @Test
    void readsTheExpClaimOfAJwtAccessToken() {
        assertThat(token(jwt("{\"sub\":\"x\",\"exp\": " + EXPIRY + "}")).accessTokenExpiry())
                .contains(Instant.ofEpochSecond(EXPIRY));
    }

    @Test
    void hasNoExpiryWithoutAccessToken() {
        assertThat(new DrivethruToken().accessTokenExpiry()).isEmpty();
    }

    @Test
    void hasNoExpiryWhenTheJwtCarriesNoNumericExpClaim() {
        assertThat(token(jwt("{\"sub\":\"x\",\"exp\":\"soon\"}")).accessTokenExpiry()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"opaque-token", "two.parts", "a.%%%.c", "a.b.c.d"})
    void hasNoExpiryForTokensThatAreNoDecodableJwt(final String accessToken) {
        assertThat(token(accessToken).accessTokenExpiry()).isEmpty();
    }

    @Test
    void returnsTheBareAccessTokenForTheAuthorizationHeader() {
        assertThat(token("bare-jwt").getBearerToken()).isEqualTo("bare-jwt");
    }

    private static DrivethruToken token(final String accessToken) {
        DrivethruToken token = new DrivethruToken();
        token.setAccessToken(accessToken);
        return token;
    }

    private static String jwt(final String payload) {
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        return encoder.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "."
                + encoder.encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + ".signature";
    }
}
