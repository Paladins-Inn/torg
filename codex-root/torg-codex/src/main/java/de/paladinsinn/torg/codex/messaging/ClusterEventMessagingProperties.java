/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Names of the cluster event topology on the broker (ADR-003, amendment 2026-12-15), bound from
 * {@code torg.codex.messaging}. All names derive from one prefix, so several instances (for example production and
 * a development instance) can share one vhost without sharing their cluster events. The bindings in
 * {@code application-messaging.yaml} use the same property.
 *
 * @param prefix name prefix of exchange, stream queue and routing keys; {@code torg-codex} when blank
 */
@ConfigurationProperties(prefix = "torg.codex.messaging")
public record ClusterEventMessagingProperties(String prefix) {

    /** Default prefix. */
    public static final String DEFAULT_PREFIX = "torg-codex";

    public ClusterEventMessagingProperties {
        prefix = prefix == null || prefix.isBlank() ? DEFAULT_PREFIX : prefix.strip();
    }

    /**
     * Returns the exchange the stream queue is bound to.
     *
     * @return {@code <prefix>.events}
     */
    public String exchange() {
        return prefix + ClusterEventMessaging.EXCHANGE_SUFFIX;
    }

    /**
     * Returns the stream queue every replica reads, which is also the binding group.
     *
     * @return {@code <prefix>.cluster-events}
     */
    public String queue() {
        return prefix + ClusterEventMessaging.QUEUE_SUFFIX;
    }

    /**
     * Returns the prefix of the routing keys of the cluster events.
     *
     * @return {@code <prefix>.cluster.}
     */
    public String routingKeyPrefix() {
        return prefix + ClusterEventMessaging.ROUTING_KEY_SUFFIX;
    }
}
