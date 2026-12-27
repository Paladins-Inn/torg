/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.BriefingData;

/**
 * The published event {@code dcis.briefing.registration-changed} (ADR-003, event catalogue). Sent when: An operative
 * is registered, confirmed, declined, or removed.
 * The data is the full state of a briefing after the change.
 *
 * @param data the state of a briefing; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.briefing.registration-changed.v1", routingKey = "dcis.briefing.registration-changed")
public record BriefingRegistrationChangedV1(@JsonUnwrapped BriefingData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
