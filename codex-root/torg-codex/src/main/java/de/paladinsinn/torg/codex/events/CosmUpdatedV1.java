/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The published event {@code torg-codex.cosm.updated} (ADR-003, event catalogue). Sent when: An editor changes a cosm, or all cosms are sent again.
 *
 * @param data the public state of the cosm; written as the fields of the JSON data.
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.cosm.updated.v1", routingKey = "torg-codex.cosm.updated")
public record CosmUpdatedV1(@JsonUnwrapped CosmData data) implements CloudEventSubject, CatalogAreaHeader {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
