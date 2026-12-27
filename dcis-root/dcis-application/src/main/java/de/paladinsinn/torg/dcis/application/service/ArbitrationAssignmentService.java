/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.ArbitrationAssignmentCommand;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeNeeded;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationWithoutJudge;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.EventHistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.JudgeAssignmentPolicy;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The automatic assignment of the preceding judge of an arbitration (ADR-060). It leaves out the judges who are barred
 * by {@link JudgeAssignmentPolicy} and the excluded judge, and gives the case to the active judge who has gone longest
 * without an assignment. Every change writes its history entry; the entries of the system have no creator (ADR-053).
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class ArbitrationAssignmentService implements ArbitrationAssignmentCommand {
    /** The caller of the changes of the system: without user profile, so its history entries have no creator. */
    static final OperativeCaller SYSTEM = new OperativeCaller("system", Set.of());

    @NonNull
    private final ArbitrationPersistencePort persistence;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final JudgeAssignmentPolicy policy;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public Optional<UUID> assignAutomatically(final UUID arbitration, final UUID excludedJudge) {
        Optional<Arbitration> stored = persistence.findById(arbitration);
        if (stored.isEmpty() || !stored.get().isActive()) {
            log.info("No judge assigned: the arbitration is missing, deleted, or concluded. arbitration={}",
                    arbitration);
            return Optional.empty();
        }
        Arbitration found = stored.get();
        if (found.getJudge() != null && !found.isPresidedBy(excludedJudge)) {
            log.debug("No judge assigned: the arbitration has a judge already. arbitration={}", arbitration);
            return Optional.empty();
        }

        List<UUID> judges = profiles.findAll(new UserProfileSearch(UserRole.JUDGE, true, null, null, false)).stream()
                .filter(profile -> !profile.isDeleted() && profile.hasRole(UserRole.JUDGE))
                .map(UserProfile::getId)
                .toList();
        Set<UUID> parties = found.partyIds();
        Map<UUID, UserProfile> judgeProfiles = new HashMap<>();
        profiles.findAllById(judges).forEach(profile -> judgeProfiles.putIfAbsent(profile.getId(), profile));
        Optional<UUID> judge = policy.choose(found, judges, profiles.findAllById(parties),
                persistence.findActiveBlocksOf(parties), persistence.lastJudgeAssignments(judges), excludedJudge,
                judgeProfiles);
        HistoryOwner owner = HistoryOwner.of(found);
        if (judge.isEmpty()) {
            Arbitration saved = persistence.save(found.withoutJudge(clock));
            publish(DcisChange.WITHOUT_JUDGE, saved, HistoryEntries.action(owner, HistoryAction.JUDGE_MISSING));
            events.publish(new ArbitrationWithoutJudge(arbitration));
            log.warn("No judge free of conflicts for the arbitration; an admin assigns one. arbitration={}, "
                    + "judges={}", arbitration, judges.size());
            return Optional.empty();
        }

        Arbitration saved = persistence.save(found.withJudge(judge.get(), clock));
        publish(DcisChange.JUDGE_ASSIGNED, saved, HistoryEntries.action(owner, HistoryAction.JUDGE_ASSIGNED,
                judge.get()));
        events.publish(new ArbitrationJudgeAssigned(arbitration, judge.get(), true));
        log.info("Judge assigned automatically. arbitration={}, judge={}", arbitration, judge.get());
        return judge;
    }

    @Override
    public int releaseJudge(final UUID judge) {
        List<Arbitration> presided = persistence.findActiveByJudge(judge);
        for (Arbitration arbitration : presided) {
            Arbitration saved = persistence.save(arbitration.withoutJudge(clock));
            publish(DcisChange.UPDATED, saved, HistoryEntries.action(HistoryOwner.of(arbitration),
                    HistoryAction.JUDGE_REMOVED, judge));
            events.publish(new ArbitrationJudgeNeeded(arbitration.getId(), judge));
        }
        log.info("Former judge released from the active arbitrations. judge={}, arbitrations={}",
                judge, presided.size());
        return presided.size();
    }

    /**
     * Publishes the domain event of an automatic change; its entry has no creator: it belongs to the organisation
     * (ADR-053, ADR-060).
     */
    private void publish(final DcisChange change, final Arbitration changed, final EventHistoryEntry entry) {
        events.publish(new ArbitrationEvent(change, changed, EventHistory.of(SYSTEM.profileId(), null, entry)));
    }

    /**
     * @param arbitration the arbitration.
     * @param judge       the id of the user profile of the judge.
     * @return {@code true} if the judge may not preside over the arbitration ({@link JudgeAssignmentPolicy}).
     */
    public boolean isBarred(final Arbitration arbitration, final UUID judge) {
        Set<UUID> parties = arbitration.partyIds();
        Set<UUID> judgeBlacklist = judge == null ? Set.of() : profiles.findAllById(Set.of(judge)).stream()
                .findFirst().map(UserProfile::getBlacklist).orElse(Set.of());
        return policy.isBarred(judge, arbitration, profiles.findAllById(parties),
                persistence.findActiveBlocksOf(parties), judgeBlacklist);
    }

    /**
     * @param arbitration the arbitration.
     * @param judge       the id of the user profile of the judge.
     * @return {@code true} if the judge is a party, or forms a pair with a party on the arbitration-blocklist; the
     *         blacklists of the user profiles do not count ({@link JudgeAssignmentPolicy#hasStandingConflict}).
     */
    public boolean hasStandingConflict(final Arbitration arbitration, final UUID judge) {
        return policy.hasStandingConflict(judge, arbitration, persistence.findActiveBlocksOf(arbitration.partyIds()));
    }
}
