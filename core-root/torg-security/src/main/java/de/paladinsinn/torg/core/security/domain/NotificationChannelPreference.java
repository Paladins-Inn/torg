/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.List;
import java.util.Locale;

/**
 * The channel by which a user prefers to get notifications (ADR-055, ADR-064). A profile without a preference
 * ({@code null}) gets the default order: the Discord direct message first, then the email. A preferred channel comes
 * first, and the other channel stays the fallback, so a notification still reaches the user if the preferred channel
 * has no address or fails.
 *
 * <p>The values of the API and of the forms are the lower-case names ({@code discord}, {@code email}); {@code none} or
 * a blank value stands for no preference.</p>
 */
public enum NotificationChannelPreference {
    /** The Discord direct message to the linked Discord account. */
    DISCORD,
    /** The email to the stored email address. */
    EMAIL;

    /** The value of the API and of the forms for no preference. */
    public static final String NONE = "none";

    /**
     * @return the value of the API and of the forms, for example {@code discord}.
     */
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The order in which the channels are tried for a user: the preferred channel first, the other one as fallback.
     *
     * @param preferred the preferred channel; {@code null} for the default order.
     * @return both channels in the order of delivery; Discord first without a preference.
     */
    public static List<NotificationChannelPreference> deliveryOrder(final NotificationChannelPreference preferred) {
        return preferred == EMAIL ? List.of(EMAIL, DISCORD) : List.of(DISCORD, EMAIL);
    }

    /**
     * @param value the value of the API or a form, case-insensitive; {@code null}, blank, or {@value #NONE} for no
     *              preference.
     * @return the channel; {@code null} for no preference.
     * @throws IllegalArgumentException if the value names no channel.
     */
    public static NotificationChannelPreference fromValue(final String value) {
        if (value == null || value.isBlank() || NONE.equalsIgnoreCase(value.strip())) {
            return null;
        }
        return valueOf(value.strip().toUpperCase(Locale.ROOT));
    }
}
