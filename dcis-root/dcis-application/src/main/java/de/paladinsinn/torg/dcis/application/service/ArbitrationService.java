/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.Page;
import de.paladinsinn.torg.dcis.application.port.PageRequest;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationCommand;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationFilter;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationJudgeConflictException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationQuery;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationShown;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationSubjectNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.ArbitrationVisibility;
import de.paladinsinn.torg.dcis.application.port.in.ConcurrentChangeException;
import de.paladinsinn.torg.dcis.application.port.in.DeletedEntries;
import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidArbitrationException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.out.ArbitrationPersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationCreated;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationEvent;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeAssigned;
import de.paladinsinn.torg.dcis.domain.event.ArbitrationJudgeNeeded;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.model.Arbitration;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationBlock;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationParty;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPartyRole;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationPolicy;
import de.paladinsinn.torg.dcis.domain.model.ArbitrationSubject;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.HistoryOwnerType;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Use cases for reading and changing arbitrations ({@link ArbitrationVisibility}, ADR-060). Arbitrations are global:
 * they belong to no faction (ADR-043). Every change writes its history entry after the commit of the change
 * (ADR-053). A new arbitration asks for its preceding judge with the domain event {@link ArbitrationJudgeNeeded}; the
 * listener assigns the judge in the same transaction.
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class ArbitrationService implements ArbitrationQuery, ArbitrationCommand {
    /** The role that starts arbitrations about every subject without being involved. */
    static final String ORGA_ROLE = "ORGA";

    @NonNull
    private final ArbitrationPersistencePort persistence;
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final ArbitrationSubjects subjects;
    @NonNull
    private final ArbitrationAssignmentService assignment;
    @NonNull
    private final ArbitrationPolicy policy;
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    // ---- reading ----

    @Override
    public Optional<Arbitration> findById(final UUID id, final boolean includeDeleted, final OperativeCaller caller) {
        boolean deleted = DeletedEntries.require(includeDeleted, caller, id);
        Optional<Arbitration> result = persistence.findById(id)
                .filter(arbitration -> deleted || !arbitration.isDeleted())
                .filter(arbitration -> ArbitrationVisibility.canRead(arbitration, caller));
        log.debug("Resolved arbitration. arbitration={}, found={}", id, result.isPresent());
        return result;
    }

    @Override
    public Page<Arbitration> search(
            final ArbitrationFilter filter, final PageRequest request, final OperativeCaller caller) {
        if (caller.isAnonymous()) {
            log.info("Arbitrations not searched: the caller is anonymous.");
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        DeletedEntries.require(filter.includeDeleted(), caller, null);
        UUID viewer = ArbitrationVisibility.readsAll(caller) ? null : caller.viewer();
        Page<Arbitration> result = persistence.search(filter, viewer, request);
        log.debug("Searched arbitrations. viewer={}, page={}/{}, total={}",
                viewer, result.page(), result.totalPages(), result.totalElements());
        return result;
    }

    @Override
    public boolean mayStart(final ArbitrationSubject subject, final OperativeCaller caller) {
        if (caller.isAnonymous() || caller.profileId() == null || subject == null || !subject.isComplete()) {
            return false;
        }
        return subjects.resolve(subject)
                .filter(involvement -> !involvement.judgeMissing())
                .filter(involvement -> involvement.involved().contains(caller.profileId()) || isOrga(caller))
                .isPresent();
    }

    // ---- changing ----

    @Override
    public Arbitration create(final Arbitration draft, final String historyEntry, final OperativeCaller caller) {
        log.debug("Creating arbitration. subject={}, caller={}", draft.getSubject(), caller.logId());
        if (caller.isAnonymous() || caller.profileId() == null) {
            // The starter of an arbitration is a user profile (ADR-056); a caller without one cannot start it.
            log.info("Arbitration not created: the caller has no user profile. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        ArbitrationSubject subject = draft.getSubject();
        if (subject == null || !subject.isComplete()) {
            throw invalid(null, List.of(Violation.of("subject", Violation.REQUIRED)));
        }
        ArbitrationSubjects.Involvement involvement = subjects.resolve(subject).orElseThrow(() -> {
            log.info("Arbitration not created: unknown subject. type={}, id={}", subject.type(), subject.id());
            return new ArbitrationSubjectNotFoundException(subject.type(), subject.id());
        });
        boolean involved = involvement.involved().contains(caller.profileId());
        if (!involved && !isOrga(caller)) {
            // A caller who is neither involved nor an orga gets the answer of a missing subject, so the answer never
            // reveals an arbitration, a blocklist entry, a debrief, or a report that the caller may not see.
            log.info("Arbitration not created: the caller is not involved. caller={}, type={}",
                    caller.logId(), subject.type());
            throw new ArbitrationSubjectNotFoundException(subject.type(), subject.id());
        }
        if (involvement.judgeMissing()) {
            throw invalid(null, List.of(Violation.of("subject", ArbitrationPolicy.NO_JUDGE)));
        }

        Arbitration toSave = draft.asNew(caller.profileId(), parties(involvement, involved, caller), clock);
        List<Violation> violations = new ArrayList<>(policy.violationsOf(toSave));
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            throw invalid(null, violations);
        }
        Arbitration saved = persistence.save(toSave);
        publish(DcisChange.CREATED, saved, HistoryOwner.of(toSave), HistoryAction.CREATED, historyEntry, caller);
        events.publish(new ArbitrationJudgeNeeded(saved.getId(), null));
        events.publish(new ArbitrationCreated(saved.getId()));
        log.info("Arbitration created. arbitration={}, type={}, caller={}", saved.getId(), subject.type(),
                caller.logId());
        return persistence.findById(saved.getId()).orElse(saved);
    }

    /**
     * An involved caller is the claimant; the challenged users are respondents. An orga who is not involved starts
     * the arbitration for the involved users, who become parties with the role {@code OTHER}.
     */
    private static List<ArbitrationParty> parties(
            final ArbitrationSubjects.Involvement involvement, final boolean involved, final OperativeCaller caller) {
        Map<UUID, ArbitrationPartyRole> result = new LinkedHashMap<>();
        if (involved) {
            result.put(caller.profileId(), ArbitrationPartyRole.CLAIMANT);
        } else {
            involvement.involved().stream().sorted()
                    .filter(profile -> !involvement.respondents().contains(profile))
                    .forEach(profile -> result.put(profile, ArbitrationPartyRole.OTHER));
        }
        involvement.respondents().stream().sorted()
                .forEach(profile -> result.putIfAbsent(profile, ArbitrationPartyRole.RESPONDENT));
        return result.entrySet().stream().map(entry -> ArbitrationParty.of(entry.getKey(), entry.getValue())).toList();
    }

    @Override
    public Arbitration update(
            final UUID id, final Arbitration changes, final ArbitrationShown shown, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Changing arbitration. arbitration={}, caller={}", id, caller.logId());
        Arbitration stored = requireEditable(id, caller);
        if (shown != null && !shown.sameJudgment(stored)) {
            // Nobody changes the claim or the parties below a judgment without knowing it.
            throw changedMeanwhile(stored);
        }
        requireNoStandingConflict(stored, caller);

        Arbitration toSave = stored.withDetailsOf(shown == null ? changes
                : changes.toBuilder().clearParties().parties(mergedParties(stored, changes, shown)).build(), clock);
        List<Violation> violations = new ArrayList<>(policy.violationsOf(toSave));
        List<UUID> parties = toSave.partyIds().stream().filter(Objects::nonNull).sorted().toList();
        Set<UUID> known = profiles.findAllById(parties).stream().map(UserProfile::getId)
                .collect(Collectors.toSet());
        parties.stream().filter(party -> !known.contains(party))
                .forEach(party -> violations.add(Violation.of("parties", UserProfilePolicy.UNKNOWN_USER, party)));
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            throw invalid(id, violations);
        }
        Arbitration result = persistence.save(toSave);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(toSave), HistoryAction.MODIFIED, historyEntry, caller);
        if (!stored.partyIds().equals(result.partyIds()) && result.getJudge() != null
                && assignment.isBarred(result, result.getJudge())) {
            result = releaseJudge(result, HistoryAction.JUDGE_BARRED, caller);
        }
        log.info("Arbitration changed. arbitration={}, caller={}", id, caller.logId());
        return result;
    }

    /**
     * Defence in depth: a presiding judge with a conflict that a party cannot create alone, the judge being a party or
     * a pair on the arbitration-blocklist, changes and concludes nothing. The blacklists of the user profiles do not
     * count here, so a party cannot block the judgment by a later blacklist entry (ADR-060).
     */
    private void requireNoStandingConflict(final Arbitration stored, final OperativeCaller caller) {
        if (stored.isPresidedBy(caller.profileId()) && assignment.hasStandingConflict(stored, caller.profileId())) {
            log.info("Arbitration not changed: the presiding judge has a conflict. arbitration={}, caller={}",
                    stored.getId(), caller.logId());
            throw new ArbitrationJudgeConflictException(stored.getId());
        }
    }

    @Override
    public Arbitration conclude(
            final UUID id, final String judgment, final ArbitrationShown shown, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Concluding arbitration. arbitration={}, caller={}", id, caller.logId());
        Arbitration stored = requireEditable(id, caller);
        if (!shown.matches(stored)) {
            throw changedMeanwhile(stored);
        }
        requireNoStandingConflict(stored, caller);
        List<Violation> violations = new ArrayList<>();
        if (judgment == null || judgment.isBlank()) {
            violations.add(Violation.of("judgment", Violation.REQUIRED));
        }
        Arbitration toSave = stored.conclude(judgment == null ? null : judgment.strip(), clock);
        violations.addAll(policy.violationsOf(toSave));
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            throw invalid(id, violations);
        }
        boolean first = !stored.isConcluded();
        Arbitration result = persistence.save(toSave);
        publish(first ? DcisChange.CONCLUDED : DcisChange.UPDATED, result, HistoryOwner.of(toSave),
                first ? HistoryAction.CONCLUDED : HistoryAction.MODIFIED, historyEntry, caller);
        log.info("Arbitration concluded. arbitration={}, replaced={}, caller={}", id, !first, caller.logId());
        return result;
    }

    @Override
    public void delete(final UUID id, final OperativeCaller caller) {
        log.debug("Deleting arbitration. arbitration={}, caller={}", id, caller.logId());
        Optional<Arbitration> stored = persistence.findById(id)
                .filter(arbitration -> ArbitrationVisibility.canRead(arbitration, caller));
        if (stored.isEmpty()) {
            log.info("Arbitration not deleted: not found. arbitration={}", id);
            return;
        }
        if (!ArbitrationVisibility.canDeleteOrAssign(caller)) {
            log.info("Arbitration not deleted: the caller is no admin. arbitration={}, caller={}", id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        if (stored.get().isDeleted()) {
            return;
        }
        Arbitration saved = persistence.save(stored.get().delete(clock));
        publish(DcisChange.DELETED, saved, HistoryOwner.of(stored.get()), HistoryAction.DELETED, null, caller);
        log.info("Arbitration deleted. arbitration={}, caller={}", id, caller.logId());
    }

    @Override
    public Arbitration restore(final UUID id, final OperativeCaller caller) {
        log.debug("Restoring arbitration. arbitration={}, caller={}", id, caller.logId());
        Arbitration stored = persistence.findById(id)
                .filter(arbitration -> ArbitrationVisibility.canRead(arbitration, caller))
                .orElseThrow(() -> notFound(id));
        authorizeEdit(stored, caller);
        if (!stored.isDeleted()) {
            return stored;
        }
        Arbitration result = persistence.save(stored.restore(clock));
        publish(DcisChange.UPDATED, result, HistoryOwner.of(stored), HistoryAction.RESTORED, null, caller);
        if (result.isActive() && result.getJudge() == null) {
            events.publish(new ArbitrationJudgeNeeded(id, null));
            result = persistence.findById(id).orElse(result);
        } else if (result.isActive() && !holdsJudgeRole(result.getJudge())) {
            // The judge lost the role or was deactivated while the arbitration was deleted.
            result = releaseJudge(result, HistoryAction.JUDGE_REMOVED, caller);
        } else if (result.isActive() && assignment.isBarred(result, result.getJudge())) {
            // The parties put the judge on a blacklist or a blocklist while the arbitration was deleted.
            result = releaseJudge(result, HistoryAction.JUDGE_BARRED, caller);
        }
        log.info("Arbitration restored. arbitration={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public Arbitration assignJudge(
            final UUID id, final UUID judge, final UUID expected, final OperativeCaller caller) {
        log.debug("Assigning judge by hand. arbitration={}, judge={}, caller={}", id, judge, caller.logId());
        Arbitration stored = requireReadable(id, caller);
        if (!ArbitrationVisibility.canDeleteOrAssign(caller)) {
            log.info("Judge not assigned: the caller is no admin. arbitration={}, caller={}", id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        if (!Objects.equals(expected, stored.getJudge())) {
            throw changedMeanwhile(stored);
        }
        if (stored.isConcluded()) {
            throw invalid(id, List.of(Violation.of("judge", ArbitrationPolicy.CONCLUDED)));
        }
        if (!holdsJudgeRole(judge)) {
            throw invalid(id, List.of(Violation.of("judge", ArbitrationPolicy.NOT_A_JUDGE)));
        }
        if (assignment.isBarred(stored, judge)) {
            log.info("Judge not assigned: the judge is barred. arbitration={}, judge={}", id, judge);
            throw new ArbitrationJudgeConflictException(id);
        }
        if (stored.isPresidedBy(judge)) {
            return stored;
        }
        Arbitration result = persistence.save(stored.withJudge(judge, clock));
        publishAction(DcisChange.JUDGE_ASSIGNED, result, HistoryAction.JUDGE_ASSIGNED, caller, judge);
        events.publish(new ArbitrationJudgeAssigned(id, judge, false));
        log.info("Judge assigned by hand. arbitration={}, judge={}, caller={}", id, judge, caller.logId());
        return result;
    }

    @Override
    public Arbitration addBlock(final UUID id, final UUID first, final UUID second, final OperativeCaller caller) {
        Arbitration stored = requireForBlocklist(id, caller);
        ArbitrationBlock block = ArbitrationBlock.of(first, second, caller.profileId());
        if (stored.getBlocklist().contains(block)) {
            return stored;
        }
        Arbitration toSave = stored.withBlock(block, clock);
        List<Violation> violations = policy.violationsOf(toSave);
        if (!violations.isEmpty()) {
            throw invalid(id, violations);
        }
        Arbitration result = persistence.save(toSave);
        publishAction(DcisChange.UPDATED, result, HistoryAction.BLOCK_ADDED, caller, block.first(), block.second());
        log.info("User pair added to the arbitration-blocklist. arbitration={}, caller={}", id, caller.logId());
        return result;
    }

    @Override
    public Arbitration removeBlock(final UUID id, final UUID first, final UUID second, final OperativeCaller caller) {
        Arbitration stored = requireForBlocklist(id, caller);
        Optional<ArbitrationBlock> block = stored.block(first, second);
        if (block.isEmpty()) {
            return stored;
        }
        Arbitration result = persistence.save(stored.withoutBlock(first, second, clock));
        publishAction(DcisChange.UPDATED, result, HistoryAction.BLOCK_REMOVED, caller, block.get().first(),
                block.get().second());
        log.info("User pair removed from the arbitration-blocklist. arbitration={}, caller={}", id, caller.logId());
        return result;
    }

    // ---- helpers ----

    /**
     * Removes the preceding judge, writes the reason into the history, and asks for a new judge with the former judge
     * excluded; the listener assigns it in the same transaction.
     */
    private Arbitration releaseJudge(final Arbitration arbitration, final HistoryAction reason,
                                     final OperativeCaller caller) {
        UUID judge = arbitration.getJudge();
        Arbitration saved = persistence.save(arbitration.withoutJudge(clock));
        publishAction(DcisChange.UPDATED, saved, reason, caller, judge);
        events.publish(new ArbitrationJudgeNeeded(arbitration.getId(), judge));
        log.info("Preceding judge released. arbitration={}, judge={}, reason={}", arbitration.getId(), judge, reason);
        return persistence.findById(arbitration.getId()).orElse(arbitration.withoutJudge(clock));
    }

    /** Publishes the domain event of a change; the history entry comes from it (ADR-053). */
    private void publish(
            final DcisChange change, final Arbitration changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new ArbitrationEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
    }

    /**
     * Publishes the domain event of a use case with a default text of its own that names other objects by their ids
     * (ADR-060); its listener writes the entry in this transaction.
     */
    private void publishAction(
            final DcisChange change, final Arbitration changed, final HistoryAction action,
            final OperativeCaller caller, final Object... arguments) {
        events.publish(new ArbitrationEvent(change, changed, EventHistory.of(caller.profileId(), null,
                HistoryEntries.action(HistoryOwner.of(changed), action, arguments))));
    }

    private static boolean isOrga(final OperativeCaller caller) {
        return caller.roles().contains(ORGA_ROLE);
    }

    /** {@code true} if the user profile exists, is active, and holds the role {@code JUDGE}. */
    private boolean holdsJudgeRole(final UUID judge) {
        return judge != null && profiles.findById(judge)
                .filter(profile -> !profile.isDeleted() && profile.hasRole(UserRole.JUDGE)).isPresent();
    }

    /** An arbitration that is deleted, or that the caller may not see, answers like a missing one. */
    private Arbitration requireReadable(final UUID id, final OperativeCaller caller) {
        return persistence.findById(id)
                .filter(arbitration -> !arbitration.isDeleted())
                .filter(arbitration -> ArbitrationVisibility.canRead(arbitration, caller))
                .orElseThrow(() -> notFound(id));
    }

    private Arbitration requireEditable(final UUID id, final OperativeCaller caller) {
        Arbitration result = requireReadable(id, caller);
        authorizeEdit(result, caller);
        return result;
    }

    private Arbitration requireForBlocklist(final UUID id, final OperativeCaller caller) {
        if (id == null) {
            // Every entry of the arbitration-blocklist belongs to an arbitration.
            throw invalid(null, List.of(Violation.of("arbitration", Violation.REQUIRED)));
        }
        if (!ArbitrationVisibility.canManageBlocklist(caller) || !actsAsAdminOrActiveJudge(caller)) {
            log.info("Arbitration-blocklist not changed: the caller is neither an active judge nor an admin. "
                    + "arbitration={}, caller={}", id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        Arbitration result = requireReadable(id, caller);
        if (result.isParty(caller.profileId()) && !ArbitrationVisibility.isAdmin(caller)) {
            // Conflict of interest: a judge who is a party never changes the blocklist of the arbitration.
            log.info("Arbitration-blocklist not changed: the judge is a party. arbitration={}, caller={}",
                    id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        return result;
    }

    /**
     * An admin acts by the role; a judge acts only while the user profile is active and holds the role {@code JUDGE},
     * so a deactivated judge with an old session changes nothing.
     */
    private boolean actsAsAdminOrActiveJudge(final OperativeCaller caller) {
        return ArbitrationVisibility.isAdmin(caller) || holdsJudgeRole(caller.profileId());
    }

    private void authorizeEdit(final Arbitration arbitration, final OperativeCaller caller) {
        if (!ArbitrationVisibility.canEdit(arbitration, caller) || !actsAsAdminOrActiveJudge(caller)) {
            log.info("Arbitration not changed: the caller is neither the preceding judge nor an admin. "
                    + "arbitration={}, caller={}", arbitration.getId(), caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), arbitration.getId());
        }
    }

    /**
     * The parties after the change of a form: a party that somebody else removed does not come back, and a party that
     * somebody else added stays.
     */
    private static List<ArbitrationParty> mergedParties(
            final Arbitration stored, final Arbitration changes, final ArbitrationShown shown) {
        Map<UUID, ArbitrationParty> present = byProfile(stored);
        Map<UUID, ArbitrationParty> submitted = byProfile(changes);
        return ShownEntries.merge(present.keySet(), shown.parties(), submitted.keySet()).stream()
                .map(profile -> submitted.getOrDefault(profile, present.get(profile))).toList();
    }

    private static Map<UUID, ArbitrationParty> byProfile(final Arbitration arbitration) {
        Map<UUID, ArbitrationParty> result = new LinkedHashMap<>();
        arbitration.getParties().forEach(party -> result.putIfAbsent(party.getProfile(), party));
        return result;
    }

    /** The rejection of a decision about a state that the caller did not see. */
    private static ConcurrentChangeException changedMeanwhile(final Arbitration stored) {
        log.info("Arbitration not changed: not in the state that the caller saw. arbitration={}", stored.getId());
        return new ConcurrentChangeException(HistoryOwnerType.ARBITRATION, stored.getId());
    }

    private static ArbitrationNotFoundException notFound(final UUID id) {
        log.info("Arbitration not found. arbitration={}", id);
        return new ArbitrationNotFoundException(id);
    }

    /** The rejection of invalid data; the caller throws it, so the rejection is visible where it happens. */
    private static InvalidArbitrationException invalid(final UUID id, final List<Violation> violations) {
        log.info("Arbitration not saved: data is invalid. arbitration={}, errors={}", id, violations);
        return new InvalidArbitrationException(violations);
    }
}
