/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.markup.EntityType;

import java.util.Set;
import java.util.UUID;

/**
 * Driven port resolving the targets of newly authored Codex markup during editorial validation. It reveals no
 * record content, only which of the given identifiers exist.
 */
public interface EditorialReferenceLookup {

    /** Returns the given publication Codex IDs that belong to known publications. */
    Set<String> knownPublications(Set<String> codexIds);

    /** Returns the given canonical reader slugs or UUID strings that resolve to a record of {@code type}. */
    Set<String> resolvableReferences(EntityType type, Set<String> identifiers);

    /** Returns the given UUIDs that identify an existing record of {@code area}. */
    Set<UUID> existing(CatalogArea area, Set<UUID> ids);
}
