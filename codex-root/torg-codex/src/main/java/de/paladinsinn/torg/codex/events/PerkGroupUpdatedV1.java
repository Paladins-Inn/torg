/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import de.paladinsinn.torg.codex.domain.access.PublicPerkGroup;
import de.paladinsinn.torg.core.events.api.CloudEventType;

import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * The published event {@code torg-codex.perk-group.updated} (ADR-003, event catalogue). Sent when: An editor changes
 * the perk group, a save of another entry changes it, or all entries are sent again.
 *
 * @param revision   the revision, which grows with every change; a repeated event keeps it.
 * @param deleted    the time of the deletion, or {@code null}.
 * @param data       what an anonymous reader sees of the perk group; written as the fields of the JSON data.
 * @param timeToLive how long the message may wait in a queue; not part of the data.
 */
@CloudEventType(value = "de.paladinsinn.torg.codex.perk-group.updated.v1", routingKey = "torg-codex.perk-group.updated")
public record PerkGroupUpdatedV1(long revision, OffsetDateTime deleted, @JsonUnwrapped PublicPerkGroup data,
        @JsonIgnore Duration timeToLive) implements CatalogEntryEvent {
}
