/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.UUID;

/**
 * The new owner of an operative without owner (ADR-041).
 *
 * @param owner        the id of the user profile of the new owner; an active profile with the role HANDLER.
 * @param historyEntry the text of the history entry of the change; absent or blank for the default text (ADR-053).
 */
public record OperativeOwnerWriteDto(UUID owner, String historyEntry) {
}
