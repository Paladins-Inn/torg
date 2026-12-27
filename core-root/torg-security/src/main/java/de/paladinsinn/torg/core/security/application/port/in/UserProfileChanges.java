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
 * @param preferredNotificationChannel the preferred notification channel as the value of the API or a form
 *                        ({@code discord}, {@code email}, ADR-055); {@code none} or blank removes the preference;
 *                        {@code null} keeps the stored one. Only the owner and an admin change it.
 */
public record UserProfileChanges(Long version, String name, boolean publiclyVisible, String timeZone,
                                 Map<String, String> attributes, String preferredNotificationChannel) {
    /**
     * Copies the attributes.
     */
    public UserProfileChanges {
        attributes = attributes == null ? null : Collections.unmodifiableMap(new HashMap<>(attributes));
    }

    /**
     * The changes that keep the stored preferred notification channel.
     *
     * @param version         the version the user opened; {@code null} skips the check for a concurrent change.
     * @param name            the new name.
     * @param publiclyVisible whether other users may see the profile.
     * @param timeZone        the IANA id of the time zone; {@code null} keeps the stored zone.
     * @param attributes      the attributes to change; a blank value removes one; {@code null} keeps all.
     */
    public UserProfileChanges(final Long version, final String name, final boolean publiclyVisible,
                              final String timeZone, final Map<String, String> attributes) {
        this(version, name, publiclyVisible, timeZone, attributes, null);
    }
}
