/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.dcis.domain.model.ApiKeyDigest;
import de.paladinsinn.torg.dcis.domain.model.ApiKeySecret;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The keyed digest of the API keys (ADR-061, ADR-009): HMAC-SHA-256 with a sub-key derived per key id from the key of
 * the field encryption, never with that key itself; the key id of a digest keeps it verifiable after a rotation; an
 * unknown key id is refused; a plain SHA-256 hash of the first version is still accepted; without a current key no
 * digest is computed. The keys are synthetic.
 */
class HmacApiKeyDigestTest {
    private static final String KEY_1 = Base64.getEncoder().encodeToString(bytes(1));
    private static final String KEY_2 = Base64.getEncoder().encodeToString(bytes(2));

    private static byte[] bytes(final int seed) {
        byte[] result = new byte[32];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) (seed * 31 + i);
        }
        return result;
    }

    private static Map<String, String> keys(final String... idsAndKeys) {
        Map<String, String> result = new LinkedHashMap<>();
        for (int i = 0; i < idsAndKeys.length; i += 2) {
            result.put(idsAndKeys[i], idsAndKeys[i + 1]);
        }
        return result;
    }

    private static String hmac(final byte[] key, final String text) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void theDigestUsesASubKeyDerivedFromTheCurrentKey() throws Exception {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        HmacApiKeyDigest digest = new HmacApiKeyDigest(keys("k1", KEY_1), "k1");

        ApiKeyDigest.Digest computed = digest.digest(secret);

        byte[] subKey = HexFormat.of().parseHex(hmac(bytes(1), "dcis-api-key-digest-v1"));
        assertThat(computed.keyId()).isEqualTo("k1");
        assertThat(computed.value()).hasSize(64).matches("[0-9a-f]{64}")
                .isEqualTo(hmac(subKey, secret.value()))
                .as("never the key of the field encryption itself").isNotEqualTo(hmac(bytes(1), secret.value()))
                .isNotEqualTo(secret.hash());
        assertThat(digest.matches(secret, "k1", computed.value())).isTrue();
        assertThat(digest.matches(ApiKeySecret.generate(new SecureRandom()), "k1", computed.value())).isFalse();
        assertThat(digest.matches(secret, "k1", null)).isFalse();
    }

    @Test
    void aRotatedKeyKeepsOldDigestsVerifiableAndNewDigestsUseTheCurrentKey() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKeyDigest.Digest old = new HmacApiKeyDigest(keys("k1", KEY_1), "k1").digest(secret);

        HmacApiKeyDigest rotated = new HmacApiKeyDigest(keys("k1", KEY_1, "k2", KEY_2), "k2");

        assertThat(rotated.matches(secret, "k1", old.value())).isTrue();
        ApiKeyDigest.Digest fresh = rotated.digest(secret);
        assertThat(fresh.keyId()).isEqualTo("k2");
        assertThat(fresh.value()).isNotEqualTo(old.value());
        assertThat(rotated.matches(secret, "k2", fresh.value())).isTrue();
        // The stored key id decides: the digest of one key never matches under the other.
        assertThat(rotated.matches(secret, "k2", old.value())).isFalse();
    }

    @Test
    void aDigestOfAKeyThatIsNoLongerConfiguredIsRefused() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKeyDigest.Digest old = new HmacApiKeyDigest(keys("k1", KEY_1), "k1").digest(secret);

        HmacApiKeyDigest withoutOld = new HmacApiKeyDigest(keys("k2", KEY_2), "k2");

        assertThat(withoutOld.matches(secret, "k1", old.value())).isFalse();
    }

    @Test
    void aPlainHashOfTheFirstVersionIsStillAccepted() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        HmacApiKeyDigest digest = new HmacApiKeyDigest(keys("k1", KEY_1), "k1");

        assertThat(digest.matches(secret, null, secret.hash())).isTrue();
        assertThat(digest.matches(secret, null, ApiKeySecret.generate(new SecureRandom()).hash())).isFalse();
    }

    @Test
    void withoutACurrentKeyNoDigestIsComputed() {
        ApiKeySecret secret = ApiKeySecret.generate(new SecureRandom());
        ApiKeyDigest.Digest old = new HmacApiKeyDigest(keys("k1", KEY_1), "k1").digest(secret);

        for (HmacApiKeyDigest none : new HmacApiKeyDigest[]{new HmacApiKeyDigest(null, null),
                new HmacApiKeyDigest(keys("k1", KEY_1), " ")}) {
            assertThatThrownBy(() -> none.digest(secret)).isInstanceOf(IllegalStateException.class)
                    .hasMessageNotContaining(KEY_1);
        }
        // A configured older key still verifies its digests.
        assertThat(new HmacApiKeyDigest(keys("k1", KEY_1), null).matches(secret, "k1", old.value())).isTrue();
    }

    @Test
    void malformedKeysAndAMissingCurrentKeyFailLoudlyWithoutTheKey() {
        assertThatThrownBy(() -> new HmacApiKeyDigest(keys("k1", "not base64!"), "k1"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("k1")
                .hasMessageNotContaining("not base64!");
        assertThatThrownBy(() -> new HmacApiKeyDigest(keys("k1", ""), "k1"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("empty");
        assertThatThrownBy(() -> new HmacApiKeyDigest(keys("k1", null), "k1"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new HmacApiKeyDigest(keys("k1", KEY_1), "k9"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("k9");
        assertThatThrownBy(() -> HmacApiKeyDigest.mac("NO-SUCH-MAC", bytes(1), bytes(2)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("NO-SUCH-MAC");
    }
}
