/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.discord;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordPropertiesTest {

    @Test
    void defaults() {
        DiscordProperties p = new DiscordProperties();

        assertThat(p.isEnabled()).isFalse();
        assertThat(p.getApplicationId()).isEmpty();
        assertThat(p.getPublicKey()).isEmpty();
        assertThat(p.getBotToken()).isEmpty();
        assertThat(p.getApiBaseUrl()).isEqualTo("https://discord.com/api/v10");
        assertThat(p.getPublicBaseUrl()).isEmpty();
        assertThat(p.getHelpUrl()).isEmpty();
        assertThat(p.isPublicChannelCards()).isTrue();
        assertThat(p.getSessionTtl()).isEqualTo(Duration.ofHours(12));
        assertThat(p.getCommandsPerMinute()).isEqualTo(10);
        assertThat(p.getMaxTimestampAge()).isEqualTo(Duration.ofMinutes(5));
        assertThat(p.isRegisterCommands()).isTrue();
        assertThat(p.getWorkerThreads()).isEqualTo(4);
        assertThat(p.getWorkerQueueCapacity()).isEqualTo(100);
    }

    @Test
    void settersChangeValues() {
        DiscordProperties p = new DiscordProperties();
        p.setEnabled(true);
        p.setApplicationId("app");
        p.setPublicKey("key");
        p.setBotToken("bot");
        p.setApiBaseUrl("http://localhost");
        p.setPublicBaseUrl("https://codex");
        p.setHelpUrl("https://help");
        p.setPublicChannelCards(false);
        p.setSessionTtl(Duration.ofMinutes(1));
        p.setCommandsPerMinute(2);
        p.setMaxTimestampAge(Duration.ofSeconds(3));
        p.setRegisterCommands(false);
        p.setWorkerThreads(7);
        p.setWorkerQueueCapacity(8);

        assertThat(p.isEnabled()).isTrue();
        assertThat(p.getApplicationId()).isEqualTo("app");
        assertThat(p.getPublicKey()).isEqualTo("key");
        assertThat(p.getBotToken()).isEqualTo("bot");
        assertThat(p.getApiBaseUrl()).isEqualTo("http://localhost");
        assertThat(p.getPublicBaseUrl()).isEqualTo("https://codex");
        assertThat(p.getHelpUrl()).isEqualTo("https://help");
        assertThat(p.isPublicChannelCards()).isFalse();
        assertThat(p.getSessionTtl()).isEqualTo(Duration.ofMinutes(1));
        assertThat(p.getCommandsPerMinute()).isEqualTo(2);
        assertThat(p.getMaxTimestampAge()).isEqualTo(Duration.ofSeconds(3));
        assertThat(p.isRegisterCommands()).isFalse();
        assertThat(p.getWorkerThreads()).isEqualTo(7);
        assertThat(p.getWorkerQueueCapacity()).isEqualTo(8);
    }
}
