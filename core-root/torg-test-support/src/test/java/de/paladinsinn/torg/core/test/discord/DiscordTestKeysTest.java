/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.discord;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * The synthetic keys of a test Discord application: every pair is new, and a signature belongs to its timestamp and body.
 */
class DiscordTestKeysTest {
    private static final byte[] BODY = "{}".getBytes(StandardCharsets.UTF_8);

    @Test
    void aKeyPairSignsTheTimestampAndTheBody() {
        DiscordTestKeys keys = DiscordTestKeys.generate();

        assertThat(keys.publicKeyHex()).matches("[0-9a-f]{64}").isNotEqualTo(DiscordTestKeys.generate().publicKeyHex());
        assertThat(keys.sign("1", BODY)).matches("[0-9a-f]{128}").isEqualTo(keys.sign("1", BODY))
                .isNotEqualTo(keys.sign("2", BODY)).isNotEqualTo(DiscordTestKeys.generate().sign("1", BODY));
    }

    @Test
    void aMissingAlgorithmIsAnUncheckedFailure() {
        assertThatIllegalStateException().isThrownBy(() -> DiscordTestKeys.unchecked(() -> {
            throw new GeneralSecurityException("no Ed25519");
        })).withCauseInstanceOf(GeneralSecurityException.class);
    }
}
