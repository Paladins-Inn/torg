/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.configuration;

import de.paladinsinn.torg.codex.api.observability.UserRequestLoggingFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.EnumSet;

/**
 * Registers {@link UserRequestLoggingFilter} in the servlet filter chain after
 * {@code ServerHttpObservationFilter} ({@code HIGHEST_PRECEDENCE + 1}) and before Spring Security's
 * {@code FilterChainProxy} ({@code -100}) so trace/span correlation is active and security-handled
 * requests are included (US4, T055, ADR-023).
 */
@Configuration
public class WebObservabilityConfiguration {

    private static final int BEFORE_SPRING_SECURITY_ORDER = -105;

    @Bean
    public UserRequestLoggingFilter userRequestLoggingFilter() {
        return new UserRequestLoggingFilter();
    }

    @Bean
    public FilterRegistrationBean<UserRequestLoggingFilter> userRequestLoggingFilterRegistration(
            final UserRequestLoggingFilter filter) {
        FilterRegistrationBean<UserRequestLoggingFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(BEFORE_SPRING_SECURITY_ORDER);
        registration.setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST));
        return registration;
    }
}
