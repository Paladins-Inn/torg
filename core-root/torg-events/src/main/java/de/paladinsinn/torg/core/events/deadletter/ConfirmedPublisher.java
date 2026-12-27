/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.deadletter;

import java.util.Map;

/** Publishes a message to the broker and returns only after the broker has taken it over. */
@FunctionalInterface
public interface ConfirmedPublisher {

    /**
     * Publishes a persistent message and waits for the confirm of the broker.
     *
     * @param exchange    the exchange
     * @param routingKey  the routing key
     * @param contentType the content type of the body, or {@code null}
     * @param headers     the message headers; only strings, numbers, booleans, and byte arrays
     * @param body        the body
     * @throws DeadLetterPublishException if the broker nacks the message, returns it as unroutable, does not confirm
     *                                    it in time, or cannot be reached
     */
    void publish(String exchange, String routingKey, String contentType, Map<String, Object> headers, byte[] body);
}
