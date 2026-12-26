/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import de.paladinsinn.torg.core.security.application.port.in.DiscordLink;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Clock;

/**
 * Wiring of the Discord interactions endpoint of the DCIS (ADR-038). Active only with
 * {@code dcis.discord.enabled=true}, which the profile {@code discord-bot} of the Helm chart sets. The link flow comes
 * from torg-security, so the endpoint needs its auto-configuration ({@code torg.security.enabled}, ADR-064).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DiscordProperties.class)
@ConditionalOnProperty(prefix = "dcis.discord", name = "enabled", havingValue = "true")
public class DiscordConfiguration {
    /**
     * @param properties the configuration of the endpoint.
     * @return the verifier of the signatures; a missing or invalid public key stops the start (fail closed).
     */
    @Bean
    Ed25519SignatureVerifier discordSignatureVerifier(final DiscordProperties properties) {
        return new Ed25519SignatureVerifier(properties.getPublicKey(), properties.getMaxTimestampAge(),
                Clock.systemUTC());
    }

    /**
     * @return the texts of the replies.
     */
    @Bean
    DiscordReplies discordReplies() {
        return DiscordReplies.fromBundle();
    }

    /**
     * @param properties the configuration of the endpoint.
     * @return the limit of commands per Discord user.
     */
    @Bean
    DiscordRateLimiter discordRateLimiter(final DiscordProperties properties) {
        return new DiscordRateLimiter(properties.getCommandsPerMinute(), Clock.systemUTC());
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

    /**
     * @param properties the configuration of the endpoint.
     * @param builder    the builder of REST clients.
     * @param replies    the texts of the command definition.
     * @return the registration of the command at startup; absent with {@code dcis.discord.register-commands=false}.
     */
    @Bean
    @ConditionalOnProperty(prefix = "dcis.discord", name = "register-commands", havingValue = "true",
            matchIfMissing = true)
    DiscordCommandRegistrar discordCommandRegistrar(final DiscordProperties properties,
                                                    final RestClient.Builder builder,
                                                    final DiscordReplies replies) {
        return new DiscordCommandRegistrar(builder.clone().baseUrl(properties.getApiBaseUrl()).build(),
                properties.getApplicationId(), properties.getBotToken(), replies);
    }
}
