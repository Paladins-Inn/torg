/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;
import java.util.UUID;

/**
 * The new blacklist of a user profile (ADR-056).
 *
 * @param version      the version of the profile the caller read; {@code null} skips the check.
 * @param blacklist    the ids of the blocked profiles; the list replaces the stored one, {@code null} or empty clears it.
 * @param historyEntry the text of the history entry of the change; {@code null} or blank for the default text.
 */
public record UserProfileBlacklistWriteDto(Integer version, List<UUID> blacklist, String historyEntry) {
}
