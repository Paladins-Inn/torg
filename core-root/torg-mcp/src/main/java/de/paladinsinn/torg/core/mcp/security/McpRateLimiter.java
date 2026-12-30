/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.mcp.security;

import de.paladinsinn.torg.core.mcp.api.McpCaller;
import de.paladinsinn.torg.core.mcp.autoconfigure.TorgMcpProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Limits the MCP requests and the calls of writing tools of each caller per minute and replica (ADR-070). The window of a
 * key starts with its first request and lasts one minute. An anonymous caller counts by its client address, a caller
 * with a DriveThruRPG key by the fingerprint of the key, and every other caller by its profile.
 */
public class McpRateLimiter {
    /** The length of a window. */
    static final Duration WINDOW = Duration.ofMinutes(1);
    /** Number of tracked keys from which expired windows are removed. */
    static final int PRUNE_AT = 1000;

    private final TorgMcpProperties.RateLimit limits;
    private final Clock clock;
    private final ConcurrentMap<String, Window> windows = new ConcurrentHashMap<>();

    /**
     * @param limits the limits per minute.
     * @param clock  the clock of the windows.
     */
    public McpRateLimiter(final TorgMcpProperties.RateLimit limits, final Clock clock) {
        this.limits = limits;
        this.clock = clock;
    }

    /**
     * Counts a request of the caller.
     *
     * @param caller the caller.
     * @return {@code true} if the request is within the limit.
     */
    public boolean tryAcquire(final McpCaller caller) {
        int limit = switch (caller.kind()) {
            case ANONYMOUS -> limits.getAnonymousPerMinute();
            case DRIVETHRU_KEY -> limits.getDrivethruPerMinute();
            case API_KEY, OIDC, OTHER -> limits.getProfilePerMinute();
        };
        return count("request:" + caller.rateKey()) <= limit;
    }

    /**
     * Counts a call of a writing tool of the caller.
     *
     * @param caller the caller.
     * @return {@code true} if the call is within the limit.
     */
    public boolean tryAcquireWrite(final McpCaller caller) {
        return count("write:" + caller.rateKey()) <= limits.getWritesPerMinute();
    }

    /**
     * @return the seconds after which a refused caller may try again: the length of a window.
     */
    public long retryAfterSeconds() {
        return WINDOW.toSeconds();
    }

    private int count(final String key) {
        Instant now = clock.instant();
        if (windows.size() >= PRUNE_AT) {
            windows.values().removeIf(window -> window.expired(now));
        }
        return windows.compute(key, (name, old) -> old == null || old.expired(now) ? new Window(now, 1) : old.next())
                .count();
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
