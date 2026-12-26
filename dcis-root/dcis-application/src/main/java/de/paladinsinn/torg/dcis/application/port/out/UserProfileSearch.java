/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import de.paladinsinn.torg.dcis.domain.model.UserRole;

/**
 * The search of the persistence for user profiles; the service builds it from the visibility rules (ADR-056).
 *
 * @param role           only profiles with this role; {@code null} for all roles.
 * @param everyone       {@code true}: every profile, regardless of its visibility; {@code false}: the publicly
 *                       visible active profiles and the own profile of the caller.
 * @param ownIssuer      the OpenID Connect issuer of the caller, whose profile is found even if it is not public;
 *                       {@code null} for none.
 * @param ownSubject     the OpenID Connect subject of the caller; {@code null} for none.
 * @param includeDeleted whether deactivated and locked profiles are found too; only together with {@code everyone}.
 */
public record UserProfileSearch(UserRole role, boolean everyone, String ownIssuer, String ownSubject,
                                boolean includeDeleted) {
}
