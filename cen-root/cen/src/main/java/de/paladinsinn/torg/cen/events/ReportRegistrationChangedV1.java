/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events;

import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The DCIS event {@code dcis.report.registration-changed} (event catalogue, ADR-065).
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.report.registration-changed.v1",
        routingKey = "dcis.report.registration-changed")
public class ReportRegistrationChangedV1 extends ReportEvent {
}
