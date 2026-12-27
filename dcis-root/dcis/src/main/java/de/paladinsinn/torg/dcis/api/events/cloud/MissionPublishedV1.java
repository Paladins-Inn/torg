/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.MissionData;

/**
 * The published event {@code dcis.mission.published} (ADR-003, event catalogue). Sent when: A mission becomes
 * published.
 * The data is the full state of a mission after the change.
 *
 * @param data the state of a mission; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.mission.published.v1", routingKey = "dcis.mission.published")
public record MissionPublishedV1(@JsonUnwrapped MissionData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
