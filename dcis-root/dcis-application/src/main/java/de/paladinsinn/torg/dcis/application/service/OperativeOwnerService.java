/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerQuery;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfileSearch;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.NewsConsentChange;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent.OwnerChange;
import de.paladinsinn.torg.dcis.domain.model.HistoryEntry;
import de.paladinsinn.torg.dcis.domain.model.Operative;
import de.paladinsinn.torg.dcis.domain.model.UserProfile;
import de.paladinsinn.torg.dcis.domain.model.UserProfilePolicy;
import de.paladinsinn.torg.dcis.domain.model.UserRole;
import de.paladinsinn.torg.dcis.domain.model.Violation;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Assigns an operative to another owner (ADR-041): ORGA, JUDGE, and ADMIN give every operative, active, retired, or
 * deleted, the user profile of a handler as new owner. The use case writes no history: it publishes the event of the
 * operative with both owners, from which the history recorder derives the entries (ADR-053). The persistence compares the
 * version of the operative when it saves it, so a change of another user in between is refused (to-do 37).
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class OperativeOwnerService implements OperativeOwnerCommand, OperativeOwnerQuery {
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final UserProfilePersistencePort profiles;
    /** Hands an uploaded portrait of the former owner over to the new one (ADR-042). */
    @NonNull
    private final TitleImages titleImages;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

    @Override
    public List<UserProfile> candidates(final OperativeCaller caller) {
        if (!OperativeVisibility.canAssignOwner(null, caller)) {
            log.info("Candidates for an owner not listed: the caller assigns no operatives. caller={}", caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), null);
        }
        List<UserProfile> result = profiles.findAll(
                new UserProfileSearch(UserRole.HANDLER, true, null, null, false));
        log.debug("Listed the candidates for an owner. caller={}, count={}", caller.logId(), result.size());
        return result;
    }

    @Override
    public Operative assignOwner(
            final String faction, final UUID id, final UUID owner, final String historyEntry,
            final OperativeCaller caller) {
        log.debug("Assigning owner of operative. faction={}, operative={}, caller={}", faction, id, caller.logId());
        Operative stored = operatives.findById(id).filter(operative -> operative.getFaction().equals(faction))
                .orElseThrow(() -> {
                    log.info("Operative not found. faction={}, operative={}", faction, id);
                    return new OperativeNotFoundException(faction, id);
                });
        if (!OperativeVisibility.canAssignOwner(stored, caller)) {
            log.info("Operative owner not assigned: the caller is neither orga, judge, nor admin. operative={}, caller={}",
                    id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        if (stored.isOwnedBy(owner)) {
            log.info("Operative owner not assigned: the profile owns it already. operative={}, caller={}", id,
                    caller.logId());
            return stored;
        }

        List<Violation> violations = new ArrayList<>(violationsOf(owner));
        if (violations.isEmpty() && operatives.existsByOwnerAndName(owner, stored.getName(), id)) {
            // The name is unique among the operatives of an owner (unique constraint of the database).
            violations.add(Violation.of("name", Violation.NAME_TAKEN));
        }
        violations.addAll(HistoryEntry.violationsOf("historyEntry", historyEntry));
        if (!violations.isEmpty()) {
            log.info("Operative owner not assigned: data is invalid. operative={}, errors={}", id, violations);
            throw InvalidOperativeException.of(violations);
        }

        String portrait = titleImages.handOver(stored.getPortraitUrl(), id, stored.getOwner(), owner);
        Operative result = operatives.save(
                stored.assignOwner(owner, clock).toBuilder().portraitUrl(portrait).build());
        // The recorder derives the history entries of the operative and of both profiles from the event (ADR-053).
        // The consent to the naming in Core Earth News ends with the assignment; the new owner decides anew (ADR-041).
        events.publish(NewsConsentHistory.withEnd(
                new OperativeEvent(DcisChange.UPDATED, result, EventHistory.of(caller.profileId(), historyEntry),
                        new OwnerChange(stored.getOwner(), owner)), stored, NewsConsentChange.ENDED_BY_ASSIGNMENT));
        log.info("Operative owner assigned. operative={}, caller={}", id, caller.logId());
        return result;
    }

    /**
     * The new owner is an active user profile with the role HANDLER (ADR-056). The violations name the profile by its
     * id only, because they are logged and the name of a profile is personal data (ADR-022).
     */
    private List<Violation> violationsOf(final UUID owner) {
        if (owner == null) {
            return List.of(Violation.of("owner", Violation.REQUIRED));
        }
        Optional<UserProfile> profile = profiles.findById(owner).filter(found -> !found.isDeleted());
        if (profile.isEmpty()) {
            return List.of(Violation.of("owner", UserProfilePolicy.UNKNOWN_USER, owner));
        }
        if (!profile.get().hasRole(UserRole.HANDLER)) {
            // The id, never the name: the violations are logged, and a name is personal data (ADR-022).
            return List.of(Violation.of("owner", Violation.NOT_A_HANDLER, owner));
        }
        return List.of();
    }
}
