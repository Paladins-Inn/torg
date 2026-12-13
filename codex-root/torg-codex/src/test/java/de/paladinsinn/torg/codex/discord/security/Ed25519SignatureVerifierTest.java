/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves that only authentic, fresh Discord interactions are accepted (SE06).
 */
class Ed25519SignatureVerifierTest {

    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");
    private static final byte[] BODY = "{\"type\":1}".getBytes(StandardCharsets.UTF_8);

    private KeyPair discordKeys;
    private Ed25519SignatureVerifier verifier;

    @BeforeEach
    void setUp() throws GeneralSecurityException {
        discordKeys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        verifier = new Ed25519SignatureVerifier(rawPublicKeyHex(discordKeys), Duration.ofMinutes(5),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void acceptsCorrectlySignedFreshRequest() throws GeneralSecurityException {
        String timestamp = Long.toString(NOW.getEpochSecond());

        assertThat(verifier.verify(sign(timestamp, BODY), timestamp, BODY)).isTrue();
    }

    @Test
    void rejectsTamperedBody() throws GeneralSecurityException {
        String timestamp = Long.toString(NOW.getEpochSecond());
        String signature = sign(timestamp, BODY);

        assertThat(verifier.verify(signature, timestamp, "{\"type\":2}".getBytes(StandardCharsets.UTF_8))).isFalse();
    }

    @Test
    void rejectsSignatureOfAnotherKey() throws GeneralSecurityException {
        String timestamp = Long.toString(NOW.getEpochSecond());
        KeyPair attacker = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();

        assertThat(verifier.verify(sign(attacker, timestamp, BODY), timestamp, BODY)).isFalse();
    }

    @Test
    void rejectsMissingOrMalformedInput() throws GeneralSecurityException {
        String timestamp = Long.toString(NOW.getEpochSecond());
        String signature = sign(timestamp, BODY);

        assertThat(verifier.verify(null, timestamp, BODY)).isFalse();
        assertThat(verifier.verify(signature, null, BODY)).isFalse();
        assertThat(verifier.verify(signature, timestamp, null)).isFalse();
        assertThat(verifier.verify("not-hex", timestamp, BODY)).isFalse();
        assertThat(verifier.verify("abcd", timestamp, BODY)).isFalse();
        assertThat(verifier.verify(signature, "yesterday", BODY)).isFalse();
    }

    @Test
    void rejectsReplayedAndFutureTimestamps() throws GeneralSecurityException {
        String old = Long.toString(NOW.minus(Duration.ofMinutes(6)).getEpochSecond());
        String future = Long.toString(NOW.plus(Duration.ofMinutes(6)).getEpochSecond());
        String edge = Long.toString(NOW.minus(Duration.ofMinutes(5)).getEpochSecond());

        assertThat(verifier.verify(sign(old, BODY), old, BODY)).isFalse();
        assertThat(verifier.verify(sign(future, BODY), future, BODY)).isFalse();
        assertThat(verifier.verify(sign(edge, BODY), edge, BODY)).isTrue();
    }

    @Test
    void rejectsInvalidPublicKeys() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        Duration age = Duration.ofMinutes(5);

        assertThatThrownBy(() -> new Ed25519SignatureVerifier("abcd", age, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Ed25519SignatureVerifier(null, age, clock))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Ed25519SignatureVerifier("zz", age, clock))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void turnsCheckedSecurityFailuresIntoIllegalArgument() {
        assertThatThrownBy(() -> Ed25519SignatureVerifier.securityCall(() -> {
            throw new GeneralSecurityException("jca failure");
        }, "wrapped")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("wrapped")
                .hasCauseInstanceOf(GeneralSecurityException.class);
        assertThat(Ed25519SignatureVerifier.securityCall(() -> "ok", "unused")).isEqualTo("ok");
    }

    private String sign(final String timestamp, final byte[] body) throws GeneralSecurityException {
        return sign(discordKeys, timestamp, body);
    }

    private static String sign(final KeyPair keys, final String timestamp, final byte[] body)
            throws GeneralSecurityException {
        Signature signature = Signature.getInstance("Ed25519");
        signature.initSign(keys.getPrivate());
        signature.update(timestamp.getBytes(StandardCharsets.UTF_8));
        signature.update(body);
        return HexFormat.of().formatHex(signature.sign());
    }

    /** Extracts the raw 32 byte key (the last bytes of the X.509 encoding), as Discord shows it. */
    static String rawPublicKeyHex(final KeyPair keys) {
        byte[] encoded = keys.getPublic().getEncoded();
        return HexFormat.of().formatHex(Arrays.copyOfRange(encoded, encoded.length - 32, encoded.length));
    }
}
