/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.BriefingNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.BriefingVisibility;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefCommand;
import de.paladinsinn.torg.dcis.application.port.in.DebriefExistsException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefFilter;
import de.paladinsinn.torg.dcis.application.port.in.DebriefNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.DebriefQuery;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidDebriefException;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.DebriefEvent;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.DebriefPolicy;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeParticipant;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Use cases for reading and changing debriefs ({@link BriefingVisibility}). A debrief inherits the faction (tenant,
 * ADR-043) of its briefing; it has no faction of its own. Every change writes its history entry after the commit of
 * the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public class DebriefService implements DebriefQuery, DebriefCommand {
    @NonNull
    private final DebriefPersistencePort persistence;
    @NonNull
    private final BriefingPersistencePort briefings;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final DebriefPolicy policy;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    // ---- reading ----
    /** The current CED of the campaign, the preset of a new object (ADR-062). */
    @NonNull
    private final Supplier<LocalDate> campaignCed;

    @Override
    public Optional<Debrief> findByIdForRequest(
            final UUID id, final String requestedFaction, final boolean includeDeleted, final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        Optional<Debrief> result = persistence.findById(id)
                .filter(debrief -> deleted || !debrief.isDeleted())
                .flatMap(debrief -> readable(debrief, requestedFaction, caller));
        log.debug("Resolved debrief of the request. debrief={}, requestedFaction={}, found={}",
                id, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Optional<Debrief> findByBriefing(
            final UUID briefing, final String requestedFaction, final OperativeCaller caller) {
        Optional<Debrief> result = persistence.findByBriefing(briefing)
                .filter(debrief -> !debrief.isDeleted())
                .flatMap(debrief -> readable(debrief, requestedFaction, caller));
        log.debug("Resolved debrief of a briefing. briefing={}, requestedFaction={}, found={}",
                briefing, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Page<Debrief> search(
            final String faction, final DebriefFilter filter, final PageRequest request,
            final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            log.info("Debriefs not searched: the caller is anonymous.");
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        if (!catalog.isKnownFaction(faction)) {
            log.info("Debriefs not searched: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }
        DeletedEntries.requireOwnOrManager(filter.includeDeleted(), caller);
        UUID viewer = MissionVisibility.canManage(caller) ? null : caller.viewer();
        Page<Debrief> result = persistence.search(faction, filter, viewer, request);
        log.debug("Searched debriefs. faction={}, viewer={}, page={}/{}, total={}",
                faction, viewer, result.page(), result.totalPages(), result.totalElements());
        // The narrow list view of a deleted debrief for the commander of its briefing (exception of ADR-007): no team
        // and no description.
        return result.map(debrief -> viewer != null && debrief.isDeleted()
                ? debrief.toBuilder().clearTeam().description(null).build()
                : debrief);
    }

    // ---- changing ----

    @Override
    public Debrief create(
            final String requestedFaction, final UUID briefing, final Debrief debrief, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Creating debrief. briefing={}, caller={}", briefing, caller.logId());
        Briefing stored = briefingOf(briefing, requestedFaction).filter(found -> !found.isDeleted())
                .orElseThrow(() -> {
                    log.info("Debrief not created: briefing not found. faction={}, briefing={}",
                            requestedFaction, briefing);
                    return new BriefingNotFoundException(requestedFaction, briefing);
                });
        authorizeEdit(stored, debrief.getId(), caller);
        if (persistence.findByBriefing(briefing).isPresent()) {
            log.info("Debrief not created: the briefing has a debrief already. briefing={}", briefing);
            throw new DebriefExistsException(briefing);
        }

        Debrief toSave = debrief.asNewFor(briefing, clock).withCedOr(stored.getCed()).withCedOr(campaignCed.get());
        validate(toSave, stored, historyEntry);
        Debrief result = persistence.save(toSave);
        publish(DcisChange.CREATED, result, HistoryOwner.of(toSave, stored), HistoryAction.CREATED, historyEntry, caller);
        log.info("Debrief created. debrief={}, briefing={}, caller={}", result.getId(), briefing, caller.logId());
        return result;
    }

    @Override
    public Debrief update(
            final String requestedFaction, final UUID id, final Debrief changes, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Changing debrief. debrief={}, caller={}", id, caller.logId());
        Stored stored = stored(requestedFaction, id).filter(found -> !found.debrief().isDeleted())
                .orElseThrow(() -> notFound(requestedFaction, id));
        authorizeEdit(stored.briefing(), id, caller);
        Integer version = stored.debrief().getVersion();
        if (changes.getVersion() != null && !changes.getVersion().equals(version)) {
            log.info("Debrief not changed: changed by another user. debrief={}, expected={}, actual={}",
                    id, changes.getVersion(), version);
            throw new ConcurrentChangeException(HistoryOwnerType.DEBRIEF, id, changes.getVersion(), version);
        }

        Debrief toSave = stored.debrief().withDetailsOf(changes, clock);
        validate(toSave, stored.briefing(), historyEntry);
        Debrief result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(toSave, stored.briefing()), HistoryAction.MODIFIED,
                historyEntry, caller);
        log.info("Debrief changed. debrief={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public void delete(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Deleting debrief. debrief={}, caller={}", id, caller.logId());
        Optional<Stored> stored = stored(requestedFaction, id);
        if (stored.isEmpty()) {
            log.info("Debrief not deleted: not found. debrief={}", id);
            return;
        }
        authorizeEdit(stored.get().briefing(), id, caller);
        if (stored.get().debrief().isDeleted()) {
            return;
        }

        Debrief saved = persistence.save(stored.get().debrief().delete(clock));
        publish(DcisChange.DELETED, saved, HistoryOwner.of(stored.get().debrief(), stored.get().briefing()),
                HistoryAction.DELETED, null, caller);
        log.info("Debrief deleted. debrief={}, caller={}", id, caller.logId());
    }

    @Override
    public Debrief restore(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Restoring debrief. debrief={}, caller={}", id, caller.logId());
        Stored stored = stored(requestedFaction, id).orElseThrow(() -> notFound(requestedFaction, id));
        authorizeEdit(stored.briefing(), id, caller);
        if (!stored.debrief().isDeleted()) {
            return stored.debrief();
        }

        Debrief result = persistence.save(stored.debrief().restore(clock));
        publish(DcisChange.UPDATED, result, HistoryOwner.of(stored.debrief(), stored.briefing()),
                HistoryAction.RESTORED, null, caller);
        log.info("Debrief restored. debrief={}, caller={}", id, caller.logId());
        return result;
    }

    // ---- helpers ----

    /**
     * A stored debrief together with its briefing.
     *
     * @param debrief  the debrief.
     * @param briefing the briefing of the debrief.
     */
    private record Stored(Debrief debrief, Briefing briefing) {
    }

    private Optional<Stored> stored(final String requestedFaction, final UUID id) {
        return persistence.findById(id)
                .flatMap(debrief -> briefingOf(debrief.getBriefing(), requestedFaction)
                        .map(briefing -> new Stored(debrief, briefing)));
    }

    /** The briefing, deleted ones included; empty for an unknown faction or another faction of the request. */
    private Optional<Briefing> briefingOf(final UUID briefing, final String requestedFaction) {
        return briefings.findById(briefing)
                .filter(found -> catalog.isKnownFaction(found.getFaction()))
                .filter(found -> requestedFaction == null || requestedFaction.equals(found.getFaction()));
    }

    /**
     * The debrief if the caller may read it, with only the personal ratings that the caller may see
     * ({@link BriefingVisibility#canReadRating}): the commander and the managers see every entry, a handler the entries
     * of the own operatives.
     */
    private Optional<Debrief> readable(final Debrief debrief, final String requestedFaction,
                                       final OperativeCaller caller) {
        return briefingOf(debrief.getBriefing(), requestedFaction)
                .filter(briefing -> BriefingVisibility.canReadDebrief(briefing, handlesOperator(briefing, caller),
                        caller))
                .map(briefing -> withReadableRatings(debrief, briefing, caller));
    }

    private Debrief withReadableRatings(final Debrief debrief, final Briefing briefing, final OperativeCaller caller) {
        if (BriefingVisibility.canEdit(briefing, caller)) {
            return debrief;
        }
        Set<UUID> owned = operatives.findByIds(debrief.getTeam().stream().map(OperativeDebrief::getOperative).toList())
                .stream()
                .filter(operative -> caller.owns(operative.getOwner()))
                .map(Operative::getId)
                .collect(Collectors.toSet());
        List<OperativeDebrief> readable = debrief.getTeam().stream()
                .filter(entry -> confirmed(briefing, entry.getOperative()))
                .filter(entry -> BriefingVisibility.canReadRating(briefing, owned.contains(entry.getOperative()), caller))
                .toList();
        log.debug("Filtered the personal ratings of a debrief. debrief={}, shown={}, total={}", debrief.getId(),
                readable.size(), debrief.getTeam().size());
        return debrief.toBuilder().clearTeam().team(readable).build();
    }

    /** {@code true} if the operative has a confirmed registration for the briefing. */
    private static boolean confirmed(final Briefing briefing, final UUID operative) {
        return briefing.participant(operative)
                .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                .isPresent();
    }

    /**
     * {@code true} if the caller owns an operative that took part: with a confirmed registration for the briefing. The
     * debrief only names confirmed operatives; a registration that the commander declined later grants nothing.
     */
    private boolean handlesOperator(final Briefing briefing, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            return false;
        }
        List<UUID> ids = briefing.getTeam().stream()
                .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                .map(OperativeParticipant::getOperative)
                .toList();
        return !ids.isEmpty() && operatives.findByIds(ids).stream()
                .map(Operative::getOwner)
                .anyMatch(caller::owns);
    }

    /** Publishes the domain event of a change; the history entry comes from it (ADR-053). */
    private void publish(
            final DcisChange change, final Debrief changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new DebriefEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    /** The rules of the debrief, and only operatives with a confirmed registration for the briefing. */
    private void validate(final Debrief debrief, final Briefing briefing, final String historyEntry) {
        List<Violation> violations = new ArrayList<>(policy.violationsOf(debrief));
        debrief.getTeam().stream()
                .map(OperativeDebrief::getOperative)
                .filter(Objects::nonNull)
                .filter(operative -> briefing.participant(operative)
                        .filter(participant -> participant.getStatus() == ParticipationStatus.CONFIRMED)
                        .isEmpty())
                .forEach(operative -> violations.add(
                        Violation.of("team[" + operative + "].operative", Violation.NOT_A_PARTICIPANT)));
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Debrief not saved: data is invalid. debrief={}, errors={}", debrief.getId(), violations);
            throw new InvalidDebriefException(violations);
        }
    }

    private static DebriefNotFoundException notFound(final String requestedFaction, final UUID id) {
        log.info("Debrief not found. faction={}, debrief={}", requestedFaction, id);
        return new DebriefNotFoundException(requestedFaction, id);
    }

    private static void authorizeEdit(final Briefing briefing, final UUID debrief, final OperativeCaller caller) {
        if (!BriefingVisibility.canEdit(briefing, caller)) {
            log.info("Debrief change denied: neither commander nor manager. caller={}, debrief={}",
                    caller.logId(), debrief);
            throw new OperativeAccessDeniedException(caller.logId(), debrief);
        }
    }
}
