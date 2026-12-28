/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wiring of the Discord bot of the DCIS (ADR-038): its properties and its command. Active only with
 * {@code dcis.discord.enabled=true}, which the profile {@code discord-bot} of the Helm chart sets. The interactions
 * endpoint with its security filter chain ({@code torg.security.discord.enabled}) and the link flow
 * ({@code torg.security.enabled}, ADR-064) come from torg-security.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DiscordProperties.class)
@ConditionalOnProperty(prefix = "dcis.discord", name = "enabled", havingValue = "true")
public class DiscordConfiguration {
    /**
     * @return the texts of the replies.
     */
    @Bean
    DiscordReplies discordReplies() {
        return DiscordReplies.fromBundle();
    }

    /**
     * @param link        the link flow of torg-security.
     * @param rateLimiter the limit of commands per Discord user.
     * @param replies     the texts of the replies.
     * @param meters      the meter registry.
     * @return the dispatcher of the interactions.
     */
    @Bean
    DiscordInteractionDispatcher discordInteractionDispatcher(final DiscordLink link,
                                                              final DiscordRateLimiter rateLimiter,
                                                              final DiscordReplies replies,
                                                              final MeterRegistry meters) {
        return new DiscordInteractionDispatcher(link, rateLimiter, replies, meters);
    }
}
