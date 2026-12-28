/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.TestcontainersConfiguration;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Arrays;
import java.util.HexFormat;

/**
 * The Spring test context with the Discord adapter enabled. Every test that needs this adapter extends this class, so
 * that all of them share one cached context and one PostgreSQL container: the properties, the mocked
 * {@link DiscordMessagingPort}, and the dynamic public key are declared here, in one place.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "torg.codex.discord.enabled=true",
        "torg.codex.discord.application-id=app-it",
        "torg.codex.discord.bot-token=bot-token-it",
        "torg.codex.discord.register-commands=true",
        "torg.codex.discord.public-base-url=https://codex.example"})
public abstract class DiscordEnabledTestSupport {

    /** The Ed25519 key pair of the test Discord application; requests are signed with its private key. */
    protected static final KeyPair DISCORD_KEYS = generateKeys();

    /** The outbound Discord API; the tests verify the calls instead of sending them. */
    @MockitoBean
    protected DiscordMessagingPort messaging;

    @DynamicPropertySource
    static void discordPublicKey(final DynamicPropertyRegistry registry) {
        registry.add("torg.codex.discord.public-key", () -> rawPublicKeyHex(DISCORD_KEYS));
    }

    private static String rawPublicKeyHex(final KeyPair keys) {
        byte[] encoded = keys.getPublic().getEncoded();
        return HexFormat.of().formatHex(Arrays.copyOfRange(encoded, encoded.length - 32, encoded.length));
    }

    /** A new Ed25519 key pair, for example for a forged signature. */
    protected static KeyPair generateKeys() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
