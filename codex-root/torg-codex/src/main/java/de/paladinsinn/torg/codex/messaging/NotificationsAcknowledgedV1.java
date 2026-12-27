/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import de.paladinsinn.torg.codex.web.notification.NotificationsAcknowledged;
import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.util.Objects;

/**
 * The cluster event {@link NotificationsAcknowledged} on the wire, version 1 (ADR-003, event catalogue). The data is the JSON of the
 * cluster event itself, the same payload as that of the former adapter.
 *
 * @param event the cluster event
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.cluster.notifications-acknowledged.v1",
        routingKey = "torg-codex.cluster.notifications-acknowledged")
public record NotificationsAcknowledgedV1(@JsonValue NotificationsAcknowledged event)
        implements ClusterEventEnvelope {

    /**
     * Wraps the cluster event.
     *
     * @param event the cluster event, never {@code null}
     */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public NotificationsAcknowledgedV1 {
        Objects.requireNonNull(event, "event");
    }
}
