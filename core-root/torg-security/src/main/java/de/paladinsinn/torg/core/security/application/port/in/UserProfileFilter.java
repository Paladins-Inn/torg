/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.application.port.in;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * The filter of the list of the profiles.
 *
 * @param role          only profiles with this role; {@code null} for all.
 * @param text          only profiles whose user name or name contains the text, ignoring the case; {@code null} or
 *                      blank for all. A complete id finds exactly its profile for the callers of
 *                      {@link ProfileAccess#searchesById}.
 * @param includeLocked whether locked profiles are listed.
 * @param includeClosed whether closed accounts are listed.
 * @param publicOnly    whether only publicly visible profiles are listed, besides the own profile (ADR-056).
 * @param ownProfileId  the own profile of the caller, listed with {@code publicOnly} although it is not public;
 *                      {@code null} for none.
 * @param choice        the choice for the additional filter and sort key of the application (ADR-064).
 */
public record UserProfileFilter(String role, String text, boolean includeLocked, boolean includeClosed,
                                boolean publicOnly, UUID ownProfileId, ProfileListChoice choice) {
    /** Every active profile. */
    public static final UserProfileFilter ACTIVE = new UserProfileFilter(null, null, false, false);

    private static final Pattern ID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    /**
     * Normalizes the text.
     */
    public UserProfileFilter {
        text = text == null || text.isBlank() ? null : text.strip();
        ownProfileId = publicOnly ? ownProfileId : null;
        choice = choice == null ? ProfileListChoice.NONE : choice;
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
        this(role, text, includeLocked, includeClosed, ProfileListChoice.NONE);
    }

    /**
     * A filter of every profile, publicly visible or not, with the additional key of the application.
     *
     * @param role          only profiles with this role; {@code null} for all.
     * @param text          only profiles whose user name or name contains the text; {@code null} or blank for all.
     * @param includeLocked whether locked profiles are listed.
     * @param includeClosed whether closed accounts are listed.
     * @param choice        the choice for the additional key; {@code null} for none.
     */
    public UserProfileFilter(final String role, final String text, final boolean includeLocked,
                             final boolean includeClosed, final ProfileListChoice choice) {
        this(role, text, includeLocked, includeClosed, false, null, choice);
    }

    /**
     * @return the id if the text is a complete id of a profile, in any case of the letters; empty for every other text,
     *         a part of an id included.
     */
    public Optional<UUID> searchedId() {
        return Optional.ofNullable(text).filter(value -> ID.matcher(value).matches()).map(UUID::fromString);
    }

    /**
     * @param ownProfileId the own profile of the caller; {@code null} for none.
     * @return the filter of the active, publicly visible profiles and the own profile, with the role and the text of
     *         this filter.
     */
    public UserProfileFilter publicFor(final UUID ownProfileId) {
        return new UserProfileFilter(role, text, false, false, true, ownProfileId, choice);
    }
}
