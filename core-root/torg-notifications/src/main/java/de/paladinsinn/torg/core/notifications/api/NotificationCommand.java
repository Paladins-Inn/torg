/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/**
 * Driving port of the notification delivery (ADR-055). A producer hands over a request; the delivery runs
 * asynchronously after the commit of the producer's transaction.
 */
public interface NotificationCommand {
    /**
     * @param request the notification to deliver
     * @return the receipt with the id of the notification; it confirms the acceptance, not the delivery
     */
    DeliveryReceipt send(NotificationRequest request);
}
