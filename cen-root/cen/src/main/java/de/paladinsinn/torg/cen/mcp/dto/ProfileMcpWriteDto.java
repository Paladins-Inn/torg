/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.mcp.dto;

import org.jspecify.annotations.Nullable;

/**
 * The fields of a user profile that its owner or an administrator writes in Core Earth News (ADR-064, ADR-065). CEN shows
 * no profile publicly, sends no notifications, and has no extension fields, so only these fields remain.
 *
 * @param name     the name that CEN shows for the user.
 * @param timeZone the IANA time zone; the stored one if empty.
 */
public record ProfileMcpWriteDto(@Nullable String name, @Nullable String timeZone) {
}
