/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.time.Instant;
import java.util.Set;

/**
 * What the owner chooses for an API key (ADR-061): the description, the roles, and the expiry.
 *
 * @param description what the owner uses the key for; required, at most 200 characters.
 * @param roles       the roles of the key: a subset of the current roles of the owner, maybe empty.
 * @param expires     the end of the validity; required, in the future and within the maximum lifetime of the roles.
 */
public record ApiKeyDetails(String description, Set<String> roles, Instant expires) {
    /**
     * Copies the roles.
     */
    public ApiKeyDetails {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }
}
