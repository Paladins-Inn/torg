/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher;
import de.paladinsinn.torg.core.security.discord.DiscordBotProperties;
import de.paladinsinn.torg.core.security.discord.DiscordCommands;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The wiring of the bot of the Torg Codex (ADR-038): its commands and its properties below {@code torg.codex.discord},
 * from which torg-security builds the interactions endpoint and its client of the Discord REST API.
 */
class DiscordConfigurationContextTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(DiscordConfiguration.class)
            .withPropertyValues("torg.codex.discord.enabled=true",
                    "torg.codex.discord.application-id=app",
                    "torg.codex.discord.bot-token=token",
                    "torg.codex.discord.public-key=" + "ab".repeat(32))
            .withBean(CurrentUserCensorFactory.class, () -> mock(CurrentUserCensorFactory.class))
            .withBean(CatalogBrowseQuery.class, () -> mock(CatalogBrowseQuery.class))
            .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class))
            .withBean(AuthenticationManager.class, () -> mock(AuthenticationManager.class))
            .withBean(DiscordRateLimiter.class, () -> mock(DiscordRateLimiter.class))
            .withBean(DiscordMessagingPort.class, () -> mock(DiscordMessagingPort.class))
            .withBean(MeterRegistry.class, SimpleMeterRegistry::new);

    @Test
    void providesTheCommandsAndThePropertiesOfTheBot() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(DiscordCommands.class)).isInstanceOf(DiscordInteractionDispatcher.class);
            DiscordBotProperties properties = context.getBean(DiscordBotProperties.class);
            assertThat(properties.getApplicationId()).isEqualTo("app");
            assertThat(properties.getBotToken()).isEqualTo("token");
            assertThat(properties.getPublicKey()).isEqualTo("ab".repeat(32));
        });
    }

    @Test
    void staysOffWhenDisabled() {
        new ApplicationContextRunner().withUserConfiguration(DiscordConfiguration.class).run(context -> {
            assertThat(context).doesNotHaveBean(DiscordCommands.class);
            assertThat(context).doesNotHaveBean(DiscordBotProperties.class);
        });
    }
}
