/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.ai.anthropic;

import de.paladinsinn.torg.core.ai.api.AiException;
import de.paladinsinn.torg.core.ai.api.AiFailure;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Semaphore;

/**
 * The limits of one replica (ADR-071): the requests at the same time, refused at once when exceeded, and the requests
 * in a sliding hour.
 */
final class RequestLimiter {
    private static final Duration WINDOW = Duration.ofHours(1);

    private final Semaphore concurrent;
    private final int maxPerHour;
    private final Clock clock;
    private final Deque<Instant> started = new ArrayDeque<>();

    RequestLimiter(int maxConcurrent, int maxPerHour, Clock clock) {
        this.concurrent = new Semaphore(maxConcurrent);
        this.maxPerHour = maxPerHour;
        this.clock = clock;
    }

    /**
     * Takes a permit for one request.
     *
     * @return the permit, which the caller closes after the request
     * @throws AiException with {@link AiFailure#BUSY} or {@link AiFailure#HOURLY_LIMIT}
     */
    Permit acquire() {
        if (!concurrent.tryAcquire()) {
            throw new AiException(AiFailure.BUSY);
        }
        if (!countInWindow()) {
            concurrent.release();
            throw new AiException(AiFailure.HOURLY_LIMIT);
        }
        return concurrent::release;
    }

    private synchronized boolean countInWindow() {
        Instant now = clock.instant();
        Instant oldest = now.minus(WINDOW);
        while (!started.isEmpty() && !started.peekFirst().isAfter(oldest)) {
            started.removeFirst();
        }
        if (started.size() >= maxPerHour) {
            return false;
        }
        started.addLast(now);
        return true;
    }

    /** A permit for one request. */
    @FunctionalInterface
    interface Permit extends AutoCloseable {
        @Override
        void close();
    }
}
