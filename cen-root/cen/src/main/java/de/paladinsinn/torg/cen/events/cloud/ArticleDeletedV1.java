/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The published event {@code cen.article.deleted} (ADR-003, ADR-065, event catalogue).
 *
 * <p>Sent when: An article that was released at least once is deleted.</p>
 *
 * @param data the data; written as the fields of the JSON data.
 */
@CloudEventType(value = "de.paladinsinn.torg.cen.article.deleted.v1", routingKey = "cen.article.deleted")
public record ArticleDeletedV1(@JsonUnwrapped ArticleKeyData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
