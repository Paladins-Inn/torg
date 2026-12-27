/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * A stored source object with the time of its last received event (ADR-065).
 *
 * @param source   the source object.
 * @param received the time of the last received event; the retention of the source copies counts from it.
 */
public record SourceRecord(SourceObject source, Instant received) {
    /**
     * Checks the mandatory parts.
     *
     * @param source   the source object.
     * @param received the time of the last received event.
     */
    public SourceRecord {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(received, "received");
    }
}
