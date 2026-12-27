/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.publisher;

import de.paladinsinn.torg.core.events.api.EventSender;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Objects;

/**
 * Publishes events as local Spring events only (ADR-003). Used without the broker: local development, tests, and
 * deployments with a single replica.
 */
public class LocalEventSender implements EventSender {
    private final ApplicationEventPublisher publisher;

    /**
     * Creates the sender.
     *
     * @param publisher the Spring event publisher
     */
    public LocalEventSender(final ApplicationEventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher, "publisher");
    }

    @Override
    public void send(final Object event) {
        publisher.publishEvent(Objects.requireNonNull(event, "event"));
    }
}
