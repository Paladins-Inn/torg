/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The published event {@code cen.article.updated} (ADR-003, ADR-065, event catalogue).
 *
 * <p>Sent when: A released article changes in a way that a reader
 * sees, through an editor or an event of the DCIS.</p>
 *
 * @param data the data; written as the fields of the JSON data.
 */
@CloudEventType(value = "de.paladinsinn.torg.cen.article.updated.v1", routingKey = "cen.article.updated")
public record ArticleUpdatedV1(@JsonUnwrapped ArticleData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
