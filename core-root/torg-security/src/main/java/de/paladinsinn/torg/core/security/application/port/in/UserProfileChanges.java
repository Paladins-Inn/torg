/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * The editable data of a user profile (ADR-064). Identity, contact data, credentials, roles, lock, and lifecycle have
 * use cases of their own.
 *
 * @param version         the version the user opened; {@code null} skips the check for a concurrent change.
 * @param name            the new name.
 * @param publiclyVisible whether other users may see the profile.
 * @param timeZone        the IANA id of the time zone; {@code null} keeps the stored zone.
 * @param attributes      the attributes to change; a blank value removes one; {@code null} keeps all.
 */
public record UserProfileChanges(Long version, String name, boolean publiclyVisible, String timeZone,
                                 Map<String, String> attributes) {
    /**
     * Copies the attributes.
     */
    public UserProfileChanges {
        attributes = attributes == null ? null : Collections.unmodifiableMap(new HashMap<>(attributes));
    }
}
