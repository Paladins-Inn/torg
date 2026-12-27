/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;
import de.paladinsinn.torg.dcis.api.events.cloud.EventData.UserProfileData;

/**
 * The published event {@code dcis.user-profile.deleted} (ADR-003, event catalogue). Sent when: A user profile is
 * deleted. The data is the id of the profile and the name {@code null}.
 *
 * @param data the id of the profile and the name {@code null}; written as the fields of the JSON data.
 * @author klenkes74
 * @since 4.1.0
 */
@CloudEventType(value = "de.paladinsinn.torg.dcis.user-profile.deleted.v1",
        routingKey = "dcis.user-profile.deleted")
public record UserProfileDeletedV1(@JsonUnwrapped UserProfileData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
