/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import de.paladinsinn.torg.core.security.application.service.HmacSecretDigest;
import de.paladinsinn.torg.core.security.domain.SecretDigest;
import de.paladinsinn.torg.dcis.api.configuration.DcisConfigurationFiles;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The API keys of the DCIS keep working after the switch to torg-security (ADR-061, ADR-064): the DCIS configures the
 * digest context {@code dcis-api-key-digest-v1}, so the digest of torg-security is exactly the digest that the DCIS
 * computed before, {@code HMAC-SHA-256(HMAC-SHA-256(<key>, "dcis-api-key-digest-v1"), <secret>)}, and the copied
 * digests match. Keys of the first version (plain SHA-256 without key id) are refused. The keys are synthetic.
 */
class DcisApiKeyDigestTest {
    private static final String CONTEXT_PROPERTY = "torg.security.api-keys.digest-context";
    private static final String SECRET = "dcis_0a1b2c3d_" + "A".repeat(43);

    private static byte[] bytes(final int seed) {
        byte[] result = new byte[32];
        for (int i = 0; i < result.length; i++) {
            result[i] = (byte) (seed * 31 + i);
        }
        return result;
    }

    private static String hmac(final byte[] key, final String text) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static SecretDigest dcisDigest() {
        String context = DcisConfigurationFiles.binder("application.yaml").bind(CONTEXT_PROPERTY, String.class)
                .get();
        return new HmacSecretDigest(Map.of("local", Base64.getEncoder().encodeToString(bytes(1))), "local", context);
    }

    @Test
    void theDcisKeepsTheDigestContextOfItsKeys() {
        assertThat(DcisConfigurationFiles.binder("application.yaml").bind(CONTEXT_PROPERTY, String.class).get())
                .isEqualTo("dcis-api-key-digest-v1");
        assertThat(DcisConfigurationFiles.binder("application.yaml").bind("torg.security.api-keys.prefix",
                String.class).get()).isEqualTo("dcis_");
    }

    @Test
    void aDigestThatTheDcisComputedBeforeTheSwitchStillMatches() throws Exception {
        byte[] subKey = HexFormat.of().parseHex(hmac(bytes(1), "dcis-api-key-digest-v1"));
        String before = hmac(subKey, SECRET);
        SecretDigest digest = dcisDigest();

        assertThat(digest.matches(SECRET, "local", before)).isTrue();
        assertThat(digest.digest(SECRET).value()).isEqualTo(before)
                .as("never the key of the field encryption itself").isNotEqualTo(hmac(bytes(1), SECRET));
        assertThat(digest.matches(SECRET, "local", hmac(HexFormat.of().parseHex(
                hmac(bytes(1), HmacSecretDigest.API_KEY_CONTEXT)), SECRET)))
                .as("the default context of torg-security computes other digests").isFalse();
    }

    @Test
    void aPlainHashOfTheFirstVersionIsRefused() throws Exception {
        String sha256 = HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(SECRET.getBytes(StandardCharsets.UTF_8)));

        assertThat(dcisDigest().matches(SECRET, null, sha256)).isFalse();
    }
}
