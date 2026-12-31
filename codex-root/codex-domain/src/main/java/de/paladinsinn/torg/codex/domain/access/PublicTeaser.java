/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * The purchase teaser of a new entry that an anonymous reader cannot read at all (ADR-003, ADR-019): its name, its
 * category, and the publications that grant it, with their product pages. It is what the teaser page of the reader shows.
 *
 * @param entry        the id of the entry
 * @param name         the name of the entry
 * @param category     the catalog area of the entry
 * @param publications the publications that grant the entry, sorted by codex id; never empty
 */
public record PublicTeaser(UUID entry, String name, String category, List<Product> publications) {

    /**
     * A publication that grants the entry.
     *
     * @param codexId    the codex id
     * @param name       the title, or {@code null} if the publication is unknown
     * @param productUrl the address of the product page at DriveThruRPG, or {@code null} for none
     */
    public record Product(String codexId, String name, String productUrl) {
    }

    /** Copies the publications. */
    public PublicTeaser {
        publications = List.copyOf(publications);
    }

    /**
     * Creates the teaser of an entry.
     *
     * @param entry        the complete entry
     * @param category     the name of its catalog area in the events, for example {@code spell}
     * @param policy       the access rule of the readers
     * @param publications finds a publication by its codex id
     * @return the teaser; empty for an entry that an anonymous reader may read and for an entry without publications
     */
    public static Optional<PublicTeaser> of(
            final ProductBoundEntry entry, final String category, final CatalogAccessPolicy policy,
            final Function<String, Optional<Publication>> publications) {
        Objects.requireNonNull(category, "category");
        return PublicEntries.restricted(entry, policy).filter(Boolean::booleanValue).map(restricted ->
                new PublicTeaser(entry.id(), entry.name(), category, PublicEntries.publications(entry).stream()
                        .map(codexId -> publications.apply(codexId)
                                .map(found -> new Product(codexId, found.name(), found.productUrl()))
                                .orElseGet(() -> new Product(codexId, null, null)))
                        .toList()));
    }
}
