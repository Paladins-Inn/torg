/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.api;

import java.time.Duration;

/**
 * Optional interface of an event class whose messages expire (ADR-003). The publisher writes the value in milliseconds
 * into the AMQP property {@code expiration} of the message. The broker then drops the message from a quorum or classic
 * queue when it has waited there longer than the time to live. The dead letter component of {@code torg-events}
 * acknowledges and drops a message that expired in the queue of a subscription, so it is never retried.
 *
 * <p>A stream queue ignores the time to live: a {@code broadcast} subscription receives the message as long as the
 * stream keeps it. A message that the dead letter component sends to a retry queue no longer carries the time to live,
 * because the broker removes the property when it dead-letters a message.</p>
 *
 * <p>The method name does not follow the bean convention, so Jackson does not write it into the event data.</p>
 */
public interface CloudEventTimeToLive {

    /**
     * Returns how long the message may wait in a queue.
     *
     * @return the time to live, at least one millisecond, or {@code null} if the message does not expire
     */
    Duration timeToLive();
}
