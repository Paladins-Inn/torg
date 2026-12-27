/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.fixtures;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * Synthetic event of the foreign system {@code other}.
 *
 * @param text a text
 */
@CloudEventType(value = "de.paladinsinn.torg.other.thing.updated.v1", routingKey = "other.thing.updated")
public record OtherUpdatedV1(String text) {
}
