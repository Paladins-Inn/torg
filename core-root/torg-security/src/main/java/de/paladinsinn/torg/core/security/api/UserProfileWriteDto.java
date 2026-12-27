/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.api;

import java.util.Map;

/**
 * The changeable data of a user profile in the REST API (ADR-064).
 *
 * @param version         the version that the client read; absent skips the check.
 * @param name            the name.
 * @param publiclyVisible whether everyone may see the profile.
 * @param timeZone        the time zone of the web UI; absent or blank keeps the stored zone.
 * @param attributes      the attributes of the profile extensions; absent keeps them, a blank value removes one.
 * @param preferredNotificationChannel the preferred notification channel: {@code discord}, {@code email}, or
 *                        {@code none} for the default order; absent keeps the stored one (ADR-055). Only the owner
 *                        and an admin change it.
 */
public record UserProfileWriteDto(Long version, String name, Boolean publiclyVisible, String timeZone,
                                  Map<String, String> attributes, String preferredNotificationChannel) {
}
