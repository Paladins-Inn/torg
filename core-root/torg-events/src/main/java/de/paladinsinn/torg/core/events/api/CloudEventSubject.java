/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.api;

/**
 * Optional interface of an event class that names the object of the event (ADR-003). The publisher writes the value
 * into the CloudEvent attribute {@code subject}, so consumers and filters can select events without reading the data.
 * Events of the Torg systems return the UUID of the object as a string.
 *
 * <p>The method name does not follow the bean convention, so Jackson does not write it into the event data.</p>
 */
public interface CloudEventSubject {

    /**
     * Returns the subject of the event.
     *
     * @return the id of the object of the event, or {@code null} if the event has no object
     */
    String cloudEventSubject();
}
