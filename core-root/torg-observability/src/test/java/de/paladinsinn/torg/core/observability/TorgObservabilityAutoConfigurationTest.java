/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.observability;

import io.micrometer.tracing.Tracer;
import jakarta.servlet.DispatcherType;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.ResolvableType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Registration of the {@link SessionCorrelationFilter} in servlet applications with a tracer (ADR-022).
 */
class TorgObservabilityAutoConfigurationTest {
    private static final ResolvableType REGISTRATION = ResolvableType.forClassWithGenerics(
            FilterRegistrationBean.class, SessionCorrelationFilter.class);

    @Configuration(proxyBeanMethods = false)
    static class TracerConfiguration {
        @Bean
        Tracer tracer() {
            return Tracer.NOOP;
        }
    }

    @Test
    void registersTheFilterBetweenObservationAndSecurityInServletApplications() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TorgObservabilityAutoConfiguration.class))
                .withUserConfiguration(TracerConfiguration.class)
                .run(context -> {
                    assertThat(context.getBeanNamesForType(REGISTRATION)).hasSize(1);
                    FilterRegistrationBean<?> registration = context.getBean(FilterRegistrationBean.class);
                    assertThat(registration.getFilter()).isInstanceOf(SessionCorrelationFilter.class);
                    assertThat(registration.getOrder()).isEqualTo(TorgObservabilityAutoConfiguration.FILTER_ORDER)
                            .isEqualTo(-110);
                    assertThat(registration.determineDispatcherTypes()).containsExactly(DispatcherType.REQUEST);
                });
    }

    @Test
    void registersNoFilterWithoutTracer() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TorgObservabilityAutoConfiguration.class))
                .run(context -> assertThat(context.getBeanNamesForType(REGISTRATION)).isEmpty());
    }

    @Test
    void registersNoFilterOutsideServletApplications() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TorgObservabilityAutoConfiguration.class))
                .withUserConfiguration(TracerConfiguration.class)
                .run(context -> assertThat(context.getBeanNamesForType(REGISTRATION)).isEmpty());
    }

    @Test
    void isListedAsSpringBootAutoConfiguration() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates())
                .contains(TorgObservabilityAutoConfiguration.class.getName());
    }
}
