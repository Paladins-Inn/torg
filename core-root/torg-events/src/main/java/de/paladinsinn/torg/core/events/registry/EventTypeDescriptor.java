/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.registry;

import java.util.Objects;

/**
 * One registered event type (ADR-003).
 *
 * @param javaType   the event class
 * @param type       the CloudEvent type
 * @param routingKey the routing key
 */
public record EventTypeDescriptor(Class<?> javaType, String type, String routingKey) {

    /**
     * Checks the values.
     *
     * @param javaType   the event class
     * @param type       the CloudEvent type
     * @param routingKey the routing key
     */
    public EventTypeDescriptor {
        Objects.requireNonNull(javaType, "javaType");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(routingKey, "routingKey");
    }
}
