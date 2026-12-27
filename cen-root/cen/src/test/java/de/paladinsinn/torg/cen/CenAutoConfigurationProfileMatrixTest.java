/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The optional infrastructure of CEN by profile (ADR-003, ADR-027): the Redis session store only with the profile
 * {@code redis}, RabbitMQ only with the profile {@code messaging}, and local caches in every combination.
 */
class CenAutoConfigurationProfileMatrixTest {
    private static final String REDIS = "org.springframework.boot.session.data.redis.autoconfigure"
            + ".SessionDataRedisAutoConfiguration";
    private static final String MESSAGING = "org.springframework.boot.rabbitmq.autoconfigure.RabbitAutoConfiguration";

    private static ApplicationContextRunner runner(final String profiles) {
        return new ApplicationContextRunner()
                .withInitializer(context ->
                        context.getEnvironment().setConversionService(new ApplicationConversionService()))
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.profiles.active=" + profiles);
    }

    @ParameterizedTest(name = "[{0}]")
    @CsvSource({"'', true, true", "redis, false, true", "messaging, true, false", "'redis,messaging', false, false"})
    void eachProfileTurnsOnItsOwnInfrastructure(final String profiles, final boolean redisOff,
                                                final boolean messagingOff) {
        runner(profiles).run(context -> {
            List<String> excluded = Binder.get(context.getEnvironment())
                    .bind("spring.autoconfigure.exclude", Bindable.listOf(String.class)).orElse(List.of());
            assertThat(excluded.contains(REDIS)).isEqualTo(redisOff);
            assertThat(excluded.contains(MESSAGING)).isEqualTo(messagingOff);
            assertThat(context.getEnvironment().getProperty("spring.cache.type")).isEqualTo("caffeine");
        });
    }

    @Test
    void theProfileRedisSetsTheModeOfTheSessionStore() {
        runner("redis").run(context -> {
            var environment = context.getEnvironment();
            assertThat(environment.getProperty("spring.session.data.redis.save-mode")).isEqualTo("on-set-attribute");
            assertThat(environment.getProperty("spring.session.data.redis.flush-mode")).isEqualTo("on-save");
            assertThat(environment.getProperty("spring.session.data.redis.repository-type")).isEqualTo("default");
            assertThat(environment.getProperty("spring.session.servlet.filter-dispatcher-types"))
                    .isEqualTo("request, error");
        });
        runner("").run(context -> assertThat(context.getEnvironment()
                .getProperty("spring.session.data.redis.save-mode")).isNull());
    }
}
