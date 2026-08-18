/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import java.util.List;
import java.util.Optional;

/**
 * Driving port for resolving lightweight references used by codex use cases.
 */
public interface CatalogReferenceQuery {

    Optional<CatalogReference> findCosmByName(String name);

    Optional<CatalogReference> findPublicationByCodexId(String codexId);

    List<CatalogPublicationReference> findPublicationsByProductId(int productId);
}
