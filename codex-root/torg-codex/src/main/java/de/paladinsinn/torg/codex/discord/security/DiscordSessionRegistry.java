/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * In-memory registrations of Discord users (ADR-038). The key is the Discord user id, the value the authentication
 * produced by the DriveThruRPG authentication provider. That authentication carries the key-free
 * {@code DrivethruToken#sessionCopy()} only; the API key itself is never stored. Entries expire after the configured
 * time to live and vanish on restart.
 *
 * <p>A registration ends at once when the Discord account is linked to a user profile that an admin locked or whose
 * account is closed (ADR-038, ADR-064): {@link #find} asks the suspension check for every stored registration and
 * removes it. If the check fails, the registration stays until its time to live ends, like the last known state of a
 * profile (ADR-064).</p>
 */
@Slf4j
public class DiscordSessionRegistry {

    private final Cache<String, Authentication> sessions;
    /** Tells whether the Discord account is linked to a profile that is not active. */
    private final Predicate<String> suspended;
    /** Told about each registration that a suspension ended. */
    private final List<Consumer<String>> suspensionListeners = new CopyOnWriteArrayList<>();

    /**
     * Registrations without a suspension check, for a bot without user profiles.
     *
     * @param timeToLive lifetime of a registration
     * @param ticker     time source of the cache
     */
    // Explicit constructor: the session cache is built from the parameters, which are no fields.
    public DiscordSessionRegistry(final Duration timeToLive, final Ticker ticker) {
        this(timeToLive, ticker, discordUserId -> false);
    }

    /**
     * @param timeToLive lifetime of a registration
     * @param ticker     time source of the cache
     * @param suspended  whether the Discord account is linked to a locked or closed user profile
     */
    // Explicit constructor: the session cache is built from the parameters, which are no fields.
    public DiscordSessionRegistry(final Duration timeToLive, final Ticker ticker, final Predicate<String> suspended) {
        this.sessions = Caffeine.newBuilder()
                .expireAfterWrite(timeToLive)
                .ticker(ticker)
                .build();
        this.suspended = suspended;
    }

    /** Stores or replaces the registration of a Discord user. */
    public void register(final String discordUserId, final Authentication authentication) {
        sessions.put(discordUserId, authentication);
    }

    /**
     * Returns the registration of a Discord user, if it is still valid. A registration of a suspended Discord account
     * ends here, and the suspension listeners are told.
     */
    public Optional<Authentication> find(final String discordUserId) {
        Authentication stored = sessions.getIfPresent(discordUserId);
        if (stored == null || !isSuspended(discordUserId)) {
            return Optional.ofNullable(stored);
        }
        sessions.invalidate(discordUserId);
        log.atInfo().addKeyValue("event.action", "discord-session-suspended")
                .log("Discord registration ended: the linked user profile is locked or closed");
        suspensionListeners.forEach(listener -> listener.accept(discordUserId));
        return Optional.empty();
    }

    /**
     * @param listener told with the Discord user id of each registration that a suspension ended, for example to drop
     *                 the cached autocomplete entries of the user.
     */
    public void addSuspensionListener(final Consumer<String> listener) {
        suspensionListeners.add(listener);
    }

    /** Removes the registration of a Discord user. */
    public boolean remove(final String discordUserId) {
        return sessions.asMap().remove(discordUserId) != null;
    }

    /** Approximate number of active registrations (metric {@code torg.codex.discord.sessions}). */
    public long size() {
        sessions.cleanUp();
        return sessions.estimatedSize();
    }

    private boolean isSuspended(final String discordUserId) {
        try {
            return suspended.test(discordUserId);
        } catch (RuntimeException failure) {
            log.atWarn().addKeyValue("event.action", "discord-session-suspension-check")
                    .addKeyValue("exceptionClass", failure.getClass().getName())
                    .log("Suspension of a Discord user not checked; the registration stays until its time to live ends");
            return false;
        }
    }
}
