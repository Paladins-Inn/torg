/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.security;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * The rate limit of the API keys (ADR-061): at most the configured number of requests per key and minute.
 *
 * <p>The limiter counts in the memory of the pod, in a fixed window of one minute that starts with the first request
 * of a key. So the limit applies per pod: with several pods, a key gets up to the limit at each of them. A restart
 * forgets the counts. Windows that have ended are dropped once more than {@value #SWEEP_THRESHOLD} keys are counted.</p>
 */
@RequiredArgsConstructor
public class ApiKeyRateLimiter {
    /** The window of a limit. */
    static final Duration WINDOW = Duration.ofMinutes(1);
    /** The number of counted keys above which ended windows are dropped. */
    static final int SWEEP_THRESHOLD = 10_000;
    private static final long MILLIS_PER_SECOND = 1_000L;

    @NonNull
    private final Clock clock;
    private final ConcurrentMap<UUID, Window> windows = new ConcurrentHashMap<>();

    /**
     * Counts a request of a key.
     *
     * @param keyId the id of the key.
     * @param limit the most requests per minute; at least one.
     * @return empty if the request is within the limit; otherwise the seconds until the window ends, at least one.
     */
    public OptionalLong acquire(final UUID keyId, final int limit) {
        Instant now = clock.instant();
        if (windows.size() > SWEEP_THRESHOLD) {
            windows.values().removeIf(window -> window.endedAt(now));
        }
        Window window = windows.compute(keyId, (id, old) -> old == null || old.endedAt(now)
                ? new Window(now, 1) : new Window(old.start(), old.count() + 1));
        if (window.count() <= limit) {
            return OptionalLong.empty();
        }
        long millis = Duration.between(now, window.start().plus(WINDOW)).toMillis();
        return OptionalLong.of(Math.max(1L, (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND));
    }

    /**
     * @return the number of keys with a window, for tests and diagnostics.
     */
    int tracked() {
        return windows.size();
    }

    /**
     * The window of a key.
     *
     * @param start the first request of the window.
     * @param count the requests in the window.
     */
    private record Window(Instant start, int count) {
        boolean endedAt(final Instant now) {
            return !now.isBefore(start.plus(WINDOW));
        }
    }
}
