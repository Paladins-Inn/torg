/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** Decides between delivery to all destinations and delivery to the first destination that succeeds (ADR-055). */
public enum DeliveryPolicy {
    /**
     * Tries the Discord DMs first, then the other destinations in their order, and stops at the first delivery. A
     * destination is left only after it failed permanently or used up its attempts.
     */
    DIRECT_MESSAGE_FIRST,
    /**
     * Tries the destinations in their given order and stops at the first delivery; the order is the preference of the
     * recipient, for example the preferred notification channel of a user profile. A destination is left only after it
     * failed permanently or used up its attempts.
     */
    IN_ORDER,
    /** Delivers to every destination. */
    ALL
}
