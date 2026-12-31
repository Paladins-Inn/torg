/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Publication;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The part of a publication that may leave the Torg Codex (ADR-003, ADR-019). A publication is public reference data:
 * its title and its product identifiers are public listings, so every reader sees all fields of this allow-list.
 *
 * @param id               the stable id
 * @param codexId          the codex id, which the product-bound entries name
 * @param slug             the slug of the reader address
 * @param name             the title
 * @param thirdParty       the name of the third-party publisher, or {@code null} for an official publication
 * @param primaryProductId the DriveThruRPG product id of the publication, or {@code 0} for none
 * @param productIds       all DriveThruRPG product ids that grant the publication, sorted
 * @param productUrl       the address of the product page at DriveThruRPG, or {@code null} for none
 */
public record PublicPublication(UUID id, String codexId, String slug, String name, String thirdParty,
                                int primaryProductId, List<Integer> productIds, String productUrl) implements PublicEntry {

    /** Copies the product ids. */
    public PublicPublication {
        productIds = List.copyOf(productIds);
    }

    /**
     * Reduces a publication to its public part.
     *
     * @param publication the complete publication
     * @return the public part
     */
    public static PublicPublication of(final Publication publication) {
        Objects.requireNonNull(publication, "publication");
        return new PublicPublication(publication.id(), publication.codexId(), publication.slug(), publication.name(),
                publication.thirdParty(), publication.primaryProductId(),
                publication.productIds() == null ? List.of()
                        : publication.productIds().stream().filter(Objects::nonNull).sorted().toList(),
                publication.productUrl());
    }
}
