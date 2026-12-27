/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Assertions on the history events that the use cases publish (ADR-053): no use case skips its event, and the event
 * carries the change, the acting user profile, the text of the user, and the entries.
 */
final class EventAsserts {
    private EventAsserts() {
        // helpers
    }

    /**
     * Checks the kind of change, the actor, the text, and the history entries of an event.
     *
     * @param event   the published event.
     * @param change  the expected kind of change.
     * @param actor   the expected acting user profile; {@code null} for the organisation.
     * @param text    the expected text of the user; {@code null} for none.
     * @param entries the expected entries, in order.
     * @param <T>     the type of the event.
     * @return the event, so that the test can check its state object.
     */
    static <T extends HistoryEvent> T assertEvent(
            final T event, final DcisChange change, final UUID actor, final String text,
            final EventHistoryEntry... entries) {
        assertThat(event.change()).as("change of %s", event).isEqualTo(change);
        assertThat(event.history().actor()).as("actor of %s", event).isEqualTo(actor);
        assertThat(event.history().text()).as("text of %s", event).isEqualTo(text);
        assertThat(event.history().entries()).as("entries of %s", event).containsExactly(entries);
        return event;
    }
}
