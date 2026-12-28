/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain.event;

import java.time.Instant;
import java.util.UUID;

/**
 * A domain event of a user profile (ADR-064). It names ids, role names, and the name of the user only, never the user
 * name, a contact, a key, or the OpenID Connect identity.
 */
public sealed interface UserProfileEvent permits UserProfileCreated, UserProfileRenamed, UserProfileRolesChanged,
        UserProfileLocked, UserProfileClosed, UserProfileDeleted, UserProfileChanged {
    /**
     * @return the id of the profile.
     */
    UUID profileId();

    /**
     * @return the profile of the user who caused the event; {@code null} for the system.
     */
    UUID actorProfileId();

    /**
     * @return the time of the change.
     */
    Instant occurredAt();
}
