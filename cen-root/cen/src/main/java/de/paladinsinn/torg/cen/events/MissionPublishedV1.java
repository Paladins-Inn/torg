/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The DCIS event {@code dcis.mission.published} (event catalogue, ADR-065).
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.mission.published.v1",
        routingKey = "dcis.mission.published")
public class MissionPublishedV1 extends MissionEvent {
}
