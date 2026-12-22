/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.Objects;
import java.util.UUID;

/**
 * Confirms that the service accepted a notification. The outcome of each destination follows as
 * {@link NotificationOutcome}.
 *
 * @param notificationId the id of the accepted notification
 */
public record DeliveryReceipt(UUID notificationId) {
    public DeliveryReceipt {
        Objects.requireNonNull(notificationId, "notificationId");
    }
}
