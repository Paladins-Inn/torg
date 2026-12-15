/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Objects;

/**
 * Delivers cluster events in-process only, as Spring events (ADR-003, amendment 2026-12-15). Used without the
 * profile {@code messaging}: local development, tests and deployments with a single replica.
 */
public class LocalClusterEventPublisher implements ClusterEventPort {

    private final ApplicationEventPublisher publisher;

    /**
     * Creates the in-process publisher.
     *
     * @param publisher Spring event publisher
     */
    public LocalClusterEventPublisher(final ApplicationEventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher, "publisher");
    }

    @Override
    public void publish(final ClusterEvent event) {
        publisher.publishEvent(Objects.requireNonNull(event, "event"));
    }
}
