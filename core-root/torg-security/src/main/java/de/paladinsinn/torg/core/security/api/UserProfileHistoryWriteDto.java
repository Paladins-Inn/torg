/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

/**
 * A manual entry of the history of a user profile in the REST API (ADR-053, ADR-064).
 *
 * @param visibility the visibility: {@code public}, {@code private}, or {@code secret}.
 * @param data       the text of the entry.
 */
public record UserProfileHistoryWriteDto(String visibility, String data) {
}
