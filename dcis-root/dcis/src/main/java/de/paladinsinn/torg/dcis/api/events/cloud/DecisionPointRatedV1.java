/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.DecisionPointData;

/**
 * The published event {@code dcis.decision-point.rated} (ADR-003, event catalogue). Sent when: A decision point is
 * rated, and its awards are booked.
 * The data is the full state of a decision point after the change.
 *
 * @param data the state of a decision point; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.decision-point.rated.v1", routingKey = "dcis.decision-point.rated")
public record DecisionPointRatedV1(@JsonUnwrapped DecisionPointData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
