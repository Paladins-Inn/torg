/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.service;

import java.time.Duration;
import java.util.Objects;

/**
 * Retry settings of the delivery (ADR-055): the number of attempts per destination and the exponential backoff.
 *
 * @param maxAttempts    the attempts per destination, at least 1
 * @param initialBackoff the wait before the second attempt
 * @param multiplier     the factor of each further wait, at least 1
 * @param maxBackoff     the longest wait from the backoff; a longer {@code notBefore} of a delivery channel wins
 */
public record DeliverySettings(int maxAttempts, Duration initialBackoff, double multiplier, Duration maxBackoff) {
    public DeliverySettings {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        Objects.requireNonNull(initialBackoff, "initialBackoff");
        Objects.requireNonNull(maxBackoff, "maxBackoff");
        if (multiplier < 1.0) {
            throw new IllegalArgumentException("multiplier must be at least 1");
        }
    }
}
