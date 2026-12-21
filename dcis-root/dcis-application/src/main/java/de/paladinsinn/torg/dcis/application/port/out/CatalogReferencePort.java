/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.util.List;

/**
 * Driven port: the reference lists (slugs only; display names are a presentation concern). The factions come from
 * the table of the factions (ADR-043), the cosms from the configuration.
 */
public interface CatalogReferencePort {
    /** @return the slugs of the known factions. */
    List<String> factions();

    /** @return the slugs of the known cosms. */
    List<String> cosms();

    /**
     * @param slug the faction slug.
     * @return {@code true} if the faction is known.
     */
    default boolean isKnownFaction(final String slug) {
        return slug != null && factions().contains(slug);
    }

    /**
     * @param slug the cosm slug.
     * @return {@code true} if the cosm is known.
     */
    default boolean isKnownCosm(final String slug) {
        return slug != null && cosms().contains(slug);
    }
}
