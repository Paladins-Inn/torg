/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The DCIS event {@code dcis.briefing.registration-changed} (event catalogue, ADR-065).
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.briefing.registration-changed.v1",
        routingKey = "dcis.briefing.registration-changed")
public class BriefingRegistrationChangedV1 extends BriefingEvent {
}
