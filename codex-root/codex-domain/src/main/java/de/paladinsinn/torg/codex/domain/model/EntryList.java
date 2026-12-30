/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.model;

import java.util.Set;

/**
 * A list of catalog entries of one kind: spell list, miracle list, or power list.
 *
 * @param <T> the concrete list type
 */
public interface EntryList<T extends EntryList<T>> extends ProductBoundEntry, ReferencesEntries<T> {

    /**
     * Returns the cosms of the list.
     *
     * @return the cosm slugs or names; may be {@code null}
     */
    Set<String> cosms();

    /**
     * Returns the perks that unlock the list.
     *
     * @return the perk slugs; may be {@code null}
     */
    Set<String> unlockingPerks();

    /**
     * Returns the description of the list.
     *
     * @return the markup text, or {@code null}
     */
    String text();

    /**
     * Returns the notes of the list.
     *
     * @return the markup text, or {@code null}
     */
    String notes();

    /**
     * Returns the product that disables the list.
     *
     * @return the product, or {@code null}
     */
    String disableIf();

    @Override
    default Set<String> cosmSlugs() {
        return CatalogEntry.normalizeSlugs(cosms());
    }
}
