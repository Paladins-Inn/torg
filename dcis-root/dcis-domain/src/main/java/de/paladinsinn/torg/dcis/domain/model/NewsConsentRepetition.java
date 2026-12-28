/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * How often the DCIS sends the event of a changed consent again (ADR-041): every {@code interval} until {@code
 * duration} after the change. The times count from the change, so an outage does not move them.
 *
 * @param interval the time between two repetitions.
 * @param duration how long the repetitions go on.
 * @author klenkes74
 * @since 4.2.0
 */
public record NewsConsentRepetition(Duration interval, Duration duration) {
    /**
     * Validates the settings.
     *
     * @param interval the time between two repetitions.
     * @param duration how long the repetitions go on.
     */
    public NewsConsentRepetition {
        Objects.requireNonNull(interval, "interval");
        Objects.requireNonNull(duration, "duration");
        if (!interval.isPositive() || duration.compareTo(interval) < 0) {
            throw new IllegalArgumentException("The interval must be positive and no longer than the duration. interval="
                    + interval + ", duration=" + duration);
        }
    }

    /**
     * @param changed the time of the change of the consent.
     * @return the time of the first repetition.
     */
    public Instant first(final Instant changed) {
        return changed.plus(interval);
    }

    /**
     * @param changed the time of the change of the consent.
     * @param now     the time of the present repetition.
     * @return the time of the next repetition; empty after the last one. Missed repetitions are not made up for.
     */
    public Optional<Instant> next(final Instant changed, final Instant now) {
        long passed = Duration.between(changed, now).dividedBy(interval);
        Instant next = changed.plus(interval.multipliedBy(passed + 1));
        return next.isAfter(changed.plus(duration)) ? Optional.empty() : Optional.of(next);
    }
}
