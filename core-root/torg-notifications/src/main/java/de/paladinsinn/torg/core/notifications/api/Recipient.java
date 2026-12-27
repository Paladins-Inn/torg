/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.notifications.api;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The recipient of a notification: a person or a group.
 *
 * @param locale       the language of the recipient; a missing language falls back to en-GB
 * @param destinations the destinations of the recipient
 * @param policy       the delivery policy; {@code null} means {@link DeliveryPolicy#DIRECT_MESSAGE_FIRST}
 */
public record Recipient(Locale locale, List<Destination> destinations, DeliveryPolicy policy) {
    public Recipient {
        Objects.requireNonNull(locale, "locale");
        destinations = List.copyOf(destinations);
        if (destinations.isEmpty()) {
            throw new IllegalArgumentException("destinations must not be empty");
        }
        policy = policy == null ? DeliveryPolicy.DIRECT_MESSAGE_FIRST : policy;
    }

    /** @return a person: the DM first, the other destinations only after a failure (the default policy) */
    public static Recipient person(Locale locale, Destination... destinations) {
        return new Recipient(locale, List.of(destinations), DeliveryPolicy.DIRECT_MESSAGE_FIRST);
    }

    /**
     * @return a person with a preferred order: the destinations in their order, the next one only after a failure of
     *         the previous one
     */
    public static Recipient inOrder(Locale locale, List<Destination> destinations) {
        return new Recipient(locale, destinations, DeliveryPolicy.IN_ORDER);
    }

    /** @return a group: every destination gets the notification */
    public static Recipient group(Locale locale, Destination... destinations) {
        return new Recipient(locale, List.of(destinations), DeliveryPolicy.ALL);
    }
}
