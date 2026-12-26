/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import java.util.List;

/**
 * The new roles of a user profile in the REST API (ADR-064).
 *
 * @param roles   the new roles; an empty list removes every role.
 * @param version the version that the client read; absent skips the check.
 */
public record UserProfileRolesWriteDto(List<String> roles, Long version) {
}
