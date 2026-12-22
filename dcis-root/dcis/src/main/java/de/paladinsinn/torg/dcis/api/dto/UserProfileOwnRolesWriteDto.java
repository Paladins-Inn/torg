/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.api.dto;

import java.util.List;

/**
 * The self-service roles of the own user profile (ADR-056): the owner decides {@code HANDLER} and {@code COMMANDER}.
 * The other roles of the profile stay; a request that names another role the profile does not hold answers
 * {@code 403}.
 *
 * @param version the version the caller read; {@code null} skips the check for a concurrent change.
 * @param roles   the names of the wanted self-service roles, for example {@code HANDLER}; an empty list removes
 *                both.
 */
public record UserProfileOwnRolesWriteDto(
        Integer version,
        List<String> roles
) {
}
