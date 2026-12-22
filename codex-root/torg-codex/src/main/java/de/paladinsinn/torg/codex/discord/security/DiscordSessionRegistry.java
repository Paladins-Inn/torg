/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.springframework.security.core.Authentication;

import java.time.Duration;
import java.util.Optional;

/**
 * In-memory registrations of Discord users (ADR-038). The key is the Discord user id, the value the authentication
 * produced by the DriveThruRPG authentication provider. That authentication carries the key-free
 * {@code DrivethruToken#sessionCopy()} only; the API key itself is never stored. Entries expire after the configured
 * time to live and vanish on restart.
 */
public final class DiscordSessionRegistry {

    private final Cache<String, Authentication> sessions;

    /**
     * @param timeToLive lifetime of a registration
     * @param ticker     time source of the cache
     */
    // Explicit constructor: the session cache is built from the parameters, which are no fields.
    public DiscordSessionRegistry(final Duration timeToLive, final Ticker ticker) {
        this.sessions = Caffeine.newBuilder()
                .expireAfterWrite(timeToLive)
                .ticker(ticker)
                .build();
    }

    /** Stores or replaces the registration of a Discord user. */
    public void register(final String discordUserId, final Authentication authentication) {
        sessions.put(discordUserId, authentication);
    }

    /** Returns the registration of a Discord user, if it is still valid. */
    public Optional<Authentication> find(final String discordUserId) {
        return Optional.ofNullable(sessions.getIfPresent(discordUserId));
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
}
