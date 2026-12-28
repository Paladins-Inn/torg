/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.OperativeData;

/**
 * The published event {@code dcis.operative.updated} (ADR-003, event catalogue). Sent when: An operative is changed,
 * reactivated, given another owner, or pseudonymized, or its consent to the naming in Core Earth News begins or ends; the
 * DCIS sends the event of a changed consent several times (ADR-041).
 * The data is the full state of an operative after the change.
 *
 * @param data the state of an operative; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.operative.updated.v1", routingKey = "dcis.operative.updated")
public record OperativeUpdatedV1(@JsonUnwrapped OperativeData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
