/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.events;

import de.paladinsinn.torg.codex.domain.access.PublicEntry;
import de.paladinsinn.torg.core.events.api.CloudEventSubject;
import de.paladinsinn.torg.core.events.api.CloudEventTimeToLive;

import java.time.OffsetDateTime;

/**
 * A published event of a catalog entry besides the factions and the cosms (ADR-003, event catalogue). Its data is the
 * allow-list record of the area with the revision and the time of the deletion. The message expires after its time to
 * live ({@code torg.codex.events.ttl}) and carries the header {@value CatalogAreaHeader#HEADER}.
 */
public interface CatalogEntryEvent extends CloudEventSubject, CloudEventTimeToLive, CatalogAreaHeader {

    /**
     * Returns the revision of the entry.
     *
     * @return the revision, which grows with every change
     */
    long revision();

    /**
     * Returns the time of the deletion.
     *
     * @return the time, or {@code null} for every event except {@code deleted}
     */
    OffsetDateTime deleted();

    /**
     * Returns what an anonymous reader sees of the entry.
     *
     * @return the allow-list record of the area
     */
    PublicEntry data();

    @Override
    default String cloudEventSubject() {
        return data().id().toString();
    }
}
