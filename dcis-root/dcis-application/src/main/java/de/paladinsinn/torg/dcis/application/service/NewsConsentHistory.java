/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The legal entries about the consent to the naming of an operative in Core Earth News (ADR-041, ADR-053), in one
 * place. The texts are fixed and hold neither a name nor contact data; the readers of {@code private} entries see them.
 *
 * @author klenkes74
 * @since 4.2.0
 */
final class NewsConsentHistory {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) does not recognise a Lombok constructor.
    private NewsConsentHistory() {
    }

    /**
     * @param operative   the id of the operative.
     * @param change      what happened to the consent.
     * @param declaration the confirmed version of the declaration; the text of an end does not name it.
     * @return the legal entry.
     */
    static EventHistoryEntry entry(final UUID operative, final NewsConsentChange change, final String declaration) {
        return EventHistoryEntry.of(HistoryOwnerType.OPERATIVE, operative, HistoryType.PRIVATE,
                "history.news-consent." + change.name().toLowerCase(Locale.ROOT).replace('_', '-'), false, declaration)
                .asLegal();
    }

    /**
     * The event of a change of the consent alone.
     *
     * @param operative   the operative after the change.
     * @param change      what happened to the consent.
     * @param declaration the version of the declaration.
     * @param actor       the user profile that acts; {@code null} for the system.
     * @return the event.
     */
    static OperativeEvent event(final Operative operative, final NewsConsentChange change, final String declaration,
                                final UUID actor) {
        return new OperativeEvent(DcisChange.UPDATED, operative,
                EventHistory.of(actor, null, entry(operative.getId(), change, declaration)), null, change);
    }

    /**
     * Adds the end of the consent to the event of the change that ends it.
     *
     * @param event  the event of the change.
     * @param before the operative before the change.
     * @param reason why the consent ends.
     * @return the event with the legal entry, or the same event if the operative had no consent.
     */
    static OperativeEvent withEnd(final OperativeEvent event, final Operative before, final NewsConsentChange reason) {
        if (!before.hasNewsConsent()) {
            return event;
        }
        EventHistory history = event.history();
        List<EventHistoryEntry> entries = new ArrayList<>(history.entries());
        entries.add(entry(before.getId(), reason, before.getNewsConsent().declaration()));
        return new OperativeEvent(event.change(), event.operative(),
                new EventHistory(history.actor(), history.text(), entries), event.ownerChange(), reason);
    }
}
