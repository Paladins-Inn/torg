/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The new roles of a user profile (ADR-056); only {@code ADMIN} changes them.
 *
 * @param version      the version the caller read; {@code null} skips the check for a concurrent change.
 * @param roles        the names of the new roles, for example {@code HANDLER}; they must contain {@code HANDLER}.
 * @param historyEntry the text of the history entry of the change; absent or blank for the default text (ADR-053).
 */
public record UserProfileRolesWriteDto(
        Integer version,
        List<String> roles,
        String historyEntry
) {
}
