/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.autoconfigure;

import de.paladinsinn.torg.core.security.discord.DiscordBotProperties;
import de.paladinsinn.torg.core.security.discord.DiscordCommandRegistrar;
import de.paladinsinn.torg.core.security.discord.DiscordCommands;
import de.paladinsinn.torg.core.security.discord.DiscordInteractionController;
import de.paladinsinn.torg.core.security.discord.DiscordMessagingPort;
import de.paladinsinn.torg.core.security.discord.DiscordRateLimiter;
import de.paladinsinn.torg.core.security.discord.DiscordRestClientAdapter;
import de.paladinsinn.torg.core.security.discord.Ed25519SignatureVerifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;

/**
 * Wires the shared inbound Discord adapter (ADR-038, ADR-064) for an application with a bot, which opts in with
 * {@code torg.security.discord.enabled}. It does not need {@code torg.security.enabled}: a bot may run without user
 * profiles.
 *
 * <p>The security filter chain of {@code /discord/**} is there with the opt-in alone. The endpoint and the registration
 * of the commands need the configured bot: the application registers its {@link DiscordBotProperties} and its
 * {@link DiscordCommands} only then. Until then, {@code /discord/**} answers {@code 404}.</p>
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "torg.security.discord", name = "enabled", havingValue = "true")
public class TorgDiscordAutoConfiguration {
    /**
     * Discord authenticates every request with an Ed25519 signature, which the interactions endpoint verifies. The chain
     * is therefore stateless, without CSRF protection, without the API key filters, and without sessions. It permits
     * requests without a login, and only for this path. It is present without the bot too, so {@code /discord/**} answers
     * {@code 404} instead of a rejection of the login or of the missing CSRF token.
     *
     * @param http the security builder.
     * @return the filter chain of the interactions endpoint; it runs before the chains of the application.
     */
    @Bean
    @Order(0)
    // java:S4502: Discord signs every request with Ed25519 and the endpoint verifies the signature. The chain is
    // stateless and accepts no cookie, so a forged cross-site request carries no credential.
    @SuppressWarnings("java:S4502")
    SecurityFilterChain discordSecurityFilterChain(final HttpSecurity http) {
        return http.securityMatcher("/discord/**")
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll())
                .build();
    }

    /** The endpoint, only with the configured bot. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnBean(DiscordBotProperties.class)
    static class Endpoint {
        /** A missing or invalid public key stops the start (fail closed). */
        @Bean
        Ed25519SignatureVerifier discordSignatureVerifier(final DiscordBotProperties properties) {
            return new Ed25519SignatureVerifier(properties.getPublicKey(), properties.getMaxTimestampAge(),
                    Clock.systemUTC());
        }

        @Bean
        DiscordRateLimiter discordRateLimiter(final DiscordBotProperties properties) {
            return new DiscordRateLimiter(properties.getCommandsPerMinute(), Clock.systemUTC());
        }

        @Bean
        DiscordMessagingPort discordMessagingPort(final DiscordBotProperties properties,
                                                  final RestClient.Builder restClientBuilder) {
            return new DiscordRestClientAdapter(restClientBuilder.clone().baseUrl(properties.getApiBaseUrl()).build(),
                    properties.getApplicationId(), properties.getBotToken());
        }

        @Bean
        DiscordInteractionController discordInteractionController(final Ed25519SignatureVerifier verifier,
                                                                  final DiscordCommands commands,
                                                                  final JsonMapper jsonMapper,
                                                                  final DiscordBotProperties properties) {
            return new DiscordInteractionController(verifier, commands, jsonMapper, properties);
        }

        @Bean
        DiscordCommandRegistrar discordCommandRegistrar(final DiscordMessagingPort messaging,
                                                        final DiscordCommands commands,
                                                        final DiscordBotProperties properties) {
            return new DiscordCommandRegistrar(messaging, commands, properties);
        }
    }
}
