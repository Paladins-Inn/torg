/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

/**
 * The resignation of a role of the own user profile in the REST API (ADR-056, ADR-064).
 *
 * @param role the resignable role that the profile holds.
 */
public record UserProfileResignWriteDto(String role) {
}
