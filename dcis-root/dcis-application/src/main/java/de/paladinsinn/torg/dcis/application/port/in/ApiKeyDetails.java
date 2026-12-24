/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.in;

import de.paladinsinn.torg.dcis.domain.model.UserRole;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * What the owner of a user profile chooses for an API key (ADR-061): the description, the roles, and the expiry.
 *
 * @param description what the owner uses the key for; required, at most 200 characters.
 * @param roles       the roles of the key: a subset of the current roles of the owner, maybe empty.
 * @param expires     the end of the validity; required, in the future and within the maximum lifetime of the roles,
 *                    counted from the time of the creation or the change.
 */
public record ApiKeyDetails(String description, Set<UserRole> roles, OffsetDateTime expires) {
    /**
     * Normalizes the roles.
     *
     * @param description what the owner uses the key for.
     * @param roles       the roles of the key; {@code null} for none.
     * @param expires     the end of the validity.
     */
    public ApiKeyDetails {
        Set<UserRole> copy = EnumSet.noneOf(UserRole.class);
        if (roles != null) {
            copy.addAll(roles);
        }
        roles = Set.copyOf(copy);
    }
}
