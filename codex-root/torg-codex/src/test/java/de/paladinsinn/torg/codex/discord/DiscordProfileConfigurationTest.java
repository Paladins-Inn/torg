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
 * The profile {@code discord-bot} of the microservice Helm chart enables the adapter and maps the chart's
 * {@code application-discord-bot.yaml} to its settings (ADR-027, ADR-038).
 */
class DiscordProfileConfigurationTest {

    /** Stands in for {@code /etc/spring}, the projected volume of the chart. */
    @TempDir
    private Path springConfig;

    @Test
    void readsTheBotSettingsFromTheChartFile() throws IOException {
        Files.writeString(springConfig.resolve("application-discord-bot.yaml"), """
                discord:
                  bot:
                    enabled: true
                    application-id: "app-from-secret"
                    public-key: "%s"
                    bot-token: "bot-from-secret"
                """.formatted("ab".repeat(32)));

        runner("spring.profiles.active=discord-bot", "spring.config.additional-location=file:" + springConfig + "/")
                .run(context -> {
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
    void theBotOfTheSameApplicationSendsTheNotifications() {
        runner("spring.profiles.active=discord-bot", "discord.bot.application-id=app-1",
                "discord.bot.public-key=00ff", "discord.bot.bot-token=token-1").run(context ->
                assertThat(context.getEnvironment().getProperty("torg.notifications.discord.token"))
                        .isEqualTo("token-1"));
        runner().run(context ->
                assertThat(context.getEnvironment().getProperty("torg.notifications.discord.token")).isNull());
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
