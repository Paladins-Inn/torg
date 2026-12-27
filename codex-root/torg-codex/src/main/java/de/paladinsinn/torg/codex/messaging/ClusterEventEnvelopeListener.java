/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;

/**
 * Unwraps a received cluster event envelope and republishes the cluster event as a local Spring event (ADR-003), so
 * the consumers stay the same {@code @EventListener} methods of the cluster events. The listener runs synchronously
 * in the thread of the {@code torg-events} consumer, so the cleared security context of the consumer applies, and a
 * failing listener is logged by the consumer.
 */
@RequiredArgsConstructor
public class ClusterEventEnvelopeListener {

    @NonNull
    private final ApplicationEventPublisher publisher;

    /**
     * Republishes the wrapped cluster event.
     *
     * @param envelope the received envelope
     */
    @EventListener
    public void on(final ClusterEventEnvelope envelope) {
        publisher.publishEvent(envelope.event());
    }
}
