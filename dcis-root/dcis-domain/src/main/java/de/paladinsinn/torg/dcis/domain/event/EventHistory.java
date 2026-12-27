/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.event;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * What the history of the DCIS needs from a domain event (ADR-053): the acting user profile, the optional text of the
 * user, and one entry per data object that takes part in the use case. The central history recorder writes the
 * entries synchronously, in the transaction of the use case. These fields are never part of a published CloudEvent.
 *
 * @param actor   the user profile that acts and becomes the creator of the entries; {@code null} for the
 *                organisation, an automatic step, or a pseudonymization by the former owner.
 * @param text    the text the user entered ({@code historyEntry} of the commands); {@code null} or blank selects the
 *                default texts. It replaces only the texts of the entries marked {@code replaceable}.
 * @param entries the entries to write, in this order.
 * @author klenkes74
 * @since 4.1.0
 */
public record EventHistory(UUID actor, String text, List<EventHistoryEntry> entries) {
    /**
     * Copies the entries.
     *
     * @param actor   the acting user profile.
     * @param text    the text of the user.
     * @param entries the entries.
     */
    public EventHistory {
        entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
    }

    /**
     * @param actor   the acting user profile; {@code null} for the organisation.
     * @param text    the text of the user; {@code null} for the default texts.
     * @param entries the entries.
     * @return the history of the event.
     */
    public static EventHistory of(final UUID actor, final String text, final EventHistoryEntry... entries) {
        return new EventHistory(actor, text, List.of(entries));
    }
}
