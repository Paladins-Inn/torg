/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.DebriefData;

/**
 * The published event {@code dcis.debrief.updated} (ADR-003, event catalogue). Sent when: A debrief is changed or
 * restored.
 * The data is the full state of a debrief after the change.
 *
 * @param data the state of a debrief; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.debrief.updated.v1", routingKey = "dcis.debrief.updated")
public record DebriefUpdatedV1(@JsonUnwrapped DebriefData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
