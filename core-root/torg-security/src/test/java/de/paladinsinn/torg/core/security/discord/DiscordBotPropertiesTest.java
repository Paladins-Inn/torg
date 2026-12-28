/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The defaults of the common configuration of a Discord bot (ADR-038).
 */
class DiscordBotPropertiesTest {
    @Test
    void theDefaultsAreTheDocumentedOnes() {
        DiscordBotProperties properties = new DiscordBotProperties();

        assertThat(properties.isEnabled()).isFalse();
        assertThat(properties.getApplicationId()).isEmpty();
        assertThat(properties.getPublicKey()).isEmpty();
        assertThat(properties.getBotToken()).isEmpty();
        assertThat(properties.isRegisterCommands()).isTrue();
        assertThat(properties.getApiBaseUrl()).isEqualTo("https://discord.com/api/v10");
        assertThat(properties.getMaxTimestampAge()).isEqualTo(Duration.ofMinutes(5));
        assertThat(properties.getCommandsPerMinute()).isEqualTo(10);
        assertThat(properties.getMaxBodyBytes()).isEqualTo(64 * 1024);
    }

    @Test
    void theTextFormOfThePropertiesHoldsNoSecret() {
        DiscordBotProperties properties = new DiscordBotProperties();
        properties.setBotToken("bot-secret");

        assertThat(properties).asString().doesNotContain("bot-secret");
    }
}
