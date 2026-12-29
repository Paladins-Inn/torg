/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.LegalEntryNotWrittenException;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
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
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The central writer of the history of the DCIS data objects (ADR-053): it turns the history entries of a domain event
 * into stored entries. The adapter of the module {@code dcis} calls it synchronously, in the transaction of the use
 * case that published the event.
 *
 * <ul>
 *     <li><b>Legal entries</b> are written at once, in the transaction of the use case. If one cannot be written, the
 *     recorder throws {@link LegalEntryNotWrittenException}, and the change is rolled back: these entries have no
 *     gaps.</li>
 *     <li><b>All other entries</b> wait as {@link PendingHistory} until the change is committed. A failure to write them
 *     never prevents the change.</li>
 *     <li><b>Erasures win.</b> The transaction that stores pending entries reads the state again and locks it. An entry
 *     of an operative that was pseudonymized after the event gets its default text, and so does an entry of a creator whose
 *     user profile was purged; it has no creator then. A purged user profile gets no entry.</li>
 *     <li>Every entry has the time of the event. Entries of one event follow each other by a microsecond, so their order
 *     stays.</li>
 *     <li>Most events carry their entries. The event of an operative that was assigned to another owner carries the
 *     owners, and the recorder derives the entries from them. It takes every fact from the event.</li>
 *     <li>The texts are English ({@link HistoryTextPort}); the text of the user replaces the default text of the
 *     entries marked {@code replaceable}.</li>
 *     <li>The acting user profile of the event is the creator of every entry; {@code null} writes entries of the
 *     organisation, and so does an entry that asks for no creator.</li>
 *     <li>An entry of a user profile goes into the history of the shared profile of {@code torg-security}
 *     ({@link ProfileHistoryPort}, ADR-064); every other entry into the history of the DCIS. The entry of the changed
 *     profile of a {@link UserProfileDataEvent} is stored as a change of the profile, the others as notes.</li>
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
     * Writes the legal entries of the event and prepares the others.
     *
     * @param event the domain event that a use case publishes now.
     * @return the entries to store after the commit of the use case; may have none.
     * @throws LegalEntryNotWrittenException if a legal entry cannot be written; the use case MUST be rolled back.
     */
    public PendingHistory record(final HistoryEvent event) {
        return record(event, () -> null);
    }

    /**
     * Writes the legal entries of the event and prepares the others, like {@link #record(HistoryEvent)}.
     *
     * @param event    the domain event that a use case publishes now.
     * @param revision the revision of the change log that the transaction of the use case writes (ADR-066). It is asked for
     *                 only if the event has a legal entry.
     * @return the entries to store after the commit of the use case; may have none.
     * @throws LegalEntryNotWrittenException if a legal entry cannot be written; the use case MUST be rolled back.
     */
    public PendingHistory record(final HistoryEvent event, final Supplier<Long> revision) {
        Instant time = clock.instant();
        Map<Boolean, List<EventHistoryEntry>> requested = requestedBy(event).stream()
                .collect(Collectors.partitioningBy(EventHistoryEntry::legal));
        List<EventHistoryEntry> legal = requested.get(true);
        if (!legal.isEmpty()) {
            try {
                Long number = revision.get();
                entriesOf(event, legal, time).forEach(entry -> store(event,
                        entry.toBuilder().revision(number).build()));
            } catch (RuntimeException failure) {
                throw new LegalEntryNotWrittenException(legal.getFirst().ownerType(), legal.getFirst().ownerId(),
                        failure);
            }
        }
        return new PendingHistory(this, event, requested.get(false), time.plus(legal.size(), ChronoUnit.MICROS));
    }

    private static List<EventHistoryEntry> requestedBy(final HistoryEvent event) {
        List<EventHistoryEntry> entries = new ArrayList<>(event.history().entries());
        if (event instanceof OperativeEvent changed && changed.ownerChange() != null) {
            entries.addAll(HistoryEntries.ownerAssigned(changed.operative().getId(), changed.ownerChange()));
        }
        return entries;
    }

    /** Builds the entries; the first one has the given time. */
    List<HistoryEntry> entriesOf(final HistoryEvent event, final List<EventHistoryEntry> requested, final Instant time) {
        EventHistory history = event.history();
        List<HistoryEntry> result = new ArrayList<>();
        for (EventHistoryEntry entry : requested) {
            result.add(HistoryEntry.of(entry.ownerType(), entry.ownerId(),
                    entry.withoutCreator() ? null : history.actor(), entry.visibility(),
                    hasUserText(event, entry) ? history.text().strip() : textOf(entry),
                    time.plus(result.size(), ChronoUnit.MICROS).atOffset(ZoneOffset.UTC)).toBuilder()
                    .legal(entry.legal()).build());
        }
        return result;
    }

    /** Whether the entry has the text that the user entered instead of its default text. */
    static boolean hasUserText(final HistoryEvent event, final EventHistoryEntry entry) {
        String text = event.history().text();
        return entry.replaceable() && text != null && !text.isBlank();
    }

    /**
     * Stores the pending entries as far as the erasures since the event allow it. The locks hold until the end of the
     * transaction: a deletion or a purge that starts now waits and then finds the entries.
     */
    List<HistoryEntry> storeAll(final HistoryEvent event, final List<EventHistoryEntry> requested,
                                final List<HistoryEntry> entries, final boolean defaultTexts) {
        // First the profiles, then the operative: the purge locks them in the same order.
        Set<UUID> purged = purgedProfiles(entries);
        boolean erased = defaultTexts || erasedSince(event, requested);
        List<HistoryEntry> result = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            HistoryEntry entry = entries.get(i);
            if (entry.getOwnerType() == HistoryOwnerType.USER_PROFILE && purged.contains(entry.getOwnerId())) {
                log.debug("No history entry for a purged user profile. profile={}", entry.getOwnerId());
                continue;
            }
            boolean withoutCreator = entry.getCreator() != null && purged.contains(entry.getCreator());
            if (withoutCreator || erased) {
                entry = entry.toBuilder().creator(withoutCreator ? null : entry.getCreator())
                        .data(textOf(requested.get(i))).build();
            }
            result.add(store(event, entry));
        }
        return result;
    }

    private Set<UUID> purgedProfiles(final List<HistoryEntry> entries) {
        Set<UUID> profiles = new TreeSet<>();
        for (HistoryEntry entry : entries) {
            if (entry.getCreator() != null) {
                profiles.add(entry.getCreator());
            }
            if (entry.getOwnerType() == HistoryOwnerType.USER_PROFILE) {
                profiles.add(entry.getOwnerId());
            }
        }
        return profiles.isEmpty() ? Set.of() : persistence.lockProfiles(profiles);
    }

    private boolean erasedSince(final HistoryEvent event, final List<EventHistoryEntry> requested) {
        return event instanceof OperativeEvent changed && requested.stream().anyMatch(entry -> hasUserText(event, entry))
                && persistence.lockErasedOperative(changed.operative().getId(), changed.operative().getVersion());
    }

    /** Stores an entry. The entry of the changed profile of a {@link UserProfileDataEvent} is a change; others notes. */
    HistoryEntry store(final HistoryEvent event, final HistoryEntry entry) {
        log.debug("Recording history of a domain event. event={}, change={}, owner={}", event.getClass().getSimpleName(),
                event.change(), entry.getOwnerId());
        if (entry.getOwnerType() != HistoryOwnerType.USER_PROFILE) {
            return persistence.append(entry);
        }
        return event instanceof UserProfileDataEvent changed && changed.profile().getId().equals(entry.getOwnerId())
                ? profiles.appendChange(entry)
                : profiles.append(entry);
    }

    /** The default text of the entry. */
    private String textOf(final EventHistoryEntry entry) {
        Object[] arguments = entry.arguments().stream()
                .map(argument -> argument instanceof HistoryOwnerType type
                        ? texts.text("history.owner." + type.getSlug())
                        : argument)
                .toArray();
        return texts.text(entry.textKey(), arguments);
    }
}
