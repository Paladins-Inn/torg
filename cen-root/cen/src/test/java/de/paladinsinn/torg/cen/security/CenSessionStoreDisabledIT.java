/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.security;

import de.paladinsinn.torg.cen.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.session.SessionRepository;

import static org.assertj.core.api.Assertions.assertThat;

/** Without the profile {@code redis}, the sessions stay in the servlet container and no Redis connection exists. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CenSessionStoreDisabledIT {
    @Autowired
    private ApplicationContext context;

    @Test
    void sessionsStayInTheServletContainer() {
        assertThat(context.getBeanNamesForType(SessionRepository.class)).isEmpty();
        assertThat(context.getBeanNamesForType(RedisConnectionFactory.class)).isEmpty();
    }
}
