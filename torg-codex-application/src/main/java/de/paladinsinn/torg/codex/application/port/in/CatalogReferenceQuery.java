/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Driving port for resolving lightweight references used by codex use cases.
 */
public interface CatalogReferenceQuery {

    /**
     * Resolves a cosm reference by its stable slug.
     *
     * @param slug the cosm slug used by entity references and API filters
     * @return the reference carrying the cosm id and its display name, if found
     */
    Optional<CatalogReference> findCosmBySlug(String slug);

    Optional<CatalogReference> findPublicationByCodexId(String codexId);

    List<CatalogPublicationReference> findPublicationsByProductId(int productId);

    /**
     * Resolves matching publications in bulk, including localised product ids.
     * An empty input returns no publications.
     *
     * @param productIds distinct owned DriveThruRPG product ids
     * @return matching publications, without duplicates
     */
    List<CatalogPublicationReference> findPublicationsByProductIds(Set<Integer> productIds);
}
