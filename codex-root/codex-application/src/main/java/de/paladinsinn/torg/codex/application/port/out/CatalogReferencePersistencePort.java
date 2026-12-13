/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.application.port.in.CatalogReference;
import de.paladinsinn.torg.codex.application.port.in.CatalogPublicationReference;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Driven port for resolving codex references from persistence.
 */
public interface CatalogReferencePersistencePort {

    /**
     * Resolves a cosm reference by its stable slug.
     *
     * @param slug the cosm slug stored in the referencing entity tables
     * @return the reference carrying the cosm id, its display name and its products, if found
     */
    Optional<CatalogEntryReference> findCosmBySlug(String slug);

    Optional<CatalogReference> findPublicationByCodexId(String codexId);

    List<CatalogPublicationReference> findPublicationsByProductId(int productId);

    List<CatalogPublicationReference> findPublicationsByProductIds(Set<Integer> productIds);
}
