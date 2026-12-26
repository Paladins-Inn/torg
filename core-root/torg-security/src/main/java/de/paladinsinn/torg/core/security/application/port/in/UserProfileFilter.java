/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

/**
 * The filter of the list of the profiles.
 *
 * @param role          only profiles with this role; {@code null} for all.
 * @param text          only profiles whose user name or name contains the text, ignoring the case; {@code null} or
 *                      blank for all.
 * @param includeLocked whether locked profiles are listed.
 * @param includeClosed whether closed accounts are listed.
 */
public record UserProfileFilter(String role, String text, boolean includeLocked, boolean includeClosed) {
    /** Every active profile. */
    public static final UserProfileFilter ACTIVE = new UserProfileFilter(null, null, false, false);

    /**
     * Normalizes the text.
     */
    public UserProfileFilter {
        text = text == null || text.isBlank() ? null : text.strip();
    }
}
