/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.FactionData;

/**
 * The published event {@code dcis.faction.updated} (ADR-003, event catalogue). Sent when: A faction is changed,
 * restored, or withdrawn, also when the DCIS takes the change over from the Torg Codex.
 * The data is the full public state of a faction after the change.
 *
 * @param data the state of a faction; written as the fields of the JSON data.
 * @author klenkes74
 * @since 5.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.faction.updated.v1", routingKey = "dcis.faction.updated")
public record FactionUpdatedV1(@JsonUnwrapped FactionData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
