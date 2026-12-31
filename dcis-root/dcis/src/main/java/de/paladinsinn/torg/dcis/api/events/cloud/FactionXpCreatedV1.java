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
 * The published event {@code dcis.faction-xp.created} (ADR-003, event catalogue). Sent when: Never, because the
 * account of a faction exists with the faction and starts at the balance {@code 0}. The name is reserved.
 * The data is the state of the XP account of a faction after the change.
 *
 * @param data the state of the XP account of a faction; written as the fields of the JSON data.
 * @author klenkes74
 * @since 5.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.faction-xp.created.v1", routingKey = "dcis.faction-xp.created")
public record FactionXpCreatedV1(@JsonUnwrapped FactionXpData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.faction().toString();
    }
}
