/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.domain.access.AccessDecision;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.ReferencesEntries;
import lombok.RequiredArgsConstructor;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Removes embedded references to entries the caller may not read (ADR-019, FR-009).
 *
 * <p>Collects the referenced ids of all given entries, reads the referenced entries with one
 * batched {@link CatalogPersistencePort#findAllById} call, applies the {@link CatalogAccessPolicy}
 * once per referenced entry (reporting entries without products), and rebuilds each entry with
 * only the granted references in their original order.
 *
 * @param <L> the referencing entry type
 */
@RequiredArgsConstructor
public final class ReferencedEntryResolver<L extends ProductBoundEntry & ReferencesEntries<L>> {

    private final CatalogPersistencePort<? extends ProductBoundEntry> referenced;
    private final CatalogAccessObserver observer;
    private final CatalogAccessPolicy policy;

    /**
     * Filters the references of the given entries.
     *
     * @param entries the referencing entries
     * @param owned   the caller's effective owned products
     * @return copies of the entries containing only accessible references
     */
    public List<L> filter(final List<L> entries, final OwnedProducts owned) {
        final Set<UUID> requested = entries.stream()
                .flatMap(entry -> entry.referencedEntries().stream())
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        final Set<UUID> accessible = accessibleIds(requested, owned);
        return entries.stream()
                .map(entry -> entry.withReferencedEntries(entry.referencedEntries().stream()
                        .filter(accessible::contains)
                        .toList()))
                .toList();
    }

    private Set<UUID> accessibleIds(final Set<UUID> requested, final OwnedProducts owned) {
        if (requested.isEmpty()) {
            return Set.of();
        }
        final Set<UUID> accessible = new HashSet<>();
        for (ProductBoundEntry entry : referenced.findAllById(requested)) {
            final AccessDecision decision = policy.decide(entry, owned);
            if (decision == AccessDecision.UNASSIGNED) {
                observer.entryWithoutProducts(entry.entityType(), entry.id(), entry.name());
            } else if (decision == AccessDecision.GRANTED) {
                accessible.add(entry.id());
            }
        }
        return accessible;
    }
}
