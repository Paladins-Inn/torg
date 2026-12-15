/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncProperties;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.stream.config.ListenerContainerCustomizer;
import org.springframework.cloud.stream.function.StreamBridge;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;

/**
 * Cluster events over RabbitMQ (ADR-003, amendment 2026-12-15); active with the profile {@code messaging}. Without
 * the profile {@link LocalClusterEventPublisher} keeps the events in-process.
 */
@Configuration(proxyBeanMethods = false)
@Profile("messaging")
@EnableConfigurationProperties(ClusterEventMessagingProperties.class)
public class ClusterEventMessagingConfiguration {

    /**
     * Sends the cluster events to the broker.
     *
     * @param streamBridge Spring Cloud Stream bridge
     * @param mapper       the application's JSON mapper
     * @param messaging    broker names
     * @return cluster event port of the profile {@code messaging}
     */
    @Bean
    public ClusterEventPort streamClusterEventPublisher(final StreamBridge streamBridge, final JsonMapper mapper,
                                                       final ClusterEventMessagingProperties messaging) {
        return new StreamClusterEventPublisher(streamBridge, mapper, messaging);
    }

    /**
     * Input binding {@code clusterEvents-in-0}: republishes received events as local Spring events.
     *
     * @param mapper    the application's JSON mapper
     * @param publisher Spring event publisher
     * @return the consumer bound by {@code spring.cloud.function.definition}
     */
    @Bean
    public ClusterEventConsumer clusterEvents(final JsonMapper mapper, final ApplicationEventPublisher publisher) {
        return new ClusterEventConsumer(mapper, publisher);
    }

    /**
     * Starts the stream consumer at the replay window.
     *
     * @param properties library sync timing
     * @param messaging  broker names
     * @return container customizer picked up by the RabbitMQ binder
     */
    @Bean
    public ListenerContainerCustomizer<MessageListenerContainer> clusterEventStreamOffsetCustomizer(
            final LibrarySyncProperties properties, final ClusterEventMessagingProperties messaging) {
        return new ClusterEventStreamOffsetCustomizer(properties, Clock.systemUTC(), messaging);
    }
}
