/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import de.paladinsinn.torg.core.test.discord.DiscordTestKeys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * The verification of the Ed25519 signatures of Discord (ADR-038): only a fresh request that the private key signed is
 * authentic; every malformed input is a rejection, never an exception.
 */
class Ed25519SignatureVerifierTest {
    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final byte[] BODY = "{\"type\":1}".getBytes(StandardCharsets.UTF_8);

    private final DiscordTestKeys keys = DiscordTestKeys.generate();
    private final Ed25519SignatureVerifier verifier = new Ed25519SignatureVerifier(keys.publicKeyHex(),
            Duration.ofMinutes(5), Clock.fixed(NOW, ZoneOffset.UTC));
    private final String timestamp = Long.toString(NOW.getEpochSecond());

    @Test
    void acceptsAFreshRequestSignedWithThePrivateKey() {
        assertThat(verifier.verify(keys.sign(timestamp, BODY), timestamp, BODY)).isTrue();
    }

    @Test
    void rejectsAWrongBodyTimestampOrKey() {
        String signature = keys.sign(timestamp, BODY);

        assertThat(verifier.verify(signature, timestamp, "{\"type\":2}".getBytes(StandardCharsets.UTF_8))).isFalse();
        assertThat(verifier.verify(signature, Long.toString(NOW.getEpochSecond() + 1), BODY)).isFalse();
        assertThat(verifier.verify(DiscordTestKeys.generate().sign(timestamp, BODY), timestamp, BODY)).isFalse();
    }

    @Test
    void rejectsMissingParts() {
        String signature = keys.sign(timestamp, BODY);

        assertThat(verifier.verify(null, timestamp, BODY)).isFalse();
        assertThat(verifier.verify(signature, null, BODY)).isFalse();
        assertThat(verifier.verify(signature, timestamp, null)).isFalse();
    }

    @Test
    void rejectsMalformedSignatures() {
        assertThat(verifier.verify("not hex", timestamp, BODY)).isFalse();
        assertThat(verifier.verify("abcd", timestamp, BODY)).isFalse();
        assertThat(verifier.verify("", timestamp, BODY)).isFalse();
    }

    @Test
    void rejectsAStaleOrFutureOrMalformedTimestamp() {
        String old = Long.toString(NOW.minus(Duration.ofMinutes(6)).getEpochSecond());
        String future = Long.toString(NOW.plus(Duration.ofMinutes(6)).getEpochSecond());
        String edge = Long.toString(NOW.minus(Duration.ofMinutes(5)).getEpochSecond());

        assertThat(verifier.verify(keys.sign(old, BODY), old, BODY)).as("replay").isFalse();
        assertThat(verifier.verify(keys.sign(future, BODY), future, BODY)).isFalse();
        assertThat(verifier.verify(keys.sign(edge, BODY), edge, BODY)).as("still fresh").isTrue();
        assertThat(verifier.verify(keys.sign("yesterday", BODY), "yesterday", BODY)).isFalse();
    }

    @Test
    void rejectsATimestampBeyondEveryDate() {
        for (String timestamp : new String[] {Long.toString(Long.MAX_VALUE), Long.toString(Long.MIN_VALUE)}) {
            assertThat(verifier.verify(keys.sign(timestamp, BODY), timestamp, BODY)).as(timestamp).isFalse();
        }
    }

    @Test
    void refusesAPublicKeyThatIsNoEd25519Key() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        Duration age = Duration.ofMinutes(5);

        assertThatIllegalArgumentException().isThrownBy(() -> new Ed25519SignatureVerifier(null, age, clock))
                .withMessageContaining("32 bytes");
        assertThatIllegalArgumentException().isThrownBy(() -> new Ed25519SignatureVerifier("", age, clock))
                .withMessageContaining("32 bytes");
        assertThatIllegalArgumentException().isThrownBy(() -> new Ed25519SignatureVerifier("abcd", age, clock))
                .withMessageContaining("32 bytes");
        assertThatIllegalArgumentException().isThrownBy(() -> new Ed25519SignatureVerifier("zz", age, clock));
    }

    @Test
    void refusesAKeyWhenTheJdkHasNoEd25519Support() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        assertThatIllegalArgumentException().isThrownBy(() -> new Ed25519SignatureVerifier(keys.publicKeyHex(),
                        Duration.ofMinutes(5), clock, () -> {
                    throw new NoSuchAlgorithmException("no Ed25519");
                }))
                .withMessageContaining("not a valid Ed25519 key").withCauseInstanceOf(NoSuchAlgorithmException.class);
    }

    @Test
    void trimsTheConfiguredPublicKey() {
        Ed25519SignatureVerifier padded = new Ed25519SignatureVerifier(" " + keys.publicKeyHex() + "\n",
                Duration.ofMinutes(5), Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(padded.verify(keys.sign(timestamp, BODY), timestamp, BODY)).isTrue();
    }
}
