/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import de.paladinsinn.security.LibrarySyncCancelRequested;
import de.paladinsinn.security.LibrarySyncInterrupted;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.torg.codex.application.port.out.ClusterEvent;
import de.paladinsinn.torg.codex.web.notification.NotificationChannelCleared;
import de.paladinsinn.torg.codex.web.notification.NotificationChannelRegistered;
import de.paladinsinn.torg.codex.web.notification.NotificationEnqueued;
import de.paladinsinn.torg.codex.web.notification.NotificationsAcknowledged;

/**
 * A cluster event in the form that {@code torg-events} sends and receives (ADR-003). The cluster events live in the
 * application layer, which does not depend on {@code torg-events}, so this adapter wraps each of them in a record with
 * {@code @CloudEventType}. The record writes and reads the JSON of the wrapped event unchanged.
 */
public sealed interface ClusterEventEnvelope permits LibrarySyncStateV1, LibrarySyncCancelRequestedV1,
        LibrarySyncInterruptedV1, NotificationEnqueuedV1, NotificationsAcknowledgedV1,
        NotificationChannelRegisteredV1, NotificationChannelClearedV1 {

    /**
     * Returns the wrapped cluster event.
     *
     * @return the cluster event
     */
    ClusterEvent event();

    /**
     * Wraps a cluster event.
     *
     * @param event the cluster event
     * @return its envelope
     * @throws IllegalArgumentException if the event has no envelope (no entry in the event catalogue)
     */
    static ClusterEventEnvelope wrap(final ClusterEvent event) {
        return switch (event) {
            case LibrarySyncState state -> new LibrarySyncStateV1(state);
            case LibrarySyncCancelRequested cancel -> new LibrarySyncCancelRequestedV1(cancel);
            case LibrarySyncInterrupted interrupted -> new LibrarySyncInterruptedV1(interrupted);
            case NotificationEnqueued enqueued -> new NotificationEnqueuedV1(enqueued);
            case NotificationsAcknowledged acknowledged -> new NotificationsAcknowledgedV1(acknowledged);
            case NotificationChannelRegistered registered -> new NotificationChannelRegisteredV1(registered);
            case NotificationChannelCleared cleared -> new NotificationChannelClearedV1(cleared);
            default -> throw new IllegalArgumentException(
                    event.getClass().getName() + " is no cluster event of the event catalogue.");
        };
    }
}
