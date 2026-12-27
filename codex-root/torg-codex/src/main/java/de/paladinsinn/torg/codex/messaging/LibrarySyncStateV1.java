/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.messaging;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import de.paladinsinn.security.LibrarySyncState;
import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.util.Objects;

/**
 * The cluster event {@link LibrarySyncState} on the wire, version 1 (ADR-003, event catalogue). The data is the JSON of the
 * cluster event itself, the same payload as that of the former adapter.
 *
 * @param event the cluster event
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.cluster.library-sync-state.v1",
        routingKey = "torg-codex.cluster.library-sync-state")
public record LibrarySyncStateV1(@JsonValue LibrarySyncState event)
        implements ClusterEventEnvelope {

    /**
     * Wraps the cluster event.
     *
     * @param event the cluster event, never {@code null}
     */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public LibrarySyncStateV1 {
        Objects.requireNonNull(event, "event");
    }
}
