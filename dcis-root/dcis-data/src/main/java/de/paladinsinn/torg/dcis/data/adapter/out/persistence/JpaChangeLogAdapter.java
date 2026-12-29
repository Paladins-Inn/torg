/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.data.adapter.out.persistence;

import de.paladinsinn.torg.core.persistence.history.ChangeKind;
import de.paladinsinn.torg.core.persistence.history.ChangeLog;
import de.paladinsinn.torg.core.persistence.history.ObjectChange;
import de.paladinsinn.torg.dcis.application.port.in.HistoryChanges.Change;
import de.paladinsinn.torg.dcis.application.port.out.ChangeLogPort;
import de.paladinsinn.torg.dcis.data.model.Arbitration;
import de.paladinsinn.torg.dcis.data.model.Briefing;
import de.paladinsinn.torg.dcis.data.model.Campaign;
import de.paladinsinn.torg.dcis.data.model.Debrief;
import de.paladinsinn.torg.dcis.data.model.DecisionPoint;
import de.paladinsinn.torg.dcis.data.model.Faction;
import de.paladinsinn.torg.dcis.data.model.Mission;
import de.paladinsinn.torg.dcis.data.model.NoteToOperatives;
import de.paladinsinn.torg.dcis.data.model.Operative;
import de.paladinsinn.torg.dcis.data.model.Report;
import de.paladinsinn.torg.dcis.data.model.UserProfileBlacklistEntry;
import de.paladinsinn.torg.dcis.data.model.UserProfileCommanderFaction;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Reads the change log of the DCIS data objects with {@link ChangeLog} of torg-persistence (ADR-066) and gives the fields
 * the names of the domain model.
 */
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class JpaChangeLogAdapter implements ChangeLogPort {
    private static final Map<HistoryOwnerType, Class<?>> ENTITIES = Map.of(HistoryOwnerType.OPERATIVE, Operative.class,
            HistoryOwnerType.FACTION, Faction.class, HistoryOwnerType.MISSION, Mission.class, HistoryOwnerType.BRIEFING,
            Briefing.class, HistoryOwnerType.DEBRIEF, Debrief.class, HistoryOwnerType.REPORT, Report.class,
            HistoryOwnerType.NOTE_TO_OPERATIVE, NoteToOperatives.class, HistoryOwnerType.ARBITRATION, Arbitration.class,
            HistoryOwnerType.DECISION_POINT, DecisionPoint.class, HistoryOwnerType.CAMPAIGN, Campaign.class);
    private static final String PROFILE = "profile";
    /** The fields whose name differs between the entity and the domain model. */
    private static final Map<String, String> DOMAIN_NAMES = Map.of("factionSlug", "faction", "cosmSlug", "cosm");

    @NonNull
    private final ChangeLog changeLog;

    @Override
    public Optional<RecordedChange> find(final HistoryOwnerType type, final UUID id, final long revision) {
        Class<?> entity = ENTITIES.get(type);
        return entity == null ? Optional.empty() : changeLog.find(entity, id, revision).map(change -> new RecordedChange(
                change.revision().kind() == ChangeKind.CREATED, change.previousKnown(), changes(change),
                changeLog.findState(entity, id, revision).orElse(Map.of())));
    }

    @Override
    public List<Change> findProfileData(final UUID profile, final long revision) {
        return Stream.of(
                changeLog.findMembers(UserProfileBlacklistEntry.class, PROFILE, profile, "blocked", revision)
                        .map(change -> new Change("blacklist", change.oldValue(), change.newValue())),
                changeLog.findMembers(UserProfileCommanderFaction.class, PROFILE, profile, "faction", revision)
                        .map(change -> new Change("commanderFactions", change.oldValue(), change.newValue())))
                .flatMap(Optional::stream).toList();
    }

    private static List<Change> changes(final ObjectChange change) {
        return change.fields().stream().map(field -> new Change(DOMAIN_NAMES.getOrDefault(field.field(), field.field()),
                field.oldValue(), field.newValue())).toList();
    }
}
