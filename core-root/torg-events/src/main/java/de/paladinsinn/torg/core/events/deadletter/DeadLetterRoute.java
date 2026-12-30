/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import java.time.Duration;
import java.util.Objects;

/**
 * The names and limits of the dead letter handling of one subscription ({@code retry} of
 * {@code torg.events.subscriptions.<name>}).
 *
 * @param subscription      the name of the subscription, the tag of the metrics
 * @param retryExchange     the direct exchange of the retry queues and the parking queue
 * @param queuePrefix       the prefix of the retry queues and their routing keys; the routing key of retry
 *                          {@code k} is {@code queuePrefix + k}
 * @param retries           the number of retries, that is, the number of delays
 * @param parkingRoutingKey the routing key of the parking queue on the retry exchange
 * @param requeueDelay      how long the consumer waits before it returns a message that it could not republish to
 *                          the dead letter queue
 * @param confirmTimeout    how long the publisher waits for the confirm of the broker
 * @param queue             the queue of the subscription; a message that expired there is dropped, not retried. If
 *                          it is {@code null}, every message is retried.
 */
public record DeadLetterRoute(String subscription, String retryExchange, String queuePrefix, int retries,
                              String parkingRoutingKey, Duration requeueDelay, Duration confirmTimeout,
                              String queue) {

    /**
     * Checks the values.
     *
     * @param subscription      the name of the subscription
     * @param retryExchange     the retry exchange
     * @param queuePrefix       the prefix of the retry routing keys
     * @param retries           the number of retries, at least 1
     * @param parkingRoutingKey the routing key of the parking queue
     * @param requeueDelay      the pause before a message is returned to the dead letter queue
     * @param confirmTimeout    the time to wait for the confirm of the broker
     * @param queue             the queue of the subscription, or {@code null}
     */
    public DeadLetterRoute {
        Objects.requireNonNull(subscription, "subscription");
        Objects.requireNonNull(retryExchange, "retryExchange");
        Objects.requireNonNull(queuePrefix, "queuePrefix");
        Objects.requireNonNull(parkingRoutingKey, "parkingRoutingKey");
        Objects.requireNonNull(requeueDelay, "requeueDelay");
        Objects.requireNonNull(confirmTimeout, "confirmTimeout");
        if (retries < 1) {
            throw new IllegalArgumentException("retries must be at least 1.");
        }
    }

    /**
     * Creates the route without the queue of the subscription: every message is retried, an expired one too.
     *
     * @param subscription      the name of the subscription
     * @param retryExchange     the retry exchange
     * @param queuePrefix       the prefix of the retry routing keys
     * @param retries           the number of retries, at least 1
     * @param parkingRoutingKey the routing key of the parking queue
     * @param requeueDelay      the pause before a message is returned to the dead letter queue
     * @param confirmTimeout    the time to wait for the confirm of the broker
     */
    public DeadLetterRoute(final String subscription, final String retryExchange, final String queuePrefix,
                           final int retries, final String parkingRoutingKey, final Duration requeueDelay,
                           final Duration confirmTimeout) {
        this(subscription, retryExchange, queuePrefix, retries, parkingRoutingKey, requeueDelay, confirmTimeout, null);
    }

    /**
     * Returns the routing key of a retry queue.
     *
     * @param attempt the number of the retry, 1 to {@link #retries()}
     * @return the routing key
     */
    public String retryRoutingKey(final int attempt) {
        return queuePrefix + attempt;
    }
}
