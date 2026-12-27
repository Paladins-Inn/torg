/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The DCIS event {@code dcis.operative.created} (event catalogue, ADR-065).
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.operative.created.v1",
        routingKey = "dcis.operative.created")
public class OperativeCreatedV1 extends OperativeEvent {
}
