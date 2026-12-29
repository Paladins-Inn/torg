/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.CampaignData;

/**
 * The published event {@code dcis.campaign.updated} (ADR-003, event catalogue).
 *
 * @param data the full state of the campaign after the change; written as the fields of the JSON data.
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.campaign.updated.v1", routingKey = "dcis.campaign.updated")
public record CampaignUpdatedV1(@JsonUnwrapped CampaignData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
