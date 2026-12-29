/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationVisibility;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChangeQuery;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.MissionVisibility;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.in.UserProfileVisibility;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort.RecordedChange;
import de.paladinsinn.torg.dcis.application.port.out.HistoryPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.MissionPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.HistoryType;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The values before and after the action of a history entry (ADR-053, ADR-066): the reader needs the right to read the entry,
 * like in {@link HistoryService#history}, and gets the fields that {@link HistoryFieldPolicy} shows.
 *
 * @author klenkes74
 * @since 4.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class HistoryChangeService implements HistoryChangeQuery {
    @NonNull
    private final HistoryPersistencePort history;
    @NonNull
    private final ChangeLogPort changeLog;
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final MissionPersistencePort missions;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final Clock clock;
    @NonNull
    private final ArbitrationPersistencePort arbitrations;

    @Override
    public Optional<HistoryChanges> changes(final HistoryOwner owner, final UUID entry, final OperativeCaller caller) {
        OffsetDateTime since = since(owner, caller);
        return history.findById(entry)
                .filter(found -> found.getOwnerType() == owner.type() && found.getOwnerId().equals(owner.id()))
                .filter(found -> found.getRevision() != null)
                .filter(found -> reads(owner, found, caller, since))
                .map(found -> compare(owner, found, caller, since));
    }

    /** The time since which the caller controls the data object as its owner; {@code null} if there is no limit. */
    private OffsetDateTime since(final HistoryOwner owner, final OperativeCaller caller) {
        boolean unknown = owner.sinceUnknown() && caller.owns(owner.controller())
                && !history.isFirstController(owner.type(), owner.id(), owner.controller());
        return unknown ? OffsetDateTime.now(clock) : owner.controllerSince();
    }

    private static boolean reads(final HistoryOwner owner, final HistoryEntry entry, final OperativeCaller caller,
                                 final OffsetDateTime since) {
        if (caller.roles().stream().anyMatch(HistoryService.READ_ALL_ROLES::contains)) {
            return true;
        }
        if (entry.getDeleted() != null) {
            return false;
        }
        boolean controls = caller.owns(owner.controller())
                && (since == null || entry.isLegal() || !entry.getCreated().isBefore(since));
        return entry.getType() == HistoryType.PUBLIC
                || entry.getType() == HistoryType.PRIVATE && (controls || caller.owns(entry.getCreator()));
    }

    private HistoryChanges compare(final HistoryOwner owner, final HistoryEntry entry, final OperativeCaller caller,
                                   final OffsetDateTime since) {
        Optional<RecordedChange> recorded = changeLog.find(owner.type(), owner.id(), entry.getRevision());
        Set<UUID> own = caller.profileId() == null ? Set.of() : operatives.findByOwner(caller.profileId()).stream()
                .map(Operative::getId).collect(Collectors.toSet());
        HistoryFieldPolicy policy = new HistoryFieldPolicy(owner, entry, caller, since, own);
        List<Change> visible = recorded.map(policy::visible).orElse(List.of());
        log.debug("Comparing a data object. owner={}, entry={}, fields={}, caller={}", owner, entry.getId(),
                visible.size(), caller.logId());
        return new HistoryChanges(entry.getId(), recorded.map(RecordedChange::created).orElse(false),
                recorded.map(RecordedChange::previousKnown).orElse(true), visible, names(owner, visible, caller));
    }

    /** The names that the page of the data object shows for the ids in the visible values. */
    private Map<UUID, String> names(final HistoryOwner owner, final List<Change> changes, final OperativeCaller caller) {
        Set<UUID> ids = new HashSet<>();
        changes.forEach(change -> {
            collect(change.before(), ids);
            collect(change.after(), ids);
        });
        Map<UUID, String> names = new HashMap<>();
        if (!ids.isEmpty()) {
            operatives.findByIds(ids).forEach(operative -> names.put(operative.getId(), operative.getName()));
            missions.findByIds(ids).stream().filter(mission -> MissionVisibility.canRead(mission, caller))
                    .forEach(mission -> names.put(mission.getId(), mission.getName()));
            profiles.findAllById(ids).stream().filter(profile -> profile.getName() != null && sees(profile, caller))
                    .forEach(profile -> names.put(profile.getId(), profile.getName()));
            if (owner.type() == HistoryOwnerType.ARBITRATION) {
                // The page of the arbitration names its present participants, also those with a hidden profile (ADR-060).
                Map<UUID, String> participants = arbitrations.findById(owner.id())
                        .map(arbitration -> ArbitrationVisibility.participantNames(arbitration, caller)).orElse(Map.of());
                participants.keySet().stream().filter(ids::contains)
                        .forEach(profile -> names.put(profile, participants.get(profile)));
            }
        }
        return names;
    }

    /** The name of a profile shows to whoever sees the profile, and to the roles that see the owner of every operative. */
    private static boolean sees(final UserProfile profile, final OperativeCaller caller) {
        return profile.getDeleted() == null && (caller.owns(profile.getId()) || UserProfileVisibility.sees(caller, profile)
                || caller.roles().stream().anyMatch(OperativeVisibility.SEE_OWNER_ROLES::contains));
    }

    private static void collect(final Object value, final Set<UUID> ids) {
        if (value instanceof UUID id) {
            ids.add(id);
        } else if (value instanceof Collection<?> values) {
            values.forEach(item -> collect(item, ids));
        } else if (value instanceof Map<?, ?> embedded) {
            embedded.values().forEach(item -> collect(item, ids));
        }
    }
}
