/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.application.port.out;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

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
     * The display names of the factions as stored with them; the user interface shows them where no translation of a
     * faction exists.
     *
     * @return the stored name by faction slug; empty if the port does not know names.
     */
    default Map<String, String> factionNames() {
        return Map.of();
    }

    /**
     * The cosms of the Torg Codex: the slug and the ID of each cosm in the Torg Codex. A faction chooses its cosm from
     * these.
     *
     * @return the Codex ID by cosm slug, in the order of the selection.
     */
    default Map<String, UUID> cosmIds() {
        return Map.of();
    }

    /**
     * @param slug the cosm slug.
     * @return the ID of the cosm in the Torg Codex, empty if the Torg Codex does not know the cosm.
     */
    default Optional<UUID> cosmId(final String slug) {
        return Optional.ofNullable(slug == null ? null : cosmIds().get(slug));
    }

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
