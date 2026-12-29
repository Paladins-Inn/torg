/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges;
import de.paladinsinn.torg.core.security.application.port.in.ProfileChanges.Change;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryChangeQuery;
import de.paladinsinn.torg.core.security.application.port.in.ProfileHistoryEntryNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeExtension;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort;
import de.paladinsinn.torg.core.security.application.port.out.ProfileChangeLogPort.RecordedChange;
import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The values before and after the action of a history entry of a user profile (ADR-053, ADR-066). The reader needs the right
 * to read the entry and gets the fields that the reader sees on the profile: name, user name, and roles like the lean view;
 * the time zone and the public visibility if the reader manages the profile; the preferred notification channel like the
 * contact data; the lifecycle only as an admin. A field that no rule names stays hidden.
 *
 * <p>A reader who sees the profile only because it is publicly visible gets nothing of the time before: neither a change of
 * the hidden profile nor the values before the change that published it.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class ProfileHistoryChangeService implements ProfileHistoryChangeQuery {
    private static final Set<String> LEAN = Set.of("userName", "name", "roles");
    private static final String PUBLICLY_VISIBLE = "publiclyVisible";
    private static final Set<String> MANAGED = Set.of("timeZone", PUBLICLY_VISIBLE);
    private static final Set<String> CONTACT = Set.of("preferredNotificationChannel");
    private static final Set<String> LIFECYCLE = Set.of("locked", "closedAt", "purgeAfter", "retentionHold");

    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final ProfileHistoryPersistencePort history;
    @NonNull
    private final ProfileChangeLogPort changeLog;
    @NonNull
    private final ProfileAccess access;
    /** The data that the application keeps for a profile. */
    @NonNull
    private final List<ProfileChangeExtension> extensions;

    @Override
    public ProfileChanges changes(final UUID profile, final UUID entry, final SecurityCaller caller) {
        UserProfile found = profiles.findById(profile).filter(candidate -> access.readsHistory(caller, candidate))
                .orElseThrow(() -> new ProfileNotFoundException(profile));
        Long revision = history.findById(entry).filter(event -> event.profileId().equals(profile))
                .filter(event -> access.seesEntry(caller, found, event))
                .flatMap(event -> Optional.ofNullable(event.revision()))
                .orElseThrow(() -> new ProfileHistoryEntryNotFoundException(entry));
        Optional<RecordedChange> recorded = changeLog.find(profile, revision);
        boolean hidden = !access.manages(caller, found) && !access.listsProfiles(caller);
        List<Change> changes = new ArrayList<>();
        if (!hidden || changeLog.wasPubliclyVisible(profile, revision)) {
            recorded.ifPresent(change -> change.changes().stream().filter(field -> sees(field.field(), found, caller))
                    .forEach(changes::add));
            extensions.forEach(extension ->
                    changes.addAll(extension.changes(profile, revision, access.viewer(caller, found))));
        }
        if (hidden && recorded.map(ProfileHistoryChangeService::publishes).orElse(false)) {
            // The change published the profile: its former values were never public.
            changes.replaceAll(change -> new Change(change.field(), null, change.after(), true));
        }
        changes.removeIf(change -> Objects.equals(change.before(), change.after()));
        log.debug("Comparing a user profile. profile={}, entry={}, fields={}, caller={}", profile, entry, changes.size(),
                caller.logId());
        return new ProfileChanges(entry, recorded.map(RecordedChange::created).orElse(false),
                recorded.map(RecordedChange::previousKnown).orElse(true), changes);
    }

    private static boolean publishes(final RecordedChange recorded) {
        return recorded.changes().stream().anyMatch(change -> PUBLICLY_VISIBLE.equals(change.field()));
    }

    private boolean sees(final String field, final UserProfile profile, final SecurityCaller caller) {
        return LEAN.contains(field) || MANAGED.contains(field) && access.manages(caller, profile)
                || CONTACT.contains(field) && access.seesContactData(caller, profile)
                || LIFECYCLE.contains(field) && access.isAdmin(caller);
    }
}
