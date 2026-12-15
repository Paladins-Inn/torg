/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.observability;

import io.micrometer.tracing.Tracer;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

import java.util.EnumSet;

/**
 * Registers the {@link SessionCorrelationFilter} in servlet applications with a tracer (ADR-022). The filter runs
 * after {@code ServerHttpObservationFilter} ({@code HIGHEST_PRECEDENCE + 1}, starts the trace) and Spring Session's
 * {@code SessionRepositoryFilter} ({@code HIGHEST_PRECEDENCE + 50}), and before the request logging of the
 * applications and Spring Security's {@code FilterChainProxy} ({@code -100}).
 */
@AutoConfiguration(afterName = {
        "org.springframework.boot.micrometer.tracing.brave.autoconfigure.BraveAutoConfiguration",
        "org.springframework.boot.micrometer.tracing.autoconfigure.NoopTracerAutoConfiguration"})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class TorgObservabilityAutoConfiguration {
    /** Servlet filter order of the {@link SessionCorrelationFilter}. */
    public static final int FILTER_ORDER = -110;

    @Bean
    @ConditionalOnBean(Tracer.class)
    FilterRegistrationBean<SessionCorrelationFilter> sessionCorrelationFilterRegistration(final Tracer tracer) {
        FilterRegistrationBean<SessionCorrelationFilter> registration =
                new FilterRegistrationBean<>(new SessionCorrelationFilter(tracer));
        registration.setOrder(FILTER_ORDER);
        registration.setDispatcherTypes(EnumSet.of(DispatcherType.REQUEST));
        return registration;
    }
}
