/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.event;

import java.util.Map;

public record DomainEvent<T>(String type, T payload, Map<String, Object> metadata) {

    /**
     * Creates an event without metadata.
     *
     * @param type the event type
     * @param payload the event payload
     */
    public DomainEvent(String type, T payload) {
        this(type, payload, Map.of());
    }
}
