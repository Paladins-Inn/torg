/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPseudonymization;
import de.paladinsinn.torg.dcis.application.port.out.HistoryTextPort;
import de.paladinsinn.torg.dcis.application.port.out.ProfileHistoryPort;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.event.HistoryEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.UserProfileDataEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * The central writer of the history of the DCIS data objects (ADR-053): it turns the history entries of a domain event
 * into stored entries. The adapter of the module {@code dcis} calls it synchronously, in the transaction of the use
 * case that published the event, so the change and its entries commit or fail together, and the history has no gaps.
 *
 * <ul>
 *     <li>Most events carry their entries. The event of an operative that was assigned to another owner carries the
 *     owners, and the recorder derives the entries from them. It takes everything from the event and reads no stored
 *     data.</li>
 *     <li>The texts are English ({@link HistoryTextPort}); the text of the user replaces the default text of the
 *     entries marked {@code replaceable}.</li>
 *     <li>The acting user profile of the event is the creator of every entry; {@code null} writes entries of the
 *     organisation, and so does an entry that asks for no creator.</li>
 *     <li>An entry of a user profile goes into the history of the shared profile of {@code torg-security}
 *     ({@link ProfileHistoryPort}, ADR-064); every other entry into the history of the DCIS. The entry of the changed
 *     profile of a {@link UserProfileDataEvent} is stored as a change of the profile, the others as notes.</li>
 *     <li>An entry that pseudonymizes rewrites the entries of the former owner first (ADR-041).</li>
 * </ul>
 *
 * @author klenkes74
 * @since 4.1.0
 */
@Slf4j
@RequiredArgsConstructor
public class HistoryRecorder {
    @NonNull
    private final HistoryPersistencePort persistence;
    @NonNull
    private final ProfileHistoryPort profiles;
    @NonNull
    private final HistoryTextPort texts;
    @NonNull
    private final Clock clock;

    /**
     * Writes the history entries of the event.
     *
     * @param event the domain event of a use case.
     * @return the stored entries, in the order of the event.
     */
    public List<HistoryEntry> record(final HistoryEvent event) {
        EventHistory history = event.history();
        List<HistoryEntry> result = new ArrayList<>();
        for (EventHistoryEntry requested : entriesOf(event)) {
            HistoryEntry entry = HistoryEntry.of(requested.ownerType(), requested.ownerId(),
                    requested.withoutCreator() ? null : history.actor(), requested.visibility(), textOf(requested, history.text()), clock);
            if (requested.pseudonymizedCreator() != null) {
                int rewritten = persistence.pseudonymize(new HistoryPseudonymization(requested.ownerType(),
                        requested.ownerId(), requested.pseudonymizedCreator(), HistoryEntry.PSEUDONYMIZED_DATA,
                        entry.getCreated()));
                log.debug("Pseudonymized history entries. owner={}, count={}", requested.ownerId(), rewritten);
            }
            result.add(requested.ownerType() == HistoryOwnerType.USER_PROFILE
                    ? appendToProfile(event, entry)
                    : persistence.append(entry));
        }
        log.debug("Recorded history of a domain event. event={}, change={}, entries={}",
                event.getClass().getSimpleName(), event.change(), result.size());
        return result;
    }

    private static List<EventHistoryEntry> entriesOf(final HistoryEvent event) {
        List<EventHistoryEntry> entries = new ArrayList<>(event.history().entries());
        if (event instanceof OperativeEvent changed && changed.ownerChange() != null) {
            entries.addAll(HistoryEntries.ownerAssigned(changed.operative().getId(), changed.ownerChange()));
        }
        return entries;
    }

    /** The entry of the changed profile of a {@link UserProfileDataEvent} is a change of the profile; others notes. */
    private HistoryEntry appendToProfile(final HistoryEvent event, final HistoryEntry entry) {
        return event instanceof UserProfileDataEvent changed && changed.profile().getId().equals(entry.getOwnerId())
                ? profiles.appendChange(entry)
                : profiles.append(entry);
    }

    private String textOf(final EventHistoryEntry entry, final String text) {
        if (entry.replaceable() && text != null && !text.isBlank()) {
            return text.strip();
        }
        Object[] arguments = entry.arguments().stream()
                .map(argument -> argument instanceof HistoryOwnerType type
                        ? texts.text("history.owner." + type.getSlug())
                        : argument)
                .toArray();
        return texts.text(entry.textKey(), arguments);
    }
}
