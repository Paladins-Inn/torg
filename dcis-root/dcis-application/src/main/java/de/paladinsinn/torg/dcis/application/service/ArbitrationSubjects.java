/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.BriefingPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DebriefPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.ReportPersistencePort;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.Briefing;
import de.paladinsinn.torg.dcis.domain.model.Debrief;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.OperativeDebrief;
import de.paladinsinn.torg.dcis.domain.model.OperativeReportDebrief;
import de.paladinsinn.torg.dcis.domain.model.ParticipationStatus;
import de.paladinsinn.torg.dcis.domain.model.Report;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Resolves the subject of a new arbitration (ADR-060): who is involved in it and may challenge it, and who is
 * challenged.
 *
 * <ul>
 *     <li>Debrief: the owners of the debriefed operatives are involved; the commander of the briefing is
 *     challenged.</li>
 *     <li>Report: the owners of the operatives with a confirmed registration are involved; the commander is
 *     challenged.</li>
 *     <li>Judge: the parties of the arbitration are involved; its preceding judge is challenged.</li>
 *     <li>Blocklist entry: the two users of the pair are involved; the other user of the pair and the user who added
 *     the entry are challenged.</li>
 * </ul>
 *
 * @author klenkes74
 * @since 2.2.0
 */
@RequiredArgsConstructor
public class ArbitrationSubjects {
    @NonNull
    private final ArbitrationPersistencePort arbitrations;
    @NonNull
    private final DebriefPersistencePort debriefs;
    @NonNull
    private final BriefingPersistencePort briefings;
    @NonNull
    private final ReportPersistencePort reports;
    @NonNull
    private final OperativePersistencePort operatives;

    /**
     * Who is involved in a subject and who is challenged.
     *
     * @param involved     the user profiles that may challenge the subject; they become claimants.
     * @param respondents  the user profiles that are challenged; they become respondents.
     * @param judgeMissing {@code true} if the subject challenges the judge of an arbitration that has no judge.
     */
    public record Involvement(Set<UUID> involved, Set<UUID> respondents, boolean judgeMissing) {
        /**
         * Copies the sets.
         *
         * @param involved     the user profiles that may challenge the subject.
         * @param respondents  the user profiles that are challenged.
         * @param judgeMissing whether the challenged arbitration has no judge.
         */
        public Involvement {
            involved = Set.copyOf(involved);
            respondents = Set.copyOf(respondents);
        }
    }

    /**
     * @param subject the subject; complete ({@link ArbitrationSubject#isComplete()}).
     * @return who is involved and who is challenged; empty if the subject does not exist or is deleted.
     */
    public Optional<Involvement> resolve(final ArbitrationSubject subject) {
        return switch (subject.type()) {
            case DEBRIEF -> debriefs.findById(subject.id()).filter(debrief -> !debrief.isDeleted())
                    .map(this::ofDebrief);
            case REPORT -> reports.findById(subject.id()).filter(report -> !report.isDeleted())
                    .map(this::ofReport);
            case JUDGE -> activeOrConcluded(subject.id())
                    .map(arbitration -> new Involvement(arbitration.partyIds(), present(arbitration.getJudge()),
                            arbitration.getJudge() == null));
            case BLOCKLIST_ENTRY -> activeOrConcluded(subject.id())
                    .flatMap(arbitration -> arbitration.block(subject.first(), subject.second()))
                    .map(ArbitrationSubjects::ofBlock);
        };
    }

    private Optional<Arbitration> activeOrConcluded(final UUID id) {
        return arbitrations.findById(id).filter(arbitration -> !arbitration.isDeleted());
    }

    private Involvement ofDebrief(final Debrief debrief) {
        UUID commander = briefings.findById(debrief.getBriefing()).map(Briefing::getCommander).orElse(null);
        return new Involvement(ownersOf(debrief.getTeam().stream().map(OperativeDebrief::getOperative).toList()),
                present(commander), false);
    }

    private Involvement ofReport(final Report report) {
        return new Involvement(ownersOf(report.getTeam().stream()
                .filter(member -> member.getStatus() == ParticipationStatus.CONFIRMED)
                .map(OperativeReportDebrief::getOperative).toList()), present(report.getCommander()), false);
    }

    private static Involvement ofBlock(final ArbitrationBlock block) {
        Set<UUID> respondents = new LinkedHashSet<>(present(block.first()));
        respondents.add(block.second());
        respondents.addAll(present(block.addedBy()));
        return new Involvement(Set.of(block.first(), block.second()), respondents, false);
    }

    private Set<UUID> ownersOf(final Collection<UUID> operativeIds) {
        if (operativeIds.isEmpty()) {
            return Set.of();
        }
        return operatives.findByIds(operativeIds).stream().map(Operative::getOwner).filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private static Set<UUID> present(final UUID profile) {
        return profile == null ? Set.of() : Set.of(profile);
    }
}
