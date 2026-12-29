/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import de.paladinsinn.torg.core.security.application.port.out.ProfileListKey;

import java.util.List;

/**
 * What a request chose for the additional filter and sort key of the profile list (ADR-064).
 *
 * @param key    the key of the application; {@code null} without a choice.
 * @param value  only profiles with this value; {@code null} for all.
 * @param sorted whether the list sorts by the key instead of the name.
 * @param order  the values in the order of their labels, for the sorting; empty without it.
 * @author klenkes74
 * @since 4.4.0
 */
public record ProfileListChoice(ProfileListKey key, String value, boolean sorted, List<String> order) {
    /** The parameter of the sort key. */
    public static final String SORT = "sort";
    /** No choice: every profile, by name. */
    public static final ProfileListChoice NONE = new ProfileListChoice(null, null, false, List.of());

    /**
     * Copies the order.
     */
    public ProfileListChoice {
        order = List.copyOf(order);
    }
}
