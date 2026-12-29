/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.out.ProfileHistoryPersistencePort;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.event.RoleChangeCause;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileCreated;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import de.paladinsinn.torg.core.security.domain.event.UserProfileEvent;
import de.paladinsinn.torg.core.security.domain.event.UserProfileLocked;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRenamed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileRolesChanged;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The one writer of the history of the user profiles (ADR-053, ADR-064): it turns the event of a change into the entry of
 * the change. The entry has the time of the event, and the acting profile of the event is its creator. The texts name
 * roles, key prefixes, and field names only. Only the manual entries of the users have another way, because saving
 * them is the action itself ({@link UserProfileService#addHistoryEntry}).
 */
@Slf4j
@RequiredArgsConstructor
public class ProfileHistoryRecorder {
    private static final String NONE = "none";
    private static final Map<RoleChangeCause, ProfileHistoryType> ROLE_TYPES = Map.of(
            RoleChangeCause.CHANGED, ProfileHistoryType.ROLES_CHANGED,
            RoleChangeCause.RESIGNED, ProfileHistoryType.ROLE_RESIGNED,
            RoleChangeCause.RELOADED, ProfileHistoryType.ROLES_RELOADED,
            RoleChangeCause.SYNCHRONIZED, ProfileHistoryType.ROLES_SYNCHRONIZED,
            RoleChangeCause.API_KEY_CHECK, ProfileHistoryType.ROLES_SYNCHRONIZED);

    @NonNull
    private final ProfileHistoryPersistencePort history;
    /** The ids of the entries. */
    @NonNull
    private final Supplier<UUID> ids;

    /**
     * @param event the event of a change of a profile.
     * @return the entry of the change, not stored yet; empty for an event without an entry of its own.
     */
    public Optional<ProfileHistoryEvent> entryOf(final UserProfileEvent event) {
        return switch (event) {
            case UserProfileCreated created -> Optional.of(entry(event, ProfileHistoryType.CREATED,
                    "roles: " + names(created.roles())));
            case UserProfileChanged changed -> changedEntry(changed);
            case UserProfileRolesChanged roles -> Optional.of(rolesEntry(roles));
            case UserProfileClosed closed -> Optional.of(entry(event, ProfileHistoryType.CLOSED,
                    "purge after: " + closed.purgeAfter()));
            // A UserProfileChanged comes with the first two; a deleted profile has no history any more.
            case UserProfileRenamed ignored -> Optional.empty();
            case UserProfileLocked ignored -> Optional.empty();
            case UserProfileDeleted ignored -> Optional.empty();
        };
    }

    /**
     * Stores an entry; joins the current transaction. It reads the profiles again: a profile that was purged after the
     * event gets no entry, and a purged creator is not named.
     *
     * @param entry the entry of a change.
     * @param time  the time of the entry.
     */
    public void store(final ProfileHistoryEvent entry, final Instant time) {
        store(entry, time, null);
    }

    /**
     * Stores an entry like {@link #store(ProfileHistoryEvent, Instant)}, with the revision of the change.
     *
     * @param entry    the entry of a change.
     * @param time     the time of the entry.
     * @param revision the revision of the change log (ADR-066); {@code null} if the change has none.
     */
    public void store(final ProfileHistoryEvent entry, final Instant time, final Long revision) {
        Set<UUID> profiles = new TreeSet<>(Set.of(entry.profileId()));
        if (entry.creatorProfileId() != null) {
            profiles.add(entry.creatorProfileId());
        }
        Set<UUID> purged = history.lockProfiles(profiles);
        if (purged.contains(entry.profileId())) {
            log.debug("No history entry for a purged user profile. profile={}", entry.profileId());
            return;
        }
        UUID creator = entry.creatorProfileId() == null || purged.contains(entry.creatorProfileId()) ? null
                : entry.creatorProfileId();
        history.append(new ProfileHistoryEvent(entry.id(), entry.profileId(), creator, entry.type(), entry.data(), time,
                entry.visibility(), revision));
        log.debug("Recorded history of a user profile. profile={}, type={}", entry.profileId(), entry.type());
    }

    private Optional<ProfileHistoryEvent> changedEntry(final UserProfileChanged event) {
        return switch (event.change()) {
            // The use case of the manual entries has stored the entry already.
            case NOTE -> Optional.empty();
            case USER_NAME_CHANGED -> Optional.of(entry(event, event.change(), "user name changed"));
            default -> Optional.of(entry(event, event.change(), event.details()));
        };
    }

    private ProfileHistoryEvent rolesEntry(final UserProfileRolesChanged event) {
        Set<String> granted = event.granted();
        Set<String> revoked = event.revoked();
        String changes = "granted: " + names(granted) + "; revoked: " + names(revoked);
        String text = switch (event.cause()) {
            // The identity provider leads: a resignation may take over other differences of the roles as well.
            case RESIGNED -> granted.isEmpty() && revoked.size() == 1 ? "resigned: " + names(revoked)
                    : "resigned; " + changes;
            case API_KEY_CHECK -> "API key check; " + changes;
            case CHANGED, RELOADED, SYNCHRONIZED -> event.userNameChanged() ? changes + "; user name changed" : changes;
        };
        // The check of an API key happens at a request of the owner, like the synchronisation at a login.
        UUID creator = event.cause() == RoleChangeCause.API_KEY_CHECK ? event.profileId() : event.actorProfileId();
        return new ProfileHistoryEvent(ids.get(), event.profileId(), creator, ROLE_TYPES.get(event.cause()), text,
                event.occurredAt());
    }

    private ProfileHistoryEvent entry(final UserProfileEvent event, final ProfileHistoryType type, final String data) {
        return new ProfileHistoryEvent(ids.get(), event.profileId(), event.actorProfileId(), type, data,
                event.occurredAt());
    }

    /**
     * @param roles role names.
     * @return the names in alphabetical order, or {@code none}.
     */
    static String names(final Set<String> roles) {
        return roles.isEmpty() ? NONE : String.join(", ", new TreeSet<>(roles));
    }
}
