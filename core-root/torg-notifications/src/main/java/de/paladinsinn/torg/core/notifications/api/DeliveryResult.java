/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** The result of one delivery attempt. */
public sealed interface DeliveryResult permits Delivered, RetryLater, Rejected {
}
