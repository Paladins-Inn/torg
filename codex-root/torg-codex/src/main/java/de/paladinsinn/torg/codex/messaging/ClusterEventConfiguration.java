/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.core.events.api.EventSender;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The cluster events of the Torg Codex on top of {@code torg-events} (ADR-003). The port and the listener work with
 * and without the broker: {@code torg-events} provides the {@link EventSender} of the mode, the local one without the
 * profile {@code messaging}.
 */
@Configuration(proxyBeanMethods = false)
public class ClusterEventConfiguration {

    /**
     * The port of the cluster events.
     *
     * @param sender the sender of {@code torg-events}
     * @return the cluster event port
     */
    @Bean
    public ClusterEventPort clusterEventPublisher(final EventSender sender) {
        return new CloudEventClusterEventPublisher(sender);
    }

    /**
     * Republishes the received envelopes as cluster events.
     *
     * @param publisher Spring event publisher
     * @return the listener
     */
    @Bean
    public ClusterEventEnvelopeListener clusterEventEnvelopeListener(final ApplicationEventPublisher publisher) {
        return new ClusterEventEnvelopeListener(publisher);
    }
}
