/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.drivethru.token;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DrivethruToken#isRefreshTokenExpiredAt(Instant)}.
 */
class DrivethruTokenCoverageTest {

    private static final long EXPIRY_EPOCH_SECONDS = 4_102_444_800L;

    @Test
    void neverExpiresWithoutRefreshTokenTtl() {
        assertThat(new DrivethruToken().isRefreshTokenExpiredAt(Instant.MAX)).isFalse();
    }

    @Test
    void expiresAtAndAfterTheRefreshTokenTtl() {
        DrivethruToken token = new DrivethruToken();
        token.setRefreshTokenTTL(EXPIRY_EPOCH_SECONDS);

        assertThat(token.isRefreshTokenExpiredAt(Instant.ofEpochSecond(EXPIRY_EPOCH_SECONDS - 1))).isFalse();
        assertThat(token.isRefreshTokenExpiredAt(Instant.ofEpochSecond(EXPIRY_EPOCH_SECONDS))).isTrue();
        assertThat(token.isRefreshTokenExpiredAt(Instant.ofEpochSecond(EXPIRY_EPOCH_SECONDS + 1))).isTrue();
    }

    @Test
    void generatesDistinctSubjectsForNewTokens() {
        assertThat(new DrivethruToken().getSubject()).isNotBlank().isNotEqualTo(new DrivethruToken().getSubject());
    }
}
