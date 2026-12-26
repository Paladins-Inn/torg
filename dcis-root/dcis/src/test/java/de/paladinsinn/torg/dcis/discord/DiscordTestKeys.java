/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Arrays;
import java.util.HexFormat;

/**
 * A generated Ed25519 key pair of a test Discord application, with the signature of a request as Discord makes it.
 */
final class DiscordTestKeys {
    private final KeyPair pair;

    private DiscordTestKeys(final KeyPair pair) {
        this.pair = pair;
    }

    /**
     * @return a new key pair.
     */
    static DiscordTestKeys generate() {
        try {
            return new DiscordTestKeys(KeyPairGenerator.getInstance("Ed25519").generateKeyPair());
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /**
     * @return the raw public key as hex, as the Discord developer portal shows it.
     */
    String publicKeyHex() {
        byte[] encoded = pair.getPublic().getEncoded();
        return HexFormat.of().formatHex(Arrays.copyOfRange(encoded, encoded.length - 32, encoded.length));
    }

    /**
     * @param timestamp the timestamp header.
     * @param body      the request body.
     * @return the hex signature of timestamp and body.
     */
    String sign(final String timestamp, final byte[] body) {
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initSign(pair.getPrivate());
            signature.update(timestamp.getBytes(StandardCharsets.UTF_8));
            signature.update(body);
            return HexFormat.of().formatHex(signature.sign());
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
