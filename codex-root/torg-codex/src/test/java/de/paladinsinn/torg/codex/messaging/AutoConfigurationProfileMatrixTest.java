/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring Boot replaces the list {@code spring.autoconfigure.exclude} per profile instead of merging it, so
 * application.yaml has a document per combination of the optional profiles "redis" and "messaging" (ADR-003,
 * ADR-027, ADR-039).
 */
class AutoConfigurationProfileMatrixTest {

    private static final List<String> REDIS = List.of(
            "org.springframework.boot.session.autoconfigure.SessionAutoConfiguration",
            "org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisAutoConfiguration",
            "org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration",
            "org.springframework.boot.data.redis.autoconfigure.DataRedisReactiveAutoConfiguration");
    private static final List<String> MESSAGING = List.of(
            "org.springframework.boot.rabbitmq.autoconfigure.RabbitAutoConfiguration",
            "org.springframework.boot.rabbitmq.autoconfigure.health.RabbitHealthContributorAutoConfiguration",
            "org.springframework.boot.rabbitmq.autoconfigure.metrics.RabbitMetricsAutoConfiguration",
            "org.springframework.cloud.stream.config.BindingServiceConfiguration",
            "org.springframework.cloud.stream.function.FunctionConfiguration",
            "org.springframework.cloud.stream.config.BindersHealthIndicatorAutoConfiguration",
            "org.springframework.cloud.stream.config.ChannelsEndpointAutoConfiguration",
            "org.springframework.cloud.stream.config.BindingsEndpointAutoConfiguration");

    @Test
    void excludesBothInfrastructuresWithoutProfile() {
        run(null, excluded -> assertThat(excluded).containsExactlyInAnyOrderElementsOf(all()));
    }

    @Test
    void redisProfileKeepsMessagingExcluded() {
        run("redis", excluded -> assertThat(excluded).containsExactlyInAnyOrderElementsOf(MESSAGING));
    }

    @Test
    void messagingProfileKeepsRedisExcluded() {
        run("messaging", excluded -> assertThat(excluded).containsExactlyInAnyOrderElementsOf(REDIS));
    }

    @Test
    void bothProfilesExcludeNothing() {
        run("redis,messaging", excluded -> assertThat(excluded).isEmpty());
    }

    private static List<String> all() {
        return java.util.stream.Stream.concat(REDIS.stream(), MESSAGING.stream()).toList();
    }

    private static void run(final String profiles, final Consumer<List<String>> assertion) {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer());
        if (profiles != null) {
            runner = runner.withPropertyValues("spring.profiles.active=" + profiles);
        }
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            List<String> excluded = Binder.get(context.getEnvironment())
                    .bind("spring.autoconfigure.exclude", Bindable.listOf(String.class))
                    .orElse(List.of());
            assertion.accept(excluded);
        });
    }

    @Test
    void messagingBindingsFollowTheConfiguredPrefix() {
        bindings(null, "torg-codex");
        bindings("torg-codex-ng-dev", "torg-codex-ng-dev");
    }

    private static void bindings(final String prefix, final String expected) {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=messaging");
        if (prefix != null) {
            runner = runner.withPropertyValues("torg.codex.messaging.prefix=" + prefix);
        }
        runner.run(context -> {
            var environment = context.getEnvironment();
            String in = "spring.cloud.stream.bindings.clusterEvents-in-0.";
            assertThat(environment.getProperty(in + "destination")).isEqualTo(expected + ".events");
            assertThat(environment.getProperty(in + "group")).isEqualTo(expected + ".cluster-events");
            assertThat(environment.getProperty("spring.cloud.stream.bindings.cluster-events-out.destination"))
                    .isEqualTo(expected + ".events");
            assertThat(Binder.get(environment).bind("torg.codex.messaging", ClusterEventMessagingProperties.class)
                    .get().queue()).isEqualTo(expected + ".cluster-events");
        });
    }
}
