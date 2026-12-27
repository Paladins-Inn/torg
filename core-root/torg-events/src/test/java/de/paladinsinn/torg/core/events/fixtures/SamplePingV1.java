/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.events.fixtures;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * Synthetic cluster event of the system {@code sample}, for the mode {@code broadcast}.
 *
 * @param sequence a number that identifies the ping
 */
@CloudEventType(value = "de.paladinsinn.torg.sample.cluster.ping.v1", routingKey = "sample.cluster.ping")
public record SamplePingV1(int sequence) {
}
