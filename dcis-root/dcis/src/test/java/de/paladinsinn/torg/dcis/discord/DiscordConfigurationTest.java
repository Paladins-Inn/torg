/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.discord.DiscordBotProperties;
import de.paladinsinn.torg.core.security.discord.DiscordCommands;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The wiring of the bot (ADR-038): no properties and no commands without {@code dcis.discord.enabled}, both with it. The
 * properties bind below {@code dcis.discord}.
 */
class DiscordConfigurationTest {
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(DiscordConfiguration.class)
                .withBean(DiscordLink.class, () -> mock(DiscordLink.class))
                .withBean(DiscordRateLimiter.class, () -> mock(DiscordRateLimiter.class))
                .withBean(MeterRegistry.class, SimpleMeterRegistry::new);
    }

    @Test
    void theBotIsAbsentWithoutTheSwitch() {
        runner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(DiscordBotProperties.class);
            assertThat(context).doesNotHaveBean(DiscordCommands.class);
        });
    }

    @Test
    void theBotHasItsPropertiesAndItsCommandsWithTheSwitch() {
        runner().withPropertyValues("dcis.discord.enabled=true", "dcis.discord.application-id=app-1",
                "dcis.discord.bot-token=token", "dcis.discord.public-key=00ff", "dcis.discord.commands-per-minute=3",
                "dcis.discord.register-commands=false").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(DiscordCommands.class)).isInstanceOf(DiscordInteractionDispatcher.class);
            assertThat(context).hasSingleBean(DiscordReplies.class);
            DiscordBotProperties properties = context.getBean(DiscordBotProperties.class);
            assertThat(properties.isEnabled()).isTrue();
            assertThat(properties.getApplicationId()).isEqualTo("app-1");
            assertThat(properties.getBotToken()).isEqualTo("token");
            assertThat(properties.getPublicKey()).isEqualTo("00ff");
            assertThat(properties.getCommandsPerMinute()).isEqualTo(3);
            assertThat(properties.isRegisterCommands()).isFalse();
        });
    }
}
