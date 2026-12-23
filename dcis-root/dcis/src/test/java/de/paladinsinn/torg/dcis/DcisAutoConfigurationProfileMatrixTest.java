/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring Boot replaces the list {@code spring.autoconfigure.exclude} per profile instead of merging it, so
 * application.yaml has a document per combination of the optional profiles "redis" and "messaging" (ADR-003,
 * ADR-027, ADR-039), like the Torg Codex.
 */
class DcisAutoConfigurationProfileMatrixTest {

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

    @Test
    void redisProfileSetsTheSessionStoreMode() {
        runner("redis").run(context -> {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("spring.session.data.redis.save-mode")).isEqualTo("on-set-attribute");
            assertThat(environment.getProperty("spring.session.data.redis.flush-mode")).isEqualTo("on-save");
            assertThat(environment.getProperty("spring.session.data.redis.repository-type")).isEqualTo("default");
            assertThat(environment.getProperty("spring.session.servlet.filter-dispatcher-types"))
                    .isEqualTo("request, error");
        });
    }

    @Test
    void cachesStayLocalInEveryProfileCombination() {
        // A Redis cache would write keys outside ~spring:session:* of the ACL of the session store user (ADR-027).
        for (final String profiles : new String[] {null, "redis", "messaging", "redis,messaging"}) {
            runner(profiles).run(context ->
                    assertThat(context.getEnvironment().getProperty("spring.cache.type")).isEqualTo("caffeine"));
        }
    }

    @Test
    void messagingProfileDeclaresNothingOnTheBroker() {
        runner("messaging").run(context -> {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("spring.rabbitmq.dynamic")).isEqualTo("false");
            assertThat(environment.getProperty("spring.cloud.function.definition")).isNull();
        });
    }

    @Test
    void noProfileLeavesTheSessionStoreSettingsOff() {
        runner(null).run(context ->
                assertThat(context.getEnvironment().getProperty("spring.session.data.redis.save-mode")).isNull());
    }

    private static List<String> all() {
        return Stream.concat(REDIS.stream(), MESSAGING.stream()).toList();
    }

    private static ApplicationContextRunner runner(final String profiles) {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer());
        return profiles == null ? runner : runner.withPropertyValues("spring.profiles.active=" + profiles);
    }

    private static void run(final String profiles, final Consumer<List<String>> assertion) {
        runner(profiles).run(context -> {
            assertThat(context).hasNotFailed();
            List<String> excluded = Binder.get(context.getEnvironment())
                    .bind("spring.autoconfigure.exclude", Bindable.listOf(String.class))
                    .orElse(List.of());
            assertion.accept(excluded);
        });
    }
}
