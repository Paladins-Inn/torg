/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.service;

import de.paladinsinn.torg.dcis.application.port.in.HistoryAction;
import de.paladinsinn.torg.dcis.application.port.in.HistoryOwner;
import de.paladinsinn.torg.dcis.application.port.in.InvalidOperativeException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeAccessDeniedException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeCaller;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotAssignableException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeNotFoundException;
import de.paladinsinn.torg.dcis.application.port.in.OperativeOwnerCommand;
import de.paladinsinn.torg.dcis.application.port.in.OperativeVisibility;
import de.paladinsinn.torg.dcis.application.port.out.DcisEventPort;
import de.paladinsinn.torg.dcis.application.port.out.OperativePersistencePort;
import de.paladinsinn.torg.dcis.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.dcis.domain.event.DcisChange;
import de.paladinsinn.torg.dcis.domain.event.EventHistory;
import de.paladinsinn.torg.dcis.domain.event.OperativeEvent;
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
 * Gives an operative without owner a new owner (ADR-041): JUDGE and ADMIN assign the user profile of a handler to an
 * active operative that nobody owns, for example a pseudonymized operative after its reactivation. The change and its
 * history entry are stored together (ADR-053); the persistence compares the version of the operative when it saves it,
 * so a change of another user in between is refused (to-do 37).
 *
 * @author klenkes74
 * @since 2.2.0
 */
@Slf4j
@RequiredArgsConstructor
public class OperativeOwnerService implements OperativeOwnerCommand {
    @NonNull
    private final OperativePersistencePort operatives;
    @NonNull
    private final UserProfilePersistencePort profiles;
    /** The domain events of the changes; their listeners write the history (ADR-053) and send them (ADR-003). */
    @NonNull
    private final DcisEventPort events;
    @NonNull
    private final Clock clock;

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
            log.info("Operative owner not assigned: the caller is neither judge nor admin. operative={}, caller={}",
                    id, caller.logId());
            throw new OperativeAccessDeniedException(caller.logId(), id);
        }
        if (!stored.isAssignable()) {
            log.info("Operative owner not assigned: owned or retired. operative={}, caller={}", id, caller.logId());
            throw new OperativeNotAssignableException(faction, id);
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

        Operative assigned = stored.assignOwner(owner, clock);
        Operative result = operatives.save(assigned);
        publish(DcisChange.UPDATED, result, HistoryOwner.of(assigned), HistoryAction.OWNER_ASSIGNED, historyEntry,
                caller);
        log.info("Operative owner assigned. operative={}, caller={}", id, caller.logId());
        return result;
    }

    /** Publishes the domain event of a change; its listener writes the history entry in this transaction. */
    private void publish(
            final DcisChange change, final Operative changed, final HistoryOwner owner, final HistoryAction action,
            final String text, final OperativeCaller caller) {
        events.publish(new OperativeEvent(change, changed, EventHistory.of(caller.profileId(), text,
                HistoryEntries.change(owner, action))));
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
