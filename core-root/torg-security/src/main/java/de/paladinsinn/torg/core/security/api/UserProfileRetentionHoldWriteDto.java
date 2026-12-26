/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

/**
 * The retention hold of a closed user profile in the REST API (ADR-064).
 *
 * @param hold whether the account is kept beyond its purge time.
 */
public record UserProfileRetentionHoldWriteDto(boolean hold) {
}
