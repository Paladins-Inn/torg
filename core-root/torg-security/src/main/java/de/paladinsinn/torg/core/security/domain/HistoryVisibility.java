/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.security.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The visibility of an entry in the history of a user profile (ADR-053, ADR-064). The levels and their rules follow the
 * history of the data objects of the DCIS; the access rules ({@code ProfileAccess}) decide who reads which level.
 * Stored by name in the column {@code visibility}.
 */
public enum HistoryVisibility {
    /** Everyone who may read the history of the profile. */
    PUBLIC,
    /** The roles that read every entry, the creator of the entry, and the owner of the profile. */
    PRIVATE,
    /** The roles that read every entry only. */
    SECRET;

    /**
     * @return the language neutral slug, for example {@code public}.
     */
    public String slug() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @param slug the slug, for example {@code private}; the case is ignored; may be {@code null}.
     * @return the visibility; empty if the slug names none.
     */
    public static Optional<HistoryVisibility> ofSlug(final String slug) {
        if (slug == null) {
            return Optional.empty();
        }
        String wanted = slug.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(visibility -> visibility.slug().equals(wanted)).findFirst();
    }
}
