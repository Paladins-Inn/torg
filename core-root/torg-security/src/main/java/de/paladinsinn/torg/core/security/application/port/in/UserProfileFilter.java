/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.UUID;

/**
 * The filter of the list of the profiles.
 *
 * @param role          only profiles with this role; {@code null} for all.
 * @param text          only profiles whose user name or name contains the text, ignoring the case; {@code null} or
 *                      blank for all.
 * @param includeLocked whether locked profiles are listed.
 * @param includeClosed whether closed accounts are listed.
 * @param publicOnly    whether only publicly visible profiles are listed, besides the own profile (ADR-056).
 * @param ownProfileId  the own profile of the caller, listed with {@code publicOnly} although it is not public;
 *                      {@code null} for none.
 */
public record UserProfileFilter(String role, String text, boolean includeLocked, boolean includeClosed,
                                boolean publicOnly, UUID ownProfileId) {
    /** Every active profile. */
    public static final UserProfileFilter ACTIVE = new UserProfileFilter(null, null, false, false);

    /**
     * Normalizes the text.
     */
    public UserProfileFilter {
        text = text == null || text.isBlank() ? null : text.strip();
        ownProfileId = publicOnly ? ownProfileId : null;
    }

    /**
     * A filter of every profile, publicly visible or not.
     *
     * @param role          only profiles with this role; {@code null} for all.
     * @param text          only profiles whose user name or name contains the text; {@code null} or blank for all.
     * @param includeLocked whether locked profiles are listed.
     * @param includeClosed whether closed accounts are listed.
     */
    public UserProfileFilter(final String role, final String text, final boolean includeLocked,
                             final boolean includeClosed) {
        this(role, text, includeLocked, includeClosed, false, null);
    }

    /**
     * @param ownProfileId the own profile of the caller; {@code null} for none.
     * @return the filter of the active, publicly visible profiles and the own profile, with the role and the text of
     *         this filter.
     */
    public UserProfileFilter publicFor(final UUID ownProfileId) {
        return new UserProfileFilter(role, text, false, false, true, ownProfileId);
    }
}
