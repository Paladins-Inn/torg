/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.out;

import de.paladinsinn.torg.codex.domain.access.OwnedProducts;

/**
 * Driven port returning the effective products the current caller owns (ADR-019).
 *
 * <p>Implemented by the single ownership mechanism of the web adapter (constitution
 * Principle V). The result always contains the free tier.
 */
public interface CallerProductsPort {

    /**
     * Returns the effective products the current caller owns.
     *
     * @return the owned products, always including the free tier
     */
    OwnedProducts current();
}
