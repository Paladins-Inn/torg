/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Singular;
import lombok.ToString;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Arbitration -- a conflict that a judge decides (ADR-060): its name, its subject, the claim, the parties, the
 * preceding judge, the judgment, and the arbitration-blocklist of user pairs.
 *
 * <p>Immutable; state changes return modified copies. Arbitrations are global: they belong to no faction (ADR-043).
 * An arbitration is active while it is neither deleted nor has a judgment; with a judgment it is concluded. The
 * judgment is text only and changes no other data object. The history is read in a query of its own (ADR-053).</p>
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode(of = "id")
@ToString(of = {"id", "name", "subject", "judge", "deleted"})
public class Arbitration {
    private final UUID id;
    /** The version of the stored arbitration for optimistic locking; {@code null} for a new arbitration. */
    private final Integer version;
    private final OffsetDateTime created;
    private final OffsetDateTime modified;
    /** Set when the arbitration has been deleted. */
    private final OffsetDateTime deleted;

    /** The name of the arbitration. */
    private final String name;
    /** What the arbitration is about. */
    private final ArbitrationSubject subject;
    /** The statement of claim. */
    private final String claim;
    /** The decision of the preceding judge; {@code null} while the arbitration is active. */
    private final String judgment;
    /** The id of the user profile of the preceding judge; {@code null} while no judge is assigned. */
    private final UUID judge;
    /**
     * The name of the user profile of the preceding judge, for display only; filled when the arbitration is read and
     * never stored with the arbitration.
     */
    private final String judgeName;
    /**
     * The time of the assignment of the current preceding judge; the basis of the automatic assignment, which gives
     * the next case to the judge who has gone longest without an assignment. {@code null} while no judge is assigned.
     */
    private final OffsetDateTime judgeAssignedAt;
    /**
     * The id of the user profile that started the arbitration; it may read the arbitration. {@code null} after the
     * purge of that profile (ADR-064).
     */
    private final UUID startedBy;
    /**
     * The name of the user profile that started the arbitration, for display only; never stored with the
     * arbitration.
     */
    private final String startedByName;
    /** The parties of the arbitration, at most one entry per user profile. */
    @Singular
    private final Set<ArbitrationParty> parties;
    /** The arbitration-blocklist: the user pairs that may not share a gaming session because of this arbitration. */
    @Singular("block")
    private final Set<ArbitrationBlock> blocklist;

    /**
     * Turns a draft into a new, not yet persisted arbitration: a fresh id, no version, no judge, no judgment, no
     * blocklist, the given parties, the user profile that started it, and the creation time.
     *
     * @param starter    the id of the user profile that starts the arbitration.
     * @param newParties the parties of the new arbitration.
     * @param clock      the clock to read the creation time from.
     * @return the new arbitration with name, subject, and claim of this draft.
     */
    public Arbitration asNew(final UUID starter, final Collection<ArbitrationParty> newParties, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder()
                .id(UUID.randomUUID())
                .version(null)
                .judgment(null)
                .judge(null)
                .judgeName(null)
                .judgeAssignedAt(null)
                .startedBy(starter)
                .startedByName(null)
                .clearParties()
                .parties(newParties.stream().map(ArbitrationParty::withoutName).toList())
                .clearBlocklist()
                .created(now)
                .modified(now)
                .deleted(null)
                .build();
    }

    /**
     * Takes the editable data of the changes: name, claim, and parties. Id, version, subject, judge, judgment,
     * blocklist, the starter, and the lifecycle timestamps stay.
     *
     * @param changes the changed arbitration.
     * @param clock   the clock to read the time of the change from.
     * @return the changed copy of this arbitration.
     */
    public Arbitration withDetailsOf(final Arbitration changes, final Clock clock) {
        return toBuilder()
                .name(changes.getName())
                .claim(changes.getClaim())
                .clearParties()
                .parties(changes.getParties().stream().map(ArbitrationParty::withoutName).toList())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * Records the judgment; the arbitration is concluded afterwards.
     *
     * @param text  the judgment.
     * @param clock the clock to read the time of the change from.
     * @return the concluded copy of this arbitration.
     */
    public Arbitration conclude(final String text, final Clock clock) {
        return toBuilder().judgment(text).modified(OffsetDateTime.now(clock)).build();
    }

    /**
     * Makes the user profile the preceding judge and records the time of the assignment.
     *
     * @param newJudge the id of the user profile of the judge.
     * @param clock    the clock to read the time of the assignment from.
     * @return the changed copy of this arbitration.
     */
    public Arbitration withJudge(final UUID newJudge, final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().judge(newJudge).judgeName(null).judgeAssignedAt(now).modified(now).build();
    }

    /**
     * Removes the preceding judge, for example after the judge resigned the role {@code JUDGE}.
     *
     * @param clock the clock to read the time of the change from.
     * @return the changed copy of this arbitration without a judge.
     */
    public Arbitration withoutJudge(final Clock clock) {
        return toBuilder().judge(null).judgeName(null).judgeAssignedAt(null).modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * Adds an entry to the arbitration-blocklist; an entry of the same pair stays as it is.
     *
     * @param block the entry.
     * @param clock the clock to read the time of the change from.
     * @return the changed copy of this arbitration.
     */
    public Arbitration withBlock(final ArbitrationBlock block, final Clock clock) {
        if (blocklist.contains(block)) {
            return this;
        }
        Set<ArbitrationBlock> changed = new LinkedHashSet<>(blocklist);
        changed.add(block);
        return toBuilder().clearBlocklist().blocklist(changed).modified(OffsetDateTime.now(clock)).build();
    }

    /**
     * Removes the entry of a user pair from the arbitration-blocklist.
     *
     * @param one   one user profile of the pair.
     * @param other the other user profile of the pair.
     * @param clock the clock to read the time of the change from.
     * @return the changed copy of this arbitration.
     */
    public Arbitration withoutBlock(final UUID one, final UUID other, final Clock clock) {
        return toBuilder()
                .clearBlocklist()
                .blocklist(blocklist.stream().filter(block -> !block.isPair(one, other)).toList())
                .modified(OffsetDateTime.now(clock))
                .build();
    }

    /**
     * @param one   one user profile.
     * @param other the other user profile.
     * @return the entry of the pair in the arbitration-blocklist, if there is one.
     */
    public Optional<ArbitrationBlock> block(final UUID one, final UUID other) {
        return blocklist.stream().filter(block -> block.isPair(one, other)).findFirst();
    }

    /**
     * @return the ids of the user profiles of the parties.
     */
    public Set<UUID> partyIds() {
        return parties.stream().map(ArbitrationParty::getProfile).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /**
     * @param profile the id of a user profile; {@code null} for a user without a profile.
     * @return {@code true} if the profile is a party of the arbitration.
     */
    public boolean isParty(final UUID profile) {
        return profile != null && partyIds().contains(profile);
    }

    /**
     * @param profile the id of a user profile; {@code null} for a user without a profile.
     * @return {@code true} if the profile is the preceding judge.
     */
    public boolean isPresidedBy(final UUID profile) {
        return judge != null && judge.equals(profile);
    }

    /**
     * @param profile the id of a user profile; {@code null} for a user without a profile.
     * @return {@code true} if the profile started the arbitration.
     */
    public boolean isStartedBy(final UUID profile) {
        return startedBy != null && startedBy.equals(profile);
    }

    /**
     * @return {@code true} if the arbitration has been deleted.
     */
    public boolean isDeleted() {
        return deleted != null;
    }

    /**
     * @return {@code true} if the arbitration has a judgment.
     */
    public boolean isConcluded() {
        return judgment != null && !judgment.isBlank();
    }

    /**
     * @return {@code true} if the arbitration is neither deleted nor concluded.
     */
    public boolean isActive() {
        return !isDeleted() && !isConcluded();
    }

    /**
     * Deletes the arbitration (soft delete); its history and its blocklist stay.
     *
     * @param clock the clock to read the time of the deletion from.
     * @return the deleted copy of this arbitration.
     */
    public Arbitration delete(final Clock clock) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return toBuilder().deleted(now).modified(now).build();
    }

    /**
     * Restores a deleted arbitration.
     *
     * @param clock the clock to read the time of the change from.
     * @return the restored copy of this arbitration.
     */
    public Arbitration restore(final Clock clock) {
        return toBuilder().deleted(null).modified(OffsetDateTime.now(clock)).build();
    }
}
