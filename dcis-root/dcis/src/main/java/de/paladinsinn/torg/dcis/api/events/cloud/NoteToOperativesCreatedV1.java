/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.NoteToOperativesData;

/**
 * The published event {@code dcis.note-to-operatives.created} (ADR-003, event catalogue). Sent when: A note to
 * operatives is created.
 * The data is the full state of a note to operatives after the change.
 *
 * @param data the state of a note to operatives; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.note-to-operatives.created.v1", routingKey = "dcis.note-to-operatives.created")
public record NoteToOperativesCreatedV1(@JsonUnwrapped NoteToOperativesData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
