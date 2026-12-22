/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.discord.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limits the number of commands a single Discord user may issue per minute (TR-005). The window starts with the
 * first command of a user and lasts one minute.
 */
public final class DiscordRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final int commandsPerWindow;
    private final Cache<String, AtomicInteger> counters;

    /**
     * @param commandsPerWindow allowed commands per user and minute
     * @param ticker            time source
     */
    // Explicit constructor: the counter cache is built from the ticker parameter, which is no field.
    public DiscordRateLimiter(final int commandsPerWindow, final Ticker ticker) {
        this.commandsPerWindow = commandsPerWindow;
        this.counters = Caffeine.newBuilder()
                .expireAfterWrite(WINDOW)
                .ticker(ticker)
                .build();
    }

    /**
     * Counts a command of the user.
     *
     * @param discordUserId Discord user id
     * @return {@code true} if the command is within the limit
     */
    public boolean tryAcquire(final String discordUserId) {
        return counters.get(discordUserId, ignored -> new AtomicInteger()).incrementAndGet() <= commandsPerWindow;
    }
}
