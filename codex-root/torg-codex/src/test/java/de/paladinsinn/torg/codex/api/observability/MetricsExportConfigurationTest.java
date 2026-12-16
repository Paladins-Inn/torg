/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.micrometer.metrics.actuate.endpoint.MetricsEndpoint;
import org.springframework.boot.micrometer.metrics.autoconfigure.MetricsAutoConfiguration;
import org.springframework.boot.micrometer.metrics.autoconfigure.MetricsEndpointAutoConfiguration;
import org.springframework.boot.micrometer.metrics.autoconfigure.export.otlp.OtlpMetricsExportAutoConfiguration;
import org.springframework.boot.micrometer.metrics.autoconfigure.export.prometheus.PrometheusMetricsExportAutoConfiguration;
import org.springframework.boot.micrometer.metrics.autoconfigure.export.prometheus.PrometheusScrapeEndpoint;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies production metrics export settings without a database or OTLP collector.
 */
class MetricsExportConfigurationTest {

    @Test
    void exportsMetricsToPrometheusButNotOtlp() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(AutoConfigurations.of(
                        MetricsAutoConfiguration.class,
                        MetricsEndpointAutoConfiguration.class,
                        PrometheusMetricsExportAutoConfiguration.class,
                        OtlpMetricsExportAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed()
                            .hasSingleBean(MetricsEndpoint.class)
                            .hasSingleBean(PrometheusScrapeEndpoint.class);
                    MeterRegistry registry = context.getBean(MeterRegistry.class);
                    assertThat(registry.getClass().getSimpleName()).isEqualTo("PrometheusMeterRegistry");
                    registry.counter("torg.codex.export.probe").increment();
                    assertThat(context.getBean(MetricsEndpoint.class).metric("torg.codex.export.probe", null))
                            .isNotNull();
                    assertThat(context.getEnvironment().getProperty(
                            "management.otlp.metrics.export.enabled", Boolean.class)).isFalse();
                    assertThat(context.getEnvironment().getProperty(
                            "management.tracing.export.otlp.enabled", Boolean.class)).isFalse();
                    assertThat(context.getEnvironment().getProperty(
                            "management.logging.export.otlp.enabled", Boolean.class)).isFalse();
                });
    }

    /**
     * The response time SLA US02 (1.5 s, 2 s, 5 s) and the Discord deadline of US05 (3 s) need these buckets in
     * {@code http_server_requests_seconds_bucket}; a request of 1.7 s lies between the first two boundaries. Discord
     * interactions export the 3 s deadline as well.
     */
    @Test
    void exportsTheResponseTimeSloBucketsOfUs02AndUs05() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withConfiguration(AutoConfigurations.of(
                        MetricsAutoConfiguration.class,
                        PrometheusMetricsExportAutoConfiguration.class))
                .run(context -> {
                    PrometheusMeterRegistry registry = context.getBean(PrometheusMeterRegistry.class);
                    Timer.builder("http.server.requests").register(registry).record(Duration.ofMillis(1700));

                    assertThat(registry.scrape())
                            .contains("http_server_requests_seconds_bucket{le=\"1.5\"} 0")
                            .contains("http_server_requests_seconds_bucket{le=\"2.0\"} 1")
                            .contains("http_server_requests_seconds_bucket{le=\"3.0\"} 1")
                            .contains("http_server_requests_seconds_bucket{le=\"5.0\"} 1")
                            .contains("http_server_requests_seconds_bucket{le=\"+Inf\"} 1");

                    Timer.builder("torg.codex.discord.interactions").register(registry).record(Duration.ofMillis(2500));
                    assertThat(registry.scrape())
                            .contains("torg_codex_discord_interactions_seconds_bucket{le=\"3.0\"} 1");
                });
    }
}
