/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * A stored source copy with the times of its events (ADR-065).
 *
 * @param source       the source object.
 * @param received     the time of the last received event.
 * @param consentEnded the time of the event that ended the consent for an operative; {@code null} while the consent
 *                     exists, without a former consent, and for every other kind.
 */
public record SourceRecord(SourceObject source, Instant received, Instant consentEnded) {
    /**
     * Checks the mandatory parts.
     *
     * @param source       the source object.
     * @param received     the time of the last received event.
     * @param consentEnded the time of the end of the consent, or {@code null}.
     */
    public SourceRecord {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(received, "received");
    }

    /**
     * @param source   the source object.
     * @param received the time of the first received event.
     */
    public SourceRecord(final SourceObject source, final Instant received) {
        this(source, received, null);
    }

    /**
     * @param next the state of the next event.
     * @param now  the time of the next event.
     * @return the copy after the next event.
     */
    public SourceRecord next(final SourceObject next, final Instant now) {
        Instant ended = source.isUsable() ? now : consentEnded;
        return new SourceRecord(next, now, next.isUsable() ? null : ended);
    }
}
