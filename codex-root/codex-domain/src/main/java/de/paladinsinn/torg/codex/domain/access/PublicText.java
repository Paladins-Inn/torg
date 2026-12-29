/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.access;

import de.paladinsinn.torg.codex.domain.markup.ConditionalBlockProcessor;

import java.util.Set;

/** Source text as it may leave the Torg Codex: only if no condition hides a part of it (ADR-019). */
final class PublicText {
    private static final Set<String> FREE = Set.of(OwnedProducts.FREE_TIER);

    // Explicit constructor: Checkstyle (HideUtilityClassConstructor) requires a declared private constructor in a utility class.
    private PublicText() {
    }

    /**
     * Returns the text without the tags of conditions on the free tier.
     *
     * @param source the source text; may be {@code null}
     * @return the text, or {@code null} for none, for a text with a condition on another product, and for a text with a
     *         malformed condition
     */
    static String of(final String source) {
        if (source == null || source.isBlank()
                || ConditionalBlockProcessor.dependencies(source).filter(FREE::containsAll).isEmpty()) {
            return null;
        }
        return new ConditionalBlockProcessor().process(source, FREE);
    }
}
