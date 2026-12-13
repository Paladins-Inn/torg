/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;

import java.util.Objects;
import java.util.Set;

/**
 * The pure, stateless product-ownership access rule for catalog entries (ADR-019).
 *
 * <p>Evaluated in this order: an entry without (non-blank) products is
 * {@link AccessDecision#UNASSIGNED}; an entry with at least one owned product is
 * {@link AccessDecision#GRANTED}; otherwise the decision is {@link AccessDecision#TEASER}.
 */
public final class CatalogAccessPolicy {

    /**
     * Decides whether the owner of the given products may read the given entry.
     *
     * @param entry the catalog entry
     * @param owned the caller's effective owned products
     * @return the access decision
     */
    public AccessDecision decide(final ProductBoundEntry entry, final OwnedProducts owned) {
        Objects.requireNonNull(entry, "entry");
        Objects.requireNonNull(owned, "owned");

        Set<String> assigned = OwnedProducts.normalize(entry.products());
        if (assigned.isEmpty()) {
            return AccessDecision.UNASSIGNED;
        }
        return owned.ownsAnyOf(assigned) ? AccessDecision.GRANTED : AccessDecision.TEASER;
    }
}
