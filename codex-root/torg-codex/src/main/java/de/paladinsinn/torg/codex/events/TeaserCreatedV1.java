/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.codex.domain.access.PublicTeaser;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventTimeToLive;
import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.time.Duration;
import java.util.Map;

/**
 * The published event {@code torg-codex.teaser.created} (ADR-003, ADR-019, event catalogue). Sent when: An editor creates
 * an entry that an anonymous reader cannot read at all, in another area than the factions and the cosms. It carries the
 * purchase teaser: the name and the category of the entry and the publications that grant it. The header
 * {@value CatalogAreaHeader#HEADER} names the category.
 *
 * @param data       the teaser; written as the fields of the JSON data.
 * @param timeToLive how long the message may wait in a queue; not part of the data.
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.teaser.created.v1", routingKey = "torg-codex.teaser.created")
public record TeaserCreatedV1(@JsonUnwrapped PublicTeaser data, @JsonIgnore Duration timeToLive)
        implements CloudEventSubject, CloudEventTimeToLive, CatalogAreaHeader {
    @Override
    public String cloudEventSubject() {
        return data.entry().toString();
    }

    @Override
    public Map<String, String> messageHeaders() {
        return Map.of(HEADER, data.category());
    }
}
