/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.events.cloud;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventType;

/**
 * The published event {@code cen.article.released} (ADR-003, ADR-065, event catalogue).
 *
 * <p>Sent when: An article is released, for the first time or again after a withdrawal.</p>
 *
 * @param data the data; written as the fields of the JSON data.
 */
@CloudEventType(value = "de.paladinsinn.torg.cen.article.released.v1", routingKey = "cen.article.released")
public record ArticleReleasedV1(@JsonUnwrapped ArticleData data) implements CloudEventSubject {
    @Override
    public String cloudEventSubject() {
        return data.id().toString();
    }
}
