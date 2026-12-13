/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.domain.dice;

/**
 * Translates a roll total into a game value (e.g. the Torg bonus).
 *
 * @author klenkes74
 * @since 1.0.0
 */
@FunctionalInterface
public interface LookupTable {
    /**
     * @param total the rolled total.
     * @return the looked-up value.
     */
    int lookup(int total);
}
