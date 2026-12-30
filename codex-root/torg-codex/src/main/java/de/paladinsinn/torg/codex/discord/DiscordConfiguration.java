/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord;

import com.github.benmanes.caffeine.cache.Ticker;
import de.paladinsinn.torg.codex.api.security.CurrentUserCensorFactory;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.discord.card.DiscordCardMapper;
import de.paladinsinn.torg.codex.discord.card.DiscordMarkdownConverter;
import de.paladinsinn.torg.codex.discord.command.DiscordCatalogService;
import de.paladinsinn.torg.codex.discord.command.DiscordHelpResponder;
import de.paladinsinn.torg.codex.discord.command.DiscordInteractionDispatcher;
import de.paladinsinn.torg.codex.discord.command.DiscordProfileLinks;
import de.paladinsinn.torg.codex.discord.command.DiscordRegistrationService;
import de.paladinsinn.torg.codex.discord.security.DiscordSecurityScope;
import de.paladinsinn.torg.codex.discord.security.DiscordSessionRegistry;
import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Wiring of the Discord bot of the Torg Codex (ADR-038): its properties, its commands, and its registrations. Active
 * only with {@code torg.codex.discord.enabled=true}. The interactions endpoint with its security filter chain, the
 * command limit, and the client of the Discord REST API come from torg-security
 * ({@code torg.security.discord.enabled}).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DiscordProperties.class)
@ConditionalOnProperty(prefix = "torg.codex.discord", name = "enabled", havingValue = "true")
public class DiscordConfiguration {

    /** Bean name of the Discord worker executor (metric tag {@code name}). */
    public static final String EXECUTOR = "discordInteractionExecutor";

    /**
     * @param properties  the properties of the bot.
     * @param discordLink the link of the Discord accounts to the user profiles of torg-security, if present (profile
     *                    {@code sso}, ADR-064): a registration ends when its linked profile is locked or closed.
     * @return the registrations of the Discord users.
     */
    @Bean
    DiscordSessionRegistry discordSessionRegistry(final DiscordProperties properties,
                                                  final ObjectProvider<DiscordLink> discordLink) {
        DiscordLink link = discordLink.getIfAvailable();
        return link == null
                ? new DiscordSessionRegistry(properties.getSessionTtl(), Ticker.systemTicker())
                : new DiscordSessionRegistry(properties.getSessionTtl(), Ticker.systemTicker(), link::isSuspended);
    }

    @Bean(name = EXECUTOR)
    ThreadPoolTaskExecutor discordInteractionExecutor(final DiscordProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        int threads = Math.max(1, properties.getWorkerThreads());
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(Math.max(1, properties.getWorkerQueueCapacity()));
        executor.setThreadNamePrefix("discord-");
        executor.setTaskDecorator(DiscordSecurityScope.clearingTaskDecorator());
        executor.setWaitForTasksToCompleteOnShutdown(false);
        return executor;
    }

    @Bean
    DiscordMarkdownConverter discordMarkdownConverter(final DiscordProperties properties) {
        return new DiscordMarkdownConverter(properties.getPublicBaseUrl());
    }

    @Bean
    DiscordCardMapper discordCardMapper(final CurrentUserCensorFactory censorFactory,
                                        final DiscordMarkdownConverter markdown) {
        return new DiscordCardMapper(censorFactory, markdown);
    }

    @Bean
    DiscordCatalogService discordCatalogService(final CatalogBrowseQuery browseQuery,
                                                final DiscordCardMapper cardMapper,
                                                final DiscordSessionRegistry sessions,
                                                final PlatformTransactionManager transactionManager) {
        TransactionTemplate readOnly = new TransactionTemplate(transactionManager);
        readOnly.setReadOnly(true);
        return new DiscordCatalogService(browseQuery, cardMapper, sessions, readOnly, Ticker.systemTicker());
    }

    @Bean
    DiscordRegistrationService discordRegistrationService(final AuthenticationManager authenticationManager,
                                                          final DiscordSessionRegistry sessions) {
        return new DiscordRegistrationService(authenticationManager, sessions);
    }

    @Bean
    DiscordInteractionDispatcher discordInteractionDispatcher(
            final DiscordProperties properties,
            final DiscordRegistrationService registration,
            final DiscordCatalogService catalog,
            final DiscordSessionRegistry sessions,
            final DiscordRateLimiter rateLimiter,
            final DiscordMessagingPort messaging,
            @Qualifier(EXECUTOR) final ThreadPoolTaskExecutor executor,
            final MeterRegistry meters,
            final ObjectProvider<DiscordLink> discordLink) {
        DiscordInteractionDispatcher dispatcher = new DiscordInteractionDispatcher(
                new DiscordInteractionDispatcher.Settings(properties.isPublicChannelCards()),
                new DiscordInteractionDispatcher.Collaborators(new DiscordHelpResponder(properties.getHelpUrl()),
                        registration, catalog, sessions, rateLimiter, messaging, executor, meters));
        // The persistent profile link needs torg-security (profile sso, ADR-064).
        DiscordLink link = discordLink.getIfAvailable();
        if (link != null) {
            dispatcher.setProfileLinks(new DiscordProfileLinks(link, registration, sessions));
        }
        return dispatcher;
    }

    @Bean
    MeterBinder discordSessionsGauge(final DiscordSessionRegistry sessions) {
        return registry -> Gauge.builder("torg.codex.discord.sessions", sessions, DiscordSessionRegistry::size)
                .description("Discord users with an active registration")
                .register(registry);
    }
}
