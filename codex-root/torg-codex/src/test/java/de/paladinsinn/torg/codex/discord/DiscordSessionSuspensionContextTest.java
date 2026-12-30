/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The registrations of the bot end for a Discord account whose linked user profile is locked or closed, if the user
 * profiles of torg-security are present (ADR-038, ADR-064); without them, a registration lives until its time to live
 * ends.
 */
class DiscordSessionSuspensionContextTest {
    private static final String SUSPENDED = "123456789012345678";

    private final DiscordLink link = mock(DiscordLink.class);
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
    void aRegistrationOfASuspendedAccountEndsWithTheUserProfiles() {
        when(link.isSuspended(SUSPENDED)).thenReturn(true);
        runner.withBean(DiscordLink.class, () -> link).run(context -> {
            DiscordSessionRegistry sessions = context.getBean(DiscordSessionRegistry.class);
            sessions.register(SUSPENDED, new TestingAuthenticationToken("owner", null));

            assertThat(sessions.find(SUSPENDED)).isEmpty();
        });
    }

    @Test
    void aRegistrationStaysWithoutTheUserProfiles() {
        runner.run(context -> {
            DiscordSessionRegistry sessions = context.getBean(DiscordSessionRegistry.class);
            sessions.register(SUSPENDED, new TestingAuthenticationToken("owner", null));

            assertThat(sessions.find(SUSPENDED)).isPresent();
        });
    }
}
