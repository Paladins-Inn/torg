/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.application.port.in;

import de.paladinsinn.torg.cen.domain.SourceObject;

/**
 * Driving port of the received DCIS events (ADR-065). Every event of a subscribed kind arrives here as the state of its
 * object; a {@code deleted} event carries the field {@code deleted}.
 */
public interface SourceEventCommand {
    /**
     * Stores the source copy and creates or updates the drafts and notices of its articles. The call is idempotent: a
     * stale or repeated event changes nothing.
     *
     * @param source the state of the DCIS object after the event.
     * @return what the event changed.
     */
    IngestionResult ingest(SourceObject source);

    /**
     * What an event changed.
     */
    enum IngestionResult {
        /** A new source copy; drafts for its factions. */
        CREATED,
        /** A changed source copy; regenerated drafts and notices. */
        UPDATED,
        /** The same state again; nothing changed. */
        DUPLICATE,
        /** An older version than the stored one; nothing changed. */
        STALE
    }
}
