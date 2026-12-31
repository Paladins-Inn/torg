/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.FactionXpData;

/**
 * The published event {@code dcis.faction-xp.updated} (ADR-003, event catalogue). Sent when: A judge, an orga, or an
 * admin sets the XP balance of a faction directly.
 * The data is the state of the XP account of a faction after the change.
 *
 * @param data the state of the XP account of a faction; written as the fields of the JSON data.
 * @author klenkes74
 * @since 5.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.faction-xp.updated.v1", routingKey = "dcis.faction-xp.updated")
public record FactionXpUpdatedV1(@JsonUnwrapped FactionXpData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.faction().toString();
    }
}
