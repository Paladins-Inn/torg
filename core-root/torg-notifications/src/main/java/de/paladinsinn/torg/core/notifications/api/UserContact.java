/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.List;
import java.util.Locale;

/**
 * How a user is reached (ADR-055): the language and the destinations in the order of delivery. The first destination
 * is the preferred channel of the user; the others are the fallback. {@link #toString()} shows no address.
 *
 * @param locale       the language of the user; {@code null} for the default language of the application
 * @param destinations the usable destinations in the order of delivery; may be empty
 */
public record UserContact(Locale locale, List<Destination> destinations) {
    public UserContact {
        destinations = destinations == null ? List.of() : List.copyOf(destinations);
    }

    @Override
    public String toString() {
        return "UserContact[locale=" + locale + ", destinations=" + destinations.size() + "]";
    }
}
