/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.application.port.out.ClusterEventPort;
import de.paladinsinn.torg.core.events.api.EventSender;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.Objects;

/**
 * Publishes the cluster events through {@code torg-events} (ADR-003). With the broker, {@link EventSender} sends the
 * event only to the exchange {@code torg-codex.events}; the {@code broadcast} subscription {@code cluster-events}
 * brings it back to every replica, this one included, and {@link ClusterEventEnvelopeListener} republishes it as a
 * local Spring event. Without the broker, {@link EventSender} publishes the envelope locally at once, with the same
 * result. Sending never throws because of the broker: a failure is logged and counted by {@code torg-events}, and the
 * event is lost. State events are repeated by the heartbeat.
 */
@RequiredArgsConstructor
public class CloudEventClusterEventPublisher implements ClusterEventPort {

    @NonNull
    private final EventSender sender;

    @Override
    public void publish(final ClusterEvent event) {
        sender.send(ClusterEventEnvelope.wrap(Objects.requireNonNull(event, "event")));
    }
}
