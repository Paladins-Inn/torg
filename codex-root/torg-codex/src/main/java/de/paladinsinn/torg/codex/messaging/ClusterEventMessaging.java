/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

/**
 * Names shared by the publisher, the consumer and the binding configuration of the cluster events (ADR-003,
 * amendment 2026-12-15). The topology itself (exchange, stream queue, binding) is created by the Helm chart.
 */
public final class ClusterEventMessaging {

    /** Suffix of the exchange name ({@code <prefix>.events}). */
    public static final String EXCHANGE_SUFFIX = ".events";
    /** Suffix of the stream queue name, which is also the binding group ({@code <prefix>.cluster-events}). */
    public static final String QUEUE_SUFFIX = ".cluster-events";
    /** Output binding used with {@code StreamBridge}. */
    public static final String OUTPUT_BINDING = "cluster-events-out";
    /** Header with the fully qualified class name of the event. */
    public static final String TYPE_HEADER = "clusterEventType";
    /** Header evaluated by the producer's {@code routing-key-expression}. */
    public static final String ROUTING_KEY_HEADER = "clusterEventRoutingKey";
    /** Suffix of the routing key prefix; the binding of the stream queue is {@code <prefix>.cluster.#}. */
    public static final String ROUTING_KEY_SUFFIX = ".cluster.";
    /** Only classes below this package are accepted as cluster events. */
    public static final String ACCEPTED_PACKAGE = "de.paladinsinn.";

    private ClusterEventMessaging() {
    }
}
