/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.api.observability.session;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.RedisConnectionFactory;

import java.time.Clock;
import java.time.Duration;

/** Wiring of the session gauges: container sessions by default, the Redis session store with profile redis. */
@Configuration(proxyBeanMethods = false)
public class SessionMetricsConfiguration {

    /** Minimum time between two reads of the Redis session store. */
    static final Duration REFRESH_INTERVAL = Duration.ofSeconds(30);

    @Bean
    @Profile("!redis")
    ContainerSessionSource containerSessionSource() {
        return new ContainerSessionSource();
    }

    @Bean
    @Profile("redis")
    RedisSessionSource redisSessionSource(final RedisConnectionFactory connectionFactory) {
        return new RedisSessionSource(connectionFactory, Clock.systemUTC(), REFRESH_INTERVAL,
                SessionMetricsConfiguration.class.getClassLoader());
    }

    @Bean
    ActiveSessionMetrics activeSessionMetrics(final ActiveSessionSource source) {
        return new ActiveSessionMetrics(source);
    }
}
