/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The DCIS event {@code dcis.decision-point.deleted} (event catalogue, ADR-065).
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.decision-point.deleted.v1",
        routingKey = "dcis.decision-point.deleted")
public class DecisionPointDeletedV1 extends DecisionPointEvent {
}
