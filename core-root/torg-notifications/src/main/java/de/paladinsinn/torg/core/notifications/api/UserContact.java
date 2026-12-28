/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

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

    /**
     * The contact of a user from the stored addresses. An address that does not fit a destination, such as an email
     * address with a control character, is left out.
     *
     * @param locale       the language of the user; {@code null} for the default language of the application
     * @param discordId    the Discord ID; {@code null} or blank for none
     * @param email        the email address; {@code null} or blank for none
     * @param discordFirst whether the user prefers Discord; otherwise the email comes first
     * @return the contact; possibly without a destination
     */
    public static UserContact of(final Locale locale, final String discordId, final String email,
                                 final boolean discordFirst) {
        var discord = destination(discordId, DiscordUserDestination::new);
        var mail = destination(email, EmailDestination::of);
        return new UserContact(locale, (discordFirst ? Stream.of(discord, mail) : Stream.of(mail, discord))
                .flatMap(Optional::stream).toList());
    }

    private static Optional<Destination> destination(final String address,
                                                     final Function<String, Destination> factory) {
        if (address == null || address.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(factory.apply(address.strip()));
        } catch (IllegalArgumentException unusable) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return "UserContact[locale=" + locale + ", destinations=" + destinations.size() + "]";
    }
}
