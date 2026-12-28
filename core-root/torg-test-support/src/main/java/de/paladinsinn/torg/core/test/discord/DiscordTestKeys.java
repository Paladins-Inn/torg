/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.test.discord;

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
public final class DiscordTestKeys {
    private static final int RAW_KEY_LENGTH = 32;

    private final KeyPair pair;

    private DiscordTestKeys(final KeyPair pair) {
        this.pair = pair;
    }

    /**
     * @return a new key pair.
     */
    public static DiscordTestKeys generate() {
        return unchecked(() -> new DiscordTestKeys(KeyPairGenerator.getInstance("Ed25519").generateKeyPair()));
    }

    /**
     * @return the raw public key as hex, as the Discord developer portal shows it.
     */
    public String publicKeyHex() {
        byte[] encoded = pair.getPublic().getEncoded();
        return HexFormat.of().formatHex(Arrays.copyOfRange(encoded, encoded.length - RAW_KEY_LENGTH, encoded.length));
    }

    /**
     * @param timestamp the timestamp header.
     * @param body      the request body.
     * @return the hex signature of timestamp and body.
     */
    public String sign(final String timestamp, final byte[] body) {
        return unchecked(() -> {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initSign(pair.getPrivate());
            signature.update(timestamp.getBytes(StandardCharsets.UTF_8));
            signature.update(body);
            return HexFormat.of().formatHex(signature.sign());
        });
    }

    /** Every JDK has Ed25519, so a test needs no checked exception. */
    static <T> T unchecked(final SecurityCall<T> call) {
        try {
            return call.call();
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /**
     * A call of the JDK that may fail with a checked exception.
     *
     * @param <T> the type of the result.
     */
    @FunctionalInterface
    interface SecurityCall<T> {
        T call() throws GeneralSecurityException;
    }
}
