/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.ArbitrationData;

/**
 * The published event {@code dcis.arbitration.updated} (ADR-003, event catalogue). Sent when: An arbitration, its
 * parties, or its arbitration-blocklist change, or it is restored.
 * The data is the full state of an arbitration after the change.
 *
 * @param data the state of an arbitration; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.arbitration.updated.v1", routingKey = "dcis.arbitration.updated")
public record ArbitrationUpdatedV1(@JsonUnwrapped ArbitrationData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
