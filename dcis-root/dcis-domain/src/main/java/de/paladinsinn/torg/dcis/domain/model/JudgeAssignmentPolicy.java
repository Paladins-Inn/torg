/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * DCIS rule for the preceding judge of an arbitration (ADR-060).
 *
 * <p>A judge is barred from an arbitration if the judge is a party, if a party has the judge on the blacklist of its
 * user profile, or if the judge and a party form a pair on the arbitration-blocklist of an active arbitration. The
 * automatic assignment leaves out the barred judges and the excluded judge, and gives the case to the judge who has
 * gone longest without an assignment: judges who were never assigned come first, then the judge with the oldest last
 * assignment. Every assignment counts, manual ones and ones to deleted or concluded arbitrations included. A tie is
 * broken by the id of the user profile, so the choice is deterministic.</p>
 *
 * @author klenkes74
 * @since 2.2.0
 */
public class JudgeAssignmentPolicy {
    /**
     * @param judge       the id of the user profile of the judge.
     * @param arbitration the arbitration.
     * @param parties     the user profiles of the parties of the arbitration, with their blacklists.
     * @param blocks      the entries of the arbitration-blocklists of the active arbitrations that involve a party.
     * @return {@code true} if the judge may not preside over the arbitration.
     */
    public boolean isBarred(
            final UUID judge, final Arbitration arbitration, final Collection<UserProfile> parties,
            final Collection<ArbitrationBlock> blocks) {
        return isBarred(judge, arbitration, parties, blocks, Set.of());
    }

    /**
     * The blacklist counts in both directions: a judge is barred as well if a party is on the blacklist of the judge.
     *
     * @param judge          the id of the user profile of the judge.
     * @param arbitration    the arbitration.
     * @param parties        the user profiles of the parties of the arbitration, with their blacklists.
     * @param blocks         the entries of the arbitration-blocklists of the active arbitrations that involve a party.
     * @param judgeBlacklist the ids on the blacklist of the user profile of the judge; empty if unknown.
     * @return {@code true} if the judge may not preside over the arbitration.
     */
    public boolean isBarred(
            final UUID judge, final Arbitration arbitration, final Collection<UserProfile> parties,
            final Collection<ArbitrationBlock> blocks, final Set<UUID> judgeBlacklist) {
        if (hasStandingConflict(judge, arbitration, blocks)) {
            return true;
        }
        if (parties.stream().anyMatch(party -> party.getBlacklist().contains(judge))) {
            return true;
        }
        return judgeBlacklist.stream().anyMatch(arbitration.partyIds()::contains);
    }

    /**
     * The conflicts that a party cannot create alone: the judge is a party, or the judge and a party form a pair on
     * the arbitration-blocklist of an active arbitration. The blacklists of the user profiles do not count here; they
     * count when the judge is assigned and when the parties change, so that a party cannot block the judgment by
     * a later blacklist entry.
     *
     * @param judge       the id of the user profile of the judge.
     * @param arbitration the arbitration.
     * @param blocks      the entries of the arbitration-blocklists of the active arbitrations that involve a party.
     * @return {@code true} if the judge may not act in the arbitration.
     */
    public boolean hasStandingConflict(
            final UUID judge, final Arbitration arbitration, final Collection<ArbitrationBlock> blocks) {
        if (arbitration.isParty(judge)) {
            return true;
        }
        Set<UUID> partyIds = arbitration.partyIds();
        return blocks.stream().filter(block -> block.involves(judge))
                .anyMatch(block -> partyIds.contains(block.other(judge)));
    }

    /**
     * @param arbitration  the arbitration that needs a preceding judge.
     * @param judges       the ids of the user profiles of the active judges.
     * @param parties      the user profiles of the parties of the arbitration, with their blacklists.
     * @param blocks       the entries of the arbitration-blocklists of the active arbitrations that involve a party.
     * @param lastAssigned the time of the last assignment of each judge; judges who were never assigned are missing.
     * @param excluded     the id of the user profile of a judge who must not get the case; {@code null} for none.
     * @return the judge who gets the case; empty if no judge is free of conflicts.
     */
    public Optional<UUID> choose(
            final Arbitration arbitration, final Collection<UUID> judges, final Collection<UserProfile> parties,
            final Collection<ArbitrationBlock> blocks, final Map<UUID, OffsetDateTime> lastAssigned,
            final UUID excluded) {
        return choose(arbitration, judges, parties, blocks, lastAssigned, excluded, Map.of());
    }

    /**
     * Like {@link #choose(Arbitration, Collection, Collection, Collection, Map, UUID)}, and a judge with a party on
     * the own blacklist is barred as well.
     *
     * @param arbitration   the arbitration without a preceding judge.
     * @param judges        the ids of the user profiles that hold the role {@code JUDGE}.
     * @param parties       the user profiles of the parties, with their blacklists.
     * @param blocks        the entries of the arbitration-blocklists that involve a party.
     * @param lastAssigned  the time of the last assignment of each judge; a judge without an entry was never assigned.
     * @param excluded      the id of a judge who gets no assignment; {@code null} for none.
     * @param judgeProfiles the user profiles of the judges by id, with their blacklists.
     * @return the chosen judge; empty if every judge is barred or excluded.
     */
    public Optional<UUID> choose(
            final Arbitration arbitration, final Collection<UUID> judges, final Collection<UserProfile> parties,
            final Collection<ArbitrationBlock> blocks, final Map<UUID, OffsetDateTime> lastAssigned,
            final UUID excluded, final Map<UUID, UserProfile> judgeProfiles) {
        Comparator<UUID> longestWithoutAssignment = Comparator
                .comparing((UUID judge) -> lastAssigned.get(judge),
                        Comparator.nullsFirst(Comparator.comparing(OffsetDateTime::toInstant)))
                .thenComparing(Comparator.naturalOrder());
        return judges.stream()
                .filter(Objects::nonNull)
                .distinct()
                .filter(judge -> !judge.equals(excluded))
                .filter(judge -> !isBarred(judge, arbitration, parties, blocks, blacklistOf(judgeProfiles, judge)))
                .min(longestWithoutAssignment);
    }

    private static Set<UUID> blacklistOf(final Map<UUID, UserProfile> profiles, final UUID judge) {
        UserProfile profile = profiles.get(judge);
        return profile == null ? Set.of() : profile.getBlacklist();
    }
}
