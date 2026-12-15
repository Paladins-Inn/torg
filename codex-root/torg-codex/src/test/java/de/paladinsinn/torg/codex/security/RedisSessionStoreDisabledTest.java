/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.session.SessionRepository;
import org.springframework.session.data.redis.RedisSessionRepository;
import org.springframework.session.web.http.SessionRepositoryFilter;
import org.springframework.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring Session with Redis is on the classpath (shared parent), but application.yaml excludes its
 * auto-configuration: sessions stay in the servlet container and no Redis connection exists (ADR-027). The
 * background library sync (ADR-023) is not ready for a Redis session store.
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class RedisSessionStoreDisabledTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void sessionsStayInTheServletContainerAlthoughSpringSessionIsAvailable() {
        assertThat(ClassUtils.isPresent(RedisSessionRepository.class.getName(), getClass().getClassLoader()))
                .isTrue();
        assertThat(context.getBeanNamesForType(SessionRepositoryFilter.class)).isEmpty();
        assertThat(context.getBeanNamesForType(SessionRepository.class)).isEmpty();
        assertThat(context.getBeanNamesForType(RedisConnectionFactory.class)).isEmpty();
    }
}
