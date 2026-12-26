/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.domain.SecretDigest;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The keyed digest (ADR-061, ADR-064): HMAC-SHA-256 with a sub-key derived per key id and purpose from the key of the
 * field encryption, never with that key itself; the key id keeps a digest verifiable after a rotation; an unknown key
 * id is refused; without a current key no digest is computed; the candidates of a lookup cover every key. Adapted from
 * the DCIS test {@code HmacApiKeyDigestTest}; the plain SHA-256 hash of the first DCIS version is not supported, so
 * its test is dropped. The keys are synthetic.
 */
class HmacSecretDigestTest {
    private static final String KEY_1 = Base64.getEncoder().encodeToString(bytes(1));
    private static final String KEY_2 = Base64.getEncoder().encodeToString(bytes(2));
    private static final String SECRET = "syn_0000aaaa_secret";
    private static final String CONTEXT = HmacSecretDigest.API_KEY_CONTEXT;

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
    void theDigestUsesASubKeyDerivedFromTheCurrentKeyAndThePurpose() throws Exception {
        HmacSecretDigest digest = new HmacSecretDigest(keys("k1", KEY_1), "k1", CONTEXT);

        SecretDigest.Digest computed = digest.digest(SECRET);

        byte[] subKey = HexFormat.of().parseHex(hmac(bytes(1), CONTEXT));
        assertThat(computed.keyId()).isEqualTo("k1");
        assertThat(computed.toString()).doesNotContain(computed.value());
        assertThat(computed.value()).matches("[0-9a-f]{64}").isEqualTo(hmac(subKey, SECRET))
                .as("never the key of the field encryption itself").isNotEqualTo(hmac(bytes(1), SECRET));
        assertThat(digest.matches(SECRET, "k1", computed.value())).isTrue();
        assertThat(digest.matches("other", "k1", computed.value())).isFalse();
        assertThat(digest.matches(SECRET, "k1", null)).isFalse();
        assertThat(new HmacSecretDigest(keys("k1", KEY_1), "k1", HmacSecretDigest.DISCORD_ID_CONTEXT)
                .digest(SECRET).value()).as("domain separation").isNotEqualTo(computed.value());
    }

    @Test
    void aRotatedKeyKeepsOldDigestsVerifiableAndNewDigestsUseTheCurrentKey() {
        SecretDigest.Digest old = new HmacSecretDigest(keys("k1", KEY_1), "k1", CONTEXT).digest(SECRET);

        HmacSecretDigest rotated = new HmacSecretDigest(keys("k1", KEY_1, "k2", KEY_2), " k2 ", CONTEXT);

        assertThat(rotated.matches(SECRET, "k1", old.value())).isTrue();
        SecretDigest.Digest fresh = rotated.digest(SECRET);
        assertThat(fresh.keyId()).isEqualTo("k2");
        assertThat(rotated.matches(SECRET, "k2", old.value())).isFalse();
        assertThat(rotated.candidates(SECRET)).containsExactly(fresh.value(), old.value());
    }

    @Test
    void aDigestOfAKeyThatIsNoLongerConfiguredIsRefused() {
        SecretDigest.Digest old = new HmacSecretDigest(keys("k1", KEY_1), "k1", CONTEXT).digest(SECRET);

        HmacSecretDigest withoutOld = new HmacSecretDigest(keys("k2", KEY_2), "k2", CONTEXT);

        assertThat(withoutOld.matches(SECRET, "k1", old.value())).isFalse();
        assertThat(withoutOld.matches(SECRET, null, old.value())).isFalse();
    }

    @Test
    void withoutACurrentKeyNoDigestIsComputed() {
        SecretDigest.Digest old = new HmacSecretDigest(keys("k1", KEY_1), "k1", CONTEXT).digest(SECRET);

        for (HmacSecretDigest none : new HmacSecretDigest[]{new HmacSecretDigest(null, null, CONTEXT),
                new HmacSecretDigest(keys("k1", KEY_1), " ", CONTEXT)}) {
            assertThatThrownBy(() -> none.digest(SECRET)).isInstanceOf(IllegalStateException.class)
                    .hasMessageNotContaining(KEY_1);
        }
        HmacSecretDigest olderOnly = new HmacSecretDigest(keys("k1", KEY_1), null, CONTEXT);
        assertThat(olderOnly.matches(SECRET, "k1", old.value())).isTrue();
        assertThat(olderOnly.candidates(SECRET)).containsExactly(old.value());
        assertThat(new HmacSecretDigest(null, null, CONTEXT).candidates(SECRET)).isEmpty();
    }

    @Test
    void malformedKeysContextsAndAMissingCurrentKeyFailLoudlyWithoutTheKey() {
        assertThatThrownBy(() -> new HmacSecretDigest(keys("k1", "not base64!"), "k1", CONTEXT))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("k1")
                .hasMessageNotContaining("not base64!");
        assertThatThrownBy(() -> new HmacSecretDigest(keys("k1", ""), "k1", CONTEXT))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("empty");
        assertThatThrownBy(() -> new HmacSecretDigest(keys("k1", null), "k1", CONTEXT))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new HmacSecretDigest(keys("k1", KEY_1), "k9", CONTEXT))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("k9");
        assertThatThrownBy(() -> HmacSecretDigest.mac("NO-SUCH-MAC", bytes(1), bytes(2)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("NO-SUCH-MAC");
        assertThatIllegalArgumentException().isThrownBy(() -> new HmacSecretDigest(keys(), null, null));
        assertThatIllegalArgumentException().isThrownBy(() -> new HmacSecretDigest(keys(), null, "Bad Context"));
    }

    @Test
    void theConstantTimeComparisonRefusesAMissingStoredDigest() {
        assertThat(SecretDigest.equalInConstantTime("ab", null)).isFalse();
        assertThat(SecretDigest.equalInConstantTime("ab", "ab")).isTrue();
    }
}
