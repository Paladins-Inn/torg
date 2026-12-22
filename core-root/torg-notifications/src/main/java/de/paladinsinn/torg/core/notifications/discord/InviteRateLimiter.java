/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.discord;

import lombok.RequiredArgsConstructor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** A sliding window of invitations per tenant and caller, held in memory. */
@RequiredArgsConstructor
public class InviteRateLimiter {
    private final int maxInvites;
    private final Duration window;
    private final Clock clock;
    private final Map<String, Deque<Instant>> history = new HashMap<>();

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
