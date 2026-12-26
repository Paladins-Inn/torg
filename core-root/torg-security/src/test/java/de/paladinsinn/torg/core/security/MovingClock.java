/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock that a test moves; always in UTC. */
public final class MovingClock extends Clock {
    /** The default start of the tests. */
    public static final Instant START = Instant.parse("2026-12-24T10:00:00Z");

    private Instant now;

    /** Starts at {@link #START}. */
    public MovingClock() {
        this(START);
    }

    /**
     * @param start the start time.
     */
    public MovingClock(final Instant start) {
        this.now = start;
    }

    /**
     * @param duration the time to move forward.
     */
    public void advance(final Duration duration) {
        now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(final ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return now;
    }
}
