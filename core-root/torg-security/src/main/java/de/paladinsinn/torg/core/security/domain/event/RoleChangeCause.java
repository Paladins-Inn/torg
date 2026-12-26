/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

/**
 * What changed the roles of a user profile (ADR-056, ADR-064).
 */
public enum RoleChangeCause {
    /** A user changed the roles: an admin, a role manager, or the owner in the self-service. */
    CHANGED,
    /** The owner resigned a role. */
    RESIGNED,
    /** An admin or a manager reloaded the roles from the identity provider. */
    RELOADED,
    /** A login took the roles of the token. */
    SYNCHRONIZED,
    /** The check of an API key took the roles of the identity provider (ADR-061). */
    API_KEY_CHECK
}
