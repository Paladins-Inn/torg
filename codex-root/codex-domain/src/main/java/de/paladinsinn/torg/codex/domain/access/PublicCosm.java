/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.model.Cosm;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The part of a cosm that may leave the Torg Codex: its identifiers and its name. The other fields are bound to products
 * (ADR-019), so they are never part of it.
 *
 * @param id   the stable id
 * @param slug the stable slug
 * @param name the name
 */
public record PublicCosm(UUID id, String slug, String name) {

    /**
     * Reduces a cosm to its public part.
     *
     * @param cosm   the complete cosm
     * @param policy the access rule of the readers
     * @return the public part; empty for a cosm without publications, which no reader finds
     */
    public static Optional<PublicCosm> of(final Cosm cosm, final CatalogAccessPolicy policy) {
        Objects.requireNonNull(cosm, "cosm");
        return policy.decide(cosm, OwnedProducts.anonymous()) == AccessDecision.UNASSIGNED ? Optional.empty()
                : Optional.of(new PublicCosm(cosm.id(), cosm.slug(), cosm.name()));
    }
}
