/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** A sliding window of invitations per tenant and caller, held in memory. */
public class InviteRateLimiter {
    private final int maxInvites;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Instant>> history = new HashMap<>();

    /**
     * @param maxInvites the invitations a caller MAY create within the window
     * @param window     the length of the window
     */
    public InviteRateLimiter(int maxInvites, Duration window, Clock clock) {
        this.maxInvites = maxInvites;
        this.window = window;
        this.clock = clock;
    }

    /** @throws InviteLimitExceededException if the caller reached the limit */
    public synchronized void acquire(String tenant, String callerId) {
        var now = clock.instant();
        var times = history.computeIfAbsent(tenant + "\u0000" + callerId, key -> new ArrayDeque<>());
        while (!times.isEmpty() && !times.peekFirst().isAfter(now.minus(window))) {
            times.pollFirst();
        }
        if (times.size() >= maxInvites) {
            throw new InviteLimitExceededException();
        }
        times.addLast(now);
    }
}
