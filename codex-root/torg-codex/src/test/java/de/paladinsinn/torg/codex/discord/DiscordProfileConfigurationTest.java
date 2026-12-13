/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The {@code discord} profile enables the adapter and reads its secrets from the mounted config tree (ADR-027,
 * ADR-038).
 */
class DiscordProfileConfigurationTest {

    @TempDir
    private Path secrets;

    @Test
    void readsDiscordSecretsFromTheConfigTree() throws IOException {
        Files.writeString(secrets.resolve("DISCORD_APPLICATION_ID"), "app-from-secret");
        Files.writeString(secrets.resolve("DISCORD_PUBLIC_KEY"), "ab".repeat(32));
        Files.writeString(secrets.resolve("DISCORD_BOT_TOKEN"), "bot-from-secret");

        runner("spring.profiles.active=discord", "torg.codex.k8s.discord-path=" + secrets + "/").run(context -> {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("torg.codex.discord.enabled")).isEqualTo("true");
            assertThat(environment.getProperty("torg.codex.discord.application-id")).isEqualTo("app-from-secret");
            assertThat(environment.getProperty("torg.codex.discord.public-key")).isEqualTo("ab".repeat(32));
            assertThat(environment.getProperty("torg.codex.discord.bot-token")).isEqualTo("bot-from-secret");
            assertThat(environment.getProperty("torg.codex.discord.public-channel-cards")).isEqualTo("true");
            assertThat(environment.getProperty("torg.codex.discord.commands-per-minute")).isEqualTo("10");
        });
    }

    @Test
    void adapterStaysDisabledWithoutTheProfile() {
        runner().run(context ->
                assertThat(context.getEnvironment().getProperty("torg.codex.discord.enabled")).isNull());
    }

    private static ApplicationContextRunner runner(final String... properties) {
        return new ApplicationContextRunner()
                .withPropertyValues(properties)
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer());
    }
}
