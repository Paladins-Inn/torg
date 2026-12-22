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
import de.paladinsinn.torg.dcis.application.port.in.InvalidMissionException;
import de.paladinsinn.torg.dcis.application.port.in.MissionCommand;
import de.paladinsinn.torg.dcis.application.port.in.MissionFilter;
import de.paladinsinn.torg.dcis.application.port.in.MissionNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.MissionQuery;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.UnknownFactionException;
import de.paladinsinn.torg.dcis.application.port.out.CatalogReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ImageReferencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePortraitPort;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.Mission;
import de.paladinsinn.torg.dcis.domain.model.MissionPolicy;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Use cases for reading and changing missions ({@link MissionVisibility}). A mission is assigned to a set of factions
 * (tenants, ADR-043); a request that names a faction reaches only the missions assigned to it. Every change writes its
 * history entry in the transaction of the change (ADR-053).
 *
 * @author klenkes74
 * @since 2.0.1
 */
@Slf4j
@RequiredArgsConstructor
public final class MissionService implements MissionQuery, MissionCommand {
    @NonNull
    private final MissionPersistencePort persistence;
    @NonNull
    private final CatalogReferencePort catalog;
    @NonNull
    private final MissionPolicy policy;
    @NonNull
    private final HistoryService history;
    @NonNull
    private final Clock clock;
    /** The stored images: a replaced uploaded title image is deleted (ADR-042). */
    @NonNull
    private final OperativePortraitPort images;
    /** The data objects that use an image: a used image is never deleted (ADR-042). */
    @NonNull
    private final ImageReferencePort references;

    @Override
    public Optional<Mission> findByIdForRequest(
            final UUID id, final String requestedFaction, final boolean includeDeleted, final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        Optional<Mission> result = persistence.findById(id)
                .filter(mission -> deleted || !mission.isDeleted())
                .filter(mission -> inFaction(mission, requestedFaction))
                .filter(mission -> MissionVisibility.canRead(mission, caller));
        log.debug("Resolved mission of the request. mission={}, requestedFaction={}, found={}",
                id, requestedFaction, result.isPresent());
        return result;
    }

    @Override
    public Page<Mission> search(
            final String faction, final MissionFilter filter, final PageRequest request, final OperativeCaller caller) {
        requireKnown(faction);
        DeletedEntries.require(filter.includeDeleted(), caller, null);
        boolean publishedOnly = !MissionVisibility.canManage(caller);
        Page<Mission> result = persistence.search(faction, filter, publishedOnly, request);
        log.debug("Searched missions. faction={}, publishedOnly={}, page={}/{}, total={}",
                faction, publishedOnly, result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public List<Mission> selectableForBriefing(
            final String faction, final OffsetDateTime date, final OperativeCaller caller) {
        OffsetDateTime at = date == null ? OffsetDateTime.now(clock) : date;
        List<Mission> result = SelectableEntries.of(
                request -> search(faction, MissionFilter.all(), request, caller), mission -> !mission.hasEndedAt(at));
        log.debug("Listed selectable missions. faction={}, date={}, found={}", faction, at, result.size());
        return result;
    }

    @Override
    public Mission newMission(final String faction) {
        Mission.MissionBuilder draft = Mission.builder().start(OffsetDateTime.now(clock));
        if (faction != null) {
            draft.faction(faction);
        }
        return draft.build();
    }

    @Override
    public Mission create(final Mission mission, final String historyEntry, final OperativeCaller caller) {
        log.debug("Creating mission. caller={}", caller.logId());
        if (!MissionVisibility.canCreate(caller)) {
            log.info("Mission not created: the caller is neither orga nor admin. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), mission.getId());
        }

        Mission toSave = mission.asNew(clock);
        validate(toSave, historyEntry, TitleImages.violationsOfAttached(images, null, toSave.getImageUrl(),
                caller.profileId()));
        Mission result = persistence.save(toSave,
                history.entryFor(HistoryOwner.of(toSave), HistoryAction.CREATED, historyEntry, caller));
        log.info("Mission created. mission={}, caller={}", result.getId(), caller.logId());
        return result;
    }

    @Override
    public Mission update(
            final String requestedFaction, final UUID id, final Mission changes, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Changing mission. mission={}, caller={}", id, caller.logId());
        authorizeManager(id, caller);
        Mission stored = requireActive(requestedFaction, id);
        if (changes.getVersion() != null && !changes.getVersion().equals(stored.getVersion())) {
            log.info("Mission not changed: changed by another user. mission={}, expected={}, actual={}",
                    id, changes.getVersion(), stored.getVersion());
            throw new ConcurrentChangeException(HistoryOwnerType.MISSION, id, changes.getVersion(),
                    stored.getVersion());
        }

        Mission toSave = stored.withDetailsOf(changes, clock);
        if (!changes.getFactions().equals(stored.getFactions())) {
            // Every manager assigns factions (MissionVisibility); the policy keeps at least one.
            toSave = toSave.withFactions(changes.getFactions(), clock);
        }
        validate(toSave, historyEntry, TitleImages.violationsOfAttached(images, stored.getImageUrl(),
                toSave.getImageUrl(), caller.profileId()));
        Mission result = persistence.save(toSave,
                history.entryFor(HistoryOwner.of(toSave), HistoryAction.MODIFIED, historyEntry, caller));
        // A mission has no owner: the image is deleted on behalf of the caller, so only an own upload goes.
        TitleImages.dropReplaced(images, references, stored.getImageUrl(), toSave.getImageUrl(), caller.profileId());
        log.info("Mission changed. mission={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public Mission assignFactions(
            final String requestedFaction, final UUID id, final Set<String> factions, final OperativeCaller caller) {
        log.debug("Assigning mission to factions. mission={}, factions={}, caller={}", id, factions, caller.logId());
        authorizeFactions(id, caller);
        Mission stored = requireActive(requestedFaction, id);

        Set<String> assigned = new LinkedHashSet<>(stored.getFactions());
        assigned.addAll(factions);
        Mission toSave = stored.withFactions(assigned, clock);
        validate(toSave, null, List.of());
        Mission result = persistence.save(toSave,
                history.entryFor(HistoryOwner.of(toSave), HistoryAction.MODIFIED, null, caller));
        log.info("Mission assigned to factions. mission={}, factions={}, caller={}",
                id, result.getFactions(), caller.logId());
        return result;
    }

    @Override
    public void delete(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Deleting mission. mission={}, caller={}", id, caller.logId());
        authorizeManager(id, caller);
        Optional<Mission> stored = stored(requestedFaction, id).filter(mission -> !mission.isDeleted());
        if (stored.isEmpty()) {
            log.info("Mission not deleted: not found or deleted already. mission={}", id);
            return;
        }

        persistence.save(stored.get().delete(clock),
                history.entryFor(HistoryOwner.of(stored.get()), HistoryAction.DELETED, null, caller));
        log.info("Mission deleted. mission={}, caller={}", id, caller.logId());
    }

    @Override
    public Mission restore(final String requestedFaction, final UUID id, final OperativeCaller caller) {
        log.debug("Restoring mission. mission={}, caller={}", id, caller.logId());
        authorizeManager(id, caller);
        Mission stored = stored(requestedFaction, id).orElseThrow(() -> notFound(requestedFaction, id));
        if (!stored.isDeleted()) {
            return stored;
        }

        Mission result = persistence.save(stored.restore(clock),
                history.entryFor(HistoryOwner.of(stored), HistoryAction.RESTORED, null, caller));
        log.info("Mission restored. mission={}, caller={}", id, caller.logId());
        return result;
    }

    private Optional<Mission> stored(final String requestedFaction, final UUID id) {
        return persistence.findById(id).filter(mission -> inFaction(mission, requestedFaction));
    }

    private Mission requireActive(final String requestedFaction, final UUID id) {
        return stored(requestedFaction, id).filter(mission -> !mission.isDeleted())
                .orElseThrow(() -> notFound(requestedFaction, id));
    }

    private static MissionNotFoundException notFound(final String requestedFaction, final UUID id) {
        log.info("Mission not found. faction={}, mission={}", requestedFaction, id);
        return new MissionNotFoundException(requestedFaction, id);
    }

    /** A request that names a faction reaches only the missions assigned to it, and only for a known faction. */
    private boolean inFaction(final Mission mission, final String requestedFaction) {
        return requestedFaction == null
                || (mission.isAssignedTo(requestedFaction) && catalog.isKnownFaction(requestedFaction));
    }

    private void requireKnown(final String faction) {
        if (!catalog.isKnownFaction(faction)) {
            log.info("Missions not searched: unknown faction. faction={}", faction);
            throw new UnknownFactionException(faction);
        }
    }

    private void validate(final Mission mission, final String historyEntry, final List<Violation> imageViolations) {
        List<Violation> violations = new ArrayList<>(policy.violationsOf(mission));
        violations.addAll(imageViolations);
        mission.getFactions().stream()
                .filter(faction -> !catalog.isKnownFaction(faction))
                .sorted()
                .forEach(faction -> violations.add(Violation.of("factions", Violation.UNKNOWN_FACTION, faction)));
        violations.addAll(history.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Mission not saved: data is invalid. mission={}, errors={}", mission.getId(), violations);
            throw new InvalidMissionException(violations);
        }
    }

    private static void authorizeManager(final UUID id, final OperativeCaller caller) {
        if (!MissionVisibility.canManage(caller)) {
            log.info("Mission change denied: the caller does not manage missions. caller={}, mission={}",
                    caller.logId(), id);
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
    }

    private static void authorizeFactions(final UUID id, final OperativeCaller caller) {
        if (!MissionVisibility.canAssignFactions(caller)) {
            log.info("Mission change denied: the caller may not assign factions. caller={}, mission={}",
                    caller.logId(), id);
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
    }
}
