/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

/** Driven port for metrics: receives the outcome of every destination (ADR-055). */
public interface NotificationObserver {
    /** @param outcome the outcome without personal data */
    void onOutcome(NotificationOutcome outcome);
}
