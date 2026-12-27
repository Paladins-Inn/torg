/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.fixtures;

import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.util.UUID;

/**
 * Synthetic event of the system {@code sample}, version 2, with the routing key of version 1.
 *
 * @param id   the id of the thing
 * @param name the name of the thing
 * @param size the size of the thing
 */
@CloudEventType(value = "de.paladinsinn.torg.sample.thing.created.v2", routingKey = "sample.thing.created")
public record SampleCreatedV2(UUID id, String name, int size) {
}
