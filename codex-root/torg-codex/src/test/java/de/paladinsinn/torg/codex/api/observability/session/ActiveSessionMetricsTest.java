/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.annotation.UserConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ActiveSessionMetricsTest {

    @Test
    void registersTheGaugesWithNamesAndTags() {
        var registry = new SimpleMeterRegistry();
        new ActiveSessionMetrics(() -> new SessionCounts(10, 5, 3, 4)).bindTo(registry);

        assertThat(registry.get("torg.codex.sessions.active").gauge().value()).isEqualTo(10);
        assertThat(registry.get("torg.codex.sessions.active.auth").tag("auth", "free-tier").gauge().value())
                .isEqualTo(5);
        assertThat(registry.get("torg.codex.sessions.active.auth").tag("auth", "api-key").gauge().value())
                .isEqualTo(3);
        assertThat(registry.get("torg.codex.sessions.active.auth").tag("auth", "oidc").gauge().value())
                .isEqualTo(4);
        assertThat(registry.getMeters()).hasSize(4);
        registry.getMeters().forEach(m -> assertThat(m.getId().getTags()).allSatisfy(
                t -> assertThat(t.getKey()).isEqualTo("auth")));
    }

    @Test
    void containerSourceIsWiredWithoutRedisProfile() {
        new ApplicationContextRunner()
                .withConfiguration(UserConfigurations.of(SessionMetricsConfiguration.class))
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(ContainerSessionSource.class);
                    assertThat(ctx).doesNotHaveBean(RedisSessionSource.class);
                    assertThat(ctx).hasSingleBean(ActiveSessionMetrics.class);
                });
    }

    @Test
    void redisSourceIsWiredWithRedisProfile() {
        new ApplicationContextRunner()
                .withPropertyValues("spring.profiles.active=redis")
                .withBean(RedisConnectionFactory.class, () -> mock(RedisConnectionFactory.class))
                .withConfiguration(UserConfigurations.of(SessionMetricsConfiguration.class))
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(RedisSessionSource.class);
                    assertThat(ctx).doesNotHaveBean(ContainerSessionSource.class);
                    assertThat(ctx).hasSingleBean(ActiveSessionMetrics.class);
                });
    }
}
