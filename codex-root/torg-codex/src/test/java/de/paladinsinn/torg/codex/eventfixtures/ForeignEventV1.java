/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.eventfixtures;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * A registered event type that is no cluster event envelope; outside of the scanned package
 * {@code de.paladinsinn.torg.codex.messaging}, so only the tests that name it register it.
 *
 * @param name a value
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.test.foreign.v1", routingKey = "torg-codex.test.foreign")
public record ForeignEventV1(String name) {
}
