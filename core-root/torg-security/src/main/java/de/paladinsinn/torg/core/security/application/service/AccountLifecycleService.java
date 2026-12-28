/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.service;

import de.paladinsinn.torg.core.security.application.port.in.AccountLifecycle;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccess;
import de.paladinsinn.torg.core.security.application.port.in.ProfileAccessDeniedException;
import de.paladinsinn.torg.core.security.application.port.in.ProfileNotFoundException;
import de.paladinsinn.torg.core.security.application.port.in.SecurityCaller;
import de.paladinsinn.torg.core.security.application.port.out.LinkCodePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfileEventPublisher;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePersistencePort;
import de.paladinsinn.torg.core.security.application.port.out.UserProfilePurgeHook;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryEvent;
import de.paladinsinn.torg.core.security.domain.ProfileHistoryType;
import de.paladinsinn.torg.core.security.domain.UserProfile;
import de.paladinsinn.torg.core.security.domain.event.UserProfileChanged;
import de.paladinsinn.torg.core.security.domain.event.UserProfileClosed;
import de.paladinsinn.torg.core.security.domain.event.UserProfileDeleted;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The account lifecycle of the user profiles (data protection concept, ADR-064): closing, retention hold, and purging
 * after the retention. The operational entry point calls the methods without caller, whose history events have no
 * creator; the web calls the methods with caller, which check the caller. Closing an account publishes
 * {@link UserProfileClosed} in the transaction of the closing, and the purge publishes one {@link UserProfileDeleted}
 * per deleted profile in the transaction of the purge. The purge hooks of the application ({@link UserProfilePurgeHook})
 * run for each profile after it is locked and before it is deleted.
 */
@Slf4j
@RequiredArgsConstructor
public class AccountLifecycleService implements AccountLifecycle {
    @NonNull
    private final UserProfilePersistencePort profiles;
    @NonNull
    private final LinkCodePersistencePort codes;
    @NonNull
    private final ProfileAccess access;
    /** How long a closed account is kept. */
    @NonNull
    private final Period retention;
    @NonNull
    private final Clock clock;
    @NonNull
    private final Supplier<UUID> ids;
    /** Publishes the closing and the deletion of an account. */
    @NonNull
    private final UserProfileEventPublisher events;
    /** The hooks of the application that run before an account is deleted, in this order. */
    @NonNull
    private final List<UserProfilePurgeHook> purgeHooks;

    /**
     * A use case that publishes no events.
     *
     * @param profiles  the profiles.
     * @param codes     the link codes.
     * @param access    who sees and changes what.
     * @param retention how long a closed account is kept.
     * @param clock     the clock.
     * @param ids       the ids of the history events.
     */
    public AccountLifecycleService(final UserProfilePersistencePort profiles, final LinkCodePersistencePort codes,
                                   final ProfileAccess access, final Period retention, final Clock clock,
                                   final Supplier<UUID> ids) {
        this(profiles, codes, access, retention, clock, ids, UserProfileEventPublisher.NONE);
    }

    /**
     * A use case without purge hooks.
     *
     * @param profiles  the profiles.
     * @param codes     the link codes.
     * @param access    who sees and changes what.
     * @param retention how long a closed account is kept.
     * @param clock     the clock.
     * @param ids       the ids of the history events.
     * @param events    publishes the closing and the deletion of an account.
     */
    public AccountLifecycleService(final UserProfilePersistencePort profiles, final LinkCodePersistencePort codes,
                                   final ProfileAccess access, final Period retention, final Clock clock,
                                   final Supplier<UUID> ids, final UserProfileEventPublisher events) {
        this(profiles, codes, access, retention, clock, ids, events, List.of());
    }

    @Override
    public boolean close(final UUID id) {
        Optional<UserProfile> stored = profiles.findById(id);
        if (stored.isEmpty()) {
            log.info("Account not closed: unknown profile. profile={}", id);
            return false;
        }
        if (!stored.get().isClosed()) {
            UserProfile closed = stored.get().close(retention, clock);
            profiles.save(closed, ProfileHistoryEvent.of(ids.get(), id, null, ProfileHistoryType.CLOSED,
                    "purge after: " + closed.getPurgeAfter(), clock));
            events.publish(new UserProfileClosed(id, closed.getRoles(), null, clock.instant()));
            log.info("Account closed. profile={}, purgeAfter={}", id, closed.getPurgeAfter());
        }
        return true;
    }

    @Override
    public boolean setRetentionHold(final UUID id, final boolean held) {
        Optional<UserProfile> stored = profiles.findById(id);
        if (stored.isEmpty()) {
            log.info("Retention hold not changed: unknown profile. profile={}", id);
            return false;
        }
        if (stored.get().isRetentionHold() != held) {
            profiles.save(stored.get().withRetentionHold(held, clock), ProfileHistoryEvent.of(ids.get(), id, null,
                    held ? ProfileHistoryType.RETENTION_HOLD_SET : ProfileHistoryType.RETENTION_HOLD_RELEASED, null,
                    clock));
            log.info("Retention hold changed. profile={}, held={}", id, held);
        }
        return true;
    }

    @Override
    public UserProfile close(final UUID id, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, profiles);
        UserProfile stored = profiles.findById(id).filter(found -> access.manages(caller, found))
                .orElseThrow(() -> new ProfileNotFoundException(id));
        if (!access.closes(caller, stored)) {
            log.info("Account not closed: an admin does not close the own account. profile={}", id);
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        if (stored.isClosed()) {
            return stored;
        }
        UserProfile closed = stored.close(retention, clock);
        UserProfile result = profiles.save(closed, ProfileHistoryEvent.of(ids.get(), id, caller.profileId(),
                ProfileHistoryType.CLOSED, "purge after: " + closed.getPurgeAfter(), clock));
        events.publish(new UserProfileClosed(id, closed.getRoles(), caller.profileId(), clock.instant()));
        log.info("Account closed. profile={}, caller={}, purgeAfter={}", id, caller.logId(), closed.getPurgeAfter());
        return result;
    }

    @Override
    public UserProfile setRetentionHold(final UUID id, final boolean held, final SecurityCaller requester) {
        SecurityCaller caller = CurrentCaller.of(requester, id, profiles);
        if (!access.isAdmin(caller)) {
            log.info("Retention hold denied: the caller is no admin. profile={}, caller={}", id, caller.logId());
            throw new ProfileAccessDeniedException(caller.logId(), id);
        }
        UserProfile stored = profiles.findById(id).orElseThrow(() -> new ProfileNotFoundException(id));
        if (stored.isRetentionHold() == held) {
            return stored;
        }
        UserProfile result = profiles.save(stored.withRetentionHold(held, clock), ProfileHistoryEvent.of(ids.get(),
                id, caller.profileId(), held ? ProfileHistoryType.RETENTION_HOLD_SET
                        : ProfileHistoryType.RETENTION_HOLD_RELEASED, null, clock));
        events.publish(new UserProfileChanged(id, held ? ProfileHistoryType.RETENTION_HOLD_SET
                : ProfileHistoryType.RETENTION_HOLD_RELEASED, caller.profileId(), clock.instant()));
        log.info("Retention hold changed. profile={}, held={}, caller={}", id, held, caller.logId());
        return result;
    }

    @Override
    public int purge() {
        Instant now = clock.instant();
        List<UUID> purged;
        if (purgeHooks.isEmpty()) {
            purged = profiles.purge(now);
            purged.forEach(id -> events.publish(new UserProfileDeleted(id, now)));
        } else {
            // Every account goes through the hooks before it is deleted, all in the one transaction of this call.
            purged = profiles.findPurgeDue(now).stream().filter(id -> purgeOne(id, now)).toList();
        }
        int expiredCodes = codes.purgeExpired(now);
        log.info("Accounts purged. profiles={}, expiredLinkCodes={}", purged.size(), expiredCodes);
        return purged.size();
    }

    @Override
    public int purgeExpiredLinkCodes() {
        int expiredCodes = codes.purgeExpired(clock.instant());
        log.info("Expired link codes purged. expiredLinkCodes={}", expiredCodes);
        return expiredCodes;
    }

    @Override
    public List<UUID> findPurgeDue() {
        return profiles.findPurgeDue(clock.instant());
    }

    @Override
    public boolean purge(final UUID id) {
        return purgeOne(id, clock.instant());
    }

    /** Locks, runs the hooks, deletes, and publishes; the caller provides the transaction. */
    private boolean purgeOne(final UUID id, final Instant now) {
        if (!profiles.lockIfPurgeDue(id, now)) {
            log.info("Account not purged: unknown, restored, on hold, or not due. profile={}", id);
            return false;
        }
        purgeHooks.forEach(hook -> hook.beforePurge(id));
        profiles.delete(id);
        events.publish(new UserProfileDeleted(id, now));
        log.info("Account purged. profile={}, hooks={}", id, purgeHooks.size());
        return true;
    }
}
