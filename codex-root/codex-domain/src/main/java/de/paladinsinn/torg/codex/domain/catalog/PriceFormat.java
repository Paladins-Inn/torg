/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

/** Reconstructs the combined "money (influence)" price display from its two numeric parts. */
public final class PriceFormat {
    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private PriceFormat() {
    }

    public static String format(Long money, Integer influence) {
        if (money == null && influence == null) {
            return null;
        }
        if (money != null && influence != null) {
            return money + " (" + influence + ")";
        }
        return money != null ? String.valueOf(money) : "(" + influence + ")";
    }
}
