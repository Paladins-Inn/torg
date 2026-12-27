/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.fixtures;

import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.util.UUID;

/**
 * Synthetic event of the system {@code sample}, version 1.
 *
 * @param id   the id of the thing
 * @param name the name of the thing
 */
@CloudEventType(value = "de.paladinsinn.torg.sample.thing.created.v1", routingKey = "sample.thing.created")
public record SampleCreatedV1(UUID id, String name) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return id == null ? null : id.toString();
    }
}
