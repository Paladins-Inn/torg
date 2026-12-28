/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.discord;

import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Limits the number of commands that one Discord user may issue per minute. The window of a user starts with the first
 * command and lasts one minute. The limit makes guessing of link codes impractical on top of their length and short
 * lifetime (ADR-064).
 */
@RequiredArgsConstructor
public class DiscordRateLimiter {
    private static final Duration WINDOW = Duration.ofMinutes(1);
    /** Number of tracked users from which expired windows are removed. */
    private static final int PRUNE_AT = 1000;

    private final int commandsPerWindow;
    private final Clock clock;
    private final ConcurrentMap<String, Window> windows = new ConcurrentHashMap<>();

    /**
     * Counts a command of the user.
     *
     * @param discordUserId the Discord user id.
     * @return {@code true} if the command is within the limit.
     */
    public boolean tryAcquire(final String discordUserId) {
        Instant now = clock.instant();
        if (windows.size() >= PRUNE_AT) {
            windows.values().removeIf(window -> window.expired(now));
        }
        Window window = windows.compute(discordUserId,
                (user, old) -> old == null || old.expired(now) ? new Window(now, 1) : old.next());
        return window.count() <= commandsPerWindow;
    }

    private record Window(Instant start, int count) {
        boolean expired(final Instant now) {
            return !now.isBefore(start.plus(WINDOW));
        }

        Window next() {
            return new Window(start, count + 1);
        }
    }
}
