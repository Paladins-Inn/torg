/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Objects;
import java.util.UUID;

/**
 * The outcome of one destination of a notification, published as a Spring event and handed to the
 * {@link NotificationObserver}s. It contains no personal data (ADR-022, ADR-055).
 *
 * @param notificationId the id of the notification
 * @param tenant         the tenant
 * @param templateId     the id of the message template
 * @param channel        the name of the delivery channel, {@code none} if no delivery channel was involved
 * @param outcome        the outcome
 * @param reasonCode     a bounded code, {@code ok} for a delivery
 * @param attempts       the number of attempts for this destination
 */
public record NotificationOutcome(UUID notificationId, String tenant, String templateId, String channel,
                                  Outcome outcome, String reasonCode, int attempts) {
    /** The name of the delivery channel if none was involved. */
    public static final String NO_CHANNEL = "none";

    public NotificationOutcome {
        Objects.requireNonNull(notificationId, "notificationId");
        Objects.requireNonNull(outcome, "outcome");
    }

    /** The outcome of a destination. */
    public enum Outcome {
        /** The delivery channel handed the notification over. */
        DELIVERED,
        /** The destination failed permanently. */
        REJECTED,
        /** The destination failed temporarily until the attempts ran out. */
        EXHAUSTED,
        /** No enabled delivery channel accepts the destination. */
        UNSUPPORTED,
        /** The notification could not be prepared, for example for an unknown tenant or template. */
        FAILED
    }
}
