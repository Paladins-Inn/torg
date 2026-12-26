/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.discord;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security filter chain of {@code /discord/**} (ADR-038).
 *
 * <p>Discord authenticates every request with an Ed25519 signature, which the interactions endpoint verifies. The
 * chain is therefore stateless, without CSRF protection, without the API key filter, and without sessions. It is the
 * only chain that permits requests without a login, and only for this path. It is always present, so
 * {@code /discord/**} answers {@code 404} instead of a rejection of the login while the endpoint is disabled.</p>
 */
@Configuration(proxyBeanMethods = false)
public class DiscordSecurityConfig {
    /**
     * @param http the security builder.
     * @return the filter chain of the interactions endpoint; it runs before the chains of the REST API and the UI.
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
}
