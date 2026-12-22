/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;
import java.util.UUID;

/**
 * The editable fields of a user profile (ADR-056). The body replaces name, visibility, and blacklist; identity, email
 * address, Discord ID, and roles never change with it.
 *
 * @param version         the version the caller read; {@code null} skips the check for a concurrent change.
 * @param name            the new name.
 * @param publiclyVisible whether everyone may see the profile; {@code null} counts as {@code false}.
 * @param blacklist       the ids of the blocked profiles; {@code null} clears the blacklist.
 * @param historyEntry    the text of the history entry of the change; absent or blank for the default text (ADR-053).
 */
public record UserProfileWriteDto(
        Integer version,
        String name,
        Boolean publiclyVisible,
        List<UUID> blacklist,
        String historyEntry
) {
}
