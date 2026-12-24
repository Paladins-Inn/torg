/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.systeminformation;

/**
 * The state of a system information (ADR-059): at most one message is {@link #CURRENT}; replaced and deleted messages
 * are {@link #ARCHIVED} and stay stored as old messages.
 */
public enum SystemInformationStatus {
    /** The current message; the bar shows it within its time window. */
    CURRENT,
    /** An old message: replaced or deleted. The bar never shows it. */
    ARCHIVED
}
