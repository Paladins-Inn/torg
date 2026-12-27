/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.core.events.publisher.BrokerEventSender;
import de.paladinsinn.torg.core.events.registry.CloudEventTypeRegistry;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.integration.config.GlobalChannelInterceptor;
import tools.jackson.databind.json.JsonMapper;

/**
 * The transition of the cluster events over RabbitMQ (ADR-003); active with the profile {@code messaging}. Sending,
 * receiving, and the start offset are those of {@code torg-events} ({@link ClusterEventConfiguration} and
 * {@code application-messaging.yaml}). For one release, replicas of the previous release and of this release run side
 * by side during a rolling update, so this configuration also reads and writes the former format.
 */
@Configuration(proxyBeanMethods = false)
@Profile("messaging")
public class ClusterEventMessagingConfiguration {

    /**
     * Input binding {@code clusterEvents-in-0}: republishes the events of replicas of the previous release as local
     * Spring events.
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
     * Adds the header of the former format to the cluster events sent by {@code torg-events}.
     *
     * @param registry the event types of {@code torg-events}
     * @return the interceptor of the output binding {@code torgEvents-out}
     */
    @Bean
    @GlobalChannelInterceptor(patterns = BrokerEventSender.OUTPUT_BINDING)
    public LegacyClusterEventHeaderInterceptor legacyClusterEventHeaderInterceptor(
            final CloudEventTypeRegistry registry) {
        return new LegacyClusterEventHeaderInterceptor(registry);
    }
}
