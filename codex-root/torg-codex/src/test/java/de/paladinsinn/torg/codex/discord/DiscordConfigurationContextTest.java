/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.discord.client.DiscordCommandRegistrar;
import de.paladinsinn.torg.codex.discord.client.DiscordMessagingPort;
import de.paladinsinn.torg.codex.discord.client.DiscordRestClientAdapter;
import de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The Discord adapter starts with its real outbound beans built from the {@code RestClient.Builder} of Spring Boot's
 * RestClient auto-configuration (module spring-boot-restclient in Spring Boot 4).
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
            .withBean(MeterRegistry.class, SimpleMeterRegistry::new);

    @Test
    void startsWithTheInjectedRestClientBuilder() {
        runner.withBean(RestClient.Builder.class, RestClient::builder).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(DiscordInteractionDispatcher.class);
            assertThat(context).hasSingleBean(DiscordCommandRegistrar.class);
            assertThat(context.getBean(DiscordMessagingPort.class)).isInstanceOf(DiscordRestClientAdapter.class);
        });
    }

    @Test
    void requiresTheRestClientBuilderOfSpringBoot() {
        runner.run(context -> assertThat(context).hasFailed());
    }

    @Test
    void staysOffWhenDisabled() {
        new ApplicationContextRunner().withUserConfiguration(DiscordConfiguration.class)
                .run(context -> assertThat(context).doesNotHaveBean(DiscordInteractionDispatcher.class));
    }
}
