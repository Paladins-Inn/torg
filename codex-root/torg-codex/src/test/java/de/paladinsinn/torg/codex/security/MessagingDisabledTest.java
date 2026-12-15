/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.security;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binding.BindingService;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring Cloud Stream with the RabbitMQ binder is on the classpath (shared parent, ADR-039), but application.yaml
 * excludes its auto-configuration: without the profile "messaging" the application neither connects to a broker nor
 * binds anything (ADR-003).
 */
@Import(de.paladinsinn.torg.codex.TestcontainersConfiguration.class)
@SpringBootTest
class MessagingDisabledTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void noBrokerConnectionAndNoBindingsAlthoughSpringCloudStreamIsAvailable() {
        assertThat(ClassUtils.isPresent(StreamBridge.class.getName(), getClass().getClassLoader())).isTrue();
        assertThat(context.getBeanNamesForType(ConnectionFactory.class)).isEmpty();
        assertThat(context.getBeanNamesForType(BindingService.class)).isEmpty();
        assertThat(context.getBeanNamesForType(StreamBridge.class)).isEmpty();
    }
}
