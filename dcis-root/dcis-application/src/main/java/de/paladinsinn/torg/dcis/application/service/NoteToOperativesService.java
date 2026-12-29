/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidNoteToOperativesException;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesCommand;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesFilter;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesQuery;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesShown;
import de.paladinsinn.torg.dcis.application.port.in.NoteToOperativesVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.NoteToOperativesPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.NoteToOperativesEvent;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.domain.model.NoteToOperativesPolicy;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.Report;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Use cases for reading and changing notes to operatives ({@link NoteToOperativesVisibility}). A note is assigned to
 * a set of factions (tenants, ADR-043); a request that names a faction reaches only the notes assigned to it. Every
 * change writes its history entry after the commit of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class NoteToOperativesService implements NoteToOperativesQuery, NoteToOperativesCommand {
    @NonNull
    private final NoteToOperativesPersistencePort persistence;
    @NonNull
    private final ReportPersistencePort reports;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final NoteToOperativesPolicy policy;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;
    /** The rules of the title image (ADR-042). */
    @NonNull
    private final TitleImages titleImages;

    // ---- reading ----
    /** The current CED of the campaign, the preset of a new object (ADR-062). */
    @NonNull
    private final Supplier<LocalDate> campaignCed;

    @Override
    public Optional<NoteToOperatives> findByIdForRequest(
            final UUID id, final String requestedFaction, final boolean includeDeleted, final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        Optional<NoteToOperatives> result = stored(requestedFaction, id)
                .filter(note -> deleted || !note.isDeleted())
                .flatMap(note -> visible(note, caller, operatives, clock));
        log.debug("Resolved note of the request. note={}, requestedFaction={}, found={}",
                id, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Page<NoteToOperatives> search(
            final String faction, final NoteToOperativesFilter filter, final PageRequest request,
            final OperativeCaller caller) {
        if (!catalog.isKnownFaction(faction)) {
            log.info("Notes not searched: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }
        DeletedEntries.require(filter.includeDeleted(), caller, null);
        OffsetDateTime publishedBefore = null;
        if (!NoteToOperativesVisibility.seesAll(caller)) {
            NoteToOperatives probe = NoteToOperatives.builder().faction(faction).publishDate(OffsetDateTime.MIN)
                    .build();
            if (!NoteToOperativesVisibility.canRead(probe, handledFactions(caller, operatives), caller, clock)) {
                log.info("Notes not searched: the caller handles no operative of the faction. caller={}, faction={}",
                        caller.logId(), faction);
                throw new OperativeAccessDeniedException(caller.logId(), null);
            }
            publishedBefore = OffsetDateTime.now(clock);
        }

        Page<NoteToOperatives> page = persistence.search(faction, filter, publishedBefore, request);
        log.debug("Searched notes. faction={}, publishedBefore={}, page={}/{}, total={}",
                faction, publishedBefore, page.page(), page.totalPages(), page.totalElements());
        return page.map(note -> withVisibleInternalNote(note, caller));
    }

    @Override
    public List<NoteToOperatives> selectableForReport(
            final String faction, final OffsetDateTime date, final OperativeCaller caller) {
        OffsetDateTime at = date == null ? OffsetDateTime.now(clock) : date;
        List<NoteToOperatives> result;
        try {
            result = SelectableEntries.of(request -> search(faction, NoteToOperativesFilter.all(), request, caller),
                    note -> note.isActiveOn(at));
        } catch (OperativeAccessDeniedException notAReader) {
            log.debug("No selectable notes: the caller may not read the notes of the faction. faction={}", faction);
            return List.of();
        }
        log.debug("Listed selectable notes. faction={}, date={}, found={}", faction, at, result.size());
        return result;
    }

    @Override
    public Page<Report> reportsOfNote(
            final UUID note, final String requestedFaction, final boolean includeDeleted, final PageRequest request,
            final OperativeCaller caller) {
        findByIdForRequest(note, requestedFaction, false, caller).orElseThrow(() -> notFound(requestedFaction, note));
        boolean deleted = DeletedEntries.requireOwnOrManager(includeDeleted, caller);
        UUID viewer = MissionVisibility.canManage(caller) ? null : caller.viewer();
        Page<Report> result = reports.findByNote(note, deleted, viewer, request);
        log.debug("Loaded reports of a note. note={}, viewer={}, total={}", note, viewer, result.totalElements());
        if (viewer == null) {
            return result;
        }
        // A commander gets the own deleted reports in the narrow list view (exception of ADR-007): no team, no note.
        return result.map(report -> report.isDeleted() ? report.toBuilder().clearTeam().note(null).build() : report);
    }

    @Override
    public NoteToOperatives newNote(final String faction) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        NoteToOperatives.NoteToOperativesBuilder draft = NoteToOperatives.builder().publishDate(now).start(now)
                .ced(campaignCed.get());
        if (faction != null) {
            draft.faction(faction);
        }
        return draft.build();
    }

    // ---- changing ----

    @Override
    public NoteToOperatives create(final NoteToOperatives note, final String historyEntry,
                                   final OperativeCaller caller) {
        log.debug("Creating note. caller={}", caller.logId());
        authorize(note.getId(), caller);
        NoteToOperatives toSave = note.asNew(clock).withCedOr(campaignCed.get());
        validate(toSave, historyEntry, titleImages.violationsOfAttached(null, toSave.getImageUrl(),
                caller.profileId()));
        NoteToOperatives result = persistence.save(toSave);
        publish(DcisChange.CREATED, result, HistoryOwner.of(toSave), HistoryAction.CREATED, historyEntry, caller);
        log.info("Note created. note={}, caller={}", result.getId(), caller.logId());
        return result;
    }

    @Override
    public NoteToOperatives update(
            final String requestedFaction, final UUID id, final NoteToOperatives changes,
            final NoteToOperativesShown shown, final String historyEntry, final OperativeCaller caller) {
        log.debug("Changing note. note={}, caller={}", id, caller.logId());
        authorize(id, caller);
        NoteToOperatives stored = requireActive(requestedFaction, id);
        if (shown.publishDate() == null || !shown.publishDate().isEqual(stored.getPublishDate())) {
            log.info("Note not changed: another user changed the publish date. note={}", id);
            throw new ConcurrentChangeException(HistoryOwnerType.NOTE_TO_OPERATIVE, id);
        }

        NoteToOperatives toSave = stored.withDetailsOf(changes, clock)
                .withFactions(ShownEntries.merge(stored.getFactions(), shown.factions(), changes.getFactions()), clock);
        validate(toSave, historyEntry, titleImages.violationsOfAttached(stored.getImageUrl(),
                toSave.getImageUrl(), caller.profileId()));
        NoteToOperatives result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(toSave), HistoryAction.MODIFIED, historyEntry, caller);
        // A note has no owner: the image is deleted on behalf of the caller, so only an own upload goes.
        titleImages.dropReplaced(stored.getImageUrl(), toSave.getImageUrl(), caller.profileId());
        log.info("Note changed. note={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public NoteToOperatives assignFactions(
            final String requestedFaction, final UUID id, final Set<String> factions, final OperativeCaller caller) {
        log.debug("Assigning note to factions. note={}, factions={}, caller={}", id, factions, caller.logId());
        authorize(id, caller);
        NoteToOperatives stored = requireActive(requestedFaction, id);
        Set<String> assigned = new LinkedHashSet<>(stored.getFactions());
        assigned.addAll(factions);
        NoteToOperatives toSave = stored.withFactions(assigned, clock);
        validate(toSave, null, List.of());
        NoteToOperatives result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(toSave), HistoryAction.MODIFIED, null, caller);
        log.info("Note assigned to factions. note={}, factions={}, caller={}", id, result.getFactions(),
                caller.logId());
        return result;
    }

    @Override
    public void delete(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Deleting note. note={}, caller={}", id, caller.logId());
        authorize(id, caller);
        Optional<NoteToOperatives> stored = stored(requestedFaction, id).filter(note -> !note.isDeleted());
        if (stored.isEmpty()) {
            log.info("Note not deleted: not found or deleted already. note={}", id);
            return;
        }
        NoteToOperatives saved = persistence.save(stored.get().delete(clock));
        publish(DcisChange.DELETED, saved, HistoryOwner.of(stored.get()), HistoryAction.DELETED, null, caller);
        log.info("Note deleted. note={}, caller={}", id, caller.logId());
    }

    @Override
    public NoteToOperatives restore(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Restoring note. note={}, caller={}", id, caller.logId());
        authorize(id, caller);
        NoteToOperatives stored = stored(requestedFaction, id).orElseThrow(() -> notFound(requestedFaction, id));
        if (!stored.isDeleted()) {
            return stored;
        }
        NoteToOperatives result = persistence.save(stored.restore(clock));
        publish(DcisChange.UPDATED, result, HistoryOwner.of(stored), HistoryAction.RESTORED, null, caller);
        log.info("Note restored. note={}, caller={}", id, caller.logId());
        return result;
    }

    // ---- helpers ----

    /**
     * The note as the caller may see it: empty if the caller may not see it, without internal note if the caller may
     * see the note but not its internal note. Shared with the report use cases, which show the note of a report.
     */
    static Optional<NoteToOperatives> visible(final NoteToOperatives note, final OperativeCaller caller,
                                              final OperativePersistencePort operatives, final Clock clock) {
        if (!NoteToOperativesVisibility.canRead(note, handledFactions(caller, operatives), caller, clock)) {
            return Optional.empty();
        }
        return Optional.of(withVisibleInternalNote(note, caller));
    }

    private static NoteToOperatives withVisibleInternalNote(final NoteToOperatives note,
                                                            final OperativeCaller caller) {
        return NoteToOperativesVisibility.seesAll(caller) ? note : note.toBuilder().internalNote(null).build();
    }

    /** The factions of the active operatives of the caller; none for an anonymous caller or a manager. */
    static Set<String> handledFactions(final OperativeCaller caller, final OperativePersistencePort operatives) {
        if (caller.isAnonymous() || NoteToOperativesVisibility.seesAll(caller)) {
            return Set.of();
        }
        return operatives.findByOwner(caller.viewer()).stream()
                .filter(operative -> !operative.isRetired())
                .map(Operative::getFaction)
                .collect(Collectors.toSet());
    }

    private Optional<NoteToOperatives> stored(final String requestedFaction, final UUID id) {
        return persistence.findById(id).filter(note -> requestedFaction == null
                || (note.isAssignedTo(requestedFaction) && catalog.isKnownFaction(requestedFaction)));
    }

    private NoteToOperatives requireActive(final String requestedFaction, final UUID id) {
        return stored(requestedFaction, id).filter(note -> !note.isDeleted())
                .orElseThrow(() -> notFound(requestedFaction, id));
    }

    private static NoteToOperativesNotFoundException notFound(final String requestedFaction, final UUID id) {
        log.info("Note not found. faction={}, note={}", requestedFaction, id);
        return new NoteToOperativesNotFoundException(requestedFaction, id);
    }

    /** Publishes the domain event of a change; the history entry comes from it (ADR-053). */
    private void publish(
            final DcisChange change, final NoteToOperatives changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new NoteToOperativesEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    private void validate(final NoteToOperatives note, final String historyEntry,
                          final List<Violation> imageViolations) {
        List<Violation> violations = new ArrayList<>(policy.violationsOf(note));
        violations.addAll(imageViolations);
        note.getFactions().stream()
                .filter(faction -> !catalog.isKnownFaction(faction))
                .sorted()
                .forEach(faction -> violations.add(Violation.of("factions", Violation.UNKNOWN_FACTION, faction)));
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Note not saved: data is invalid. note={}, errors={}", note.getId(), violations);
            throw new InvalidNoteToOperativesException(violations);
        }
    }

    private static void authorize(final UUID id, final OperativeCaller caller) {
        if (!NoteToOperativesVisibility.canManage(caller)) {
            log.info("Note change denied: the caller is neither orga nor admin. caller={}, note={}",
                    caller.logId(), id);
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
    }
}
