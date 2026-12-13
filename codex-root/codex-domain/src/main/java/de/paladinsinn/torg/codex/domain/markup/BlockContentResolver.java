/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.markup;

import java.util.List;
import java.util.Optional;

/**
 * Driven port resolving {@code [BLOCK:area:slug]} markup tokens to the small set of fields or
 * prose needed to render an inline entity info card (ADR-030).
 *
 * <p>Implementations MUST apply the exact same DRM decision used for the referenced entry's own
 * detail page (constitution Section V, "Single Censoring Mechanism") — never a second,
 * parallel ownership check. {@link EntityBlockProcessor} never performs that decision itself; it
 * only renders whatever {@link BlockContent} this port returns.
 */
public interface BlockContentResolver {

    /**
     * Resolves one {@code [BLOCK:area:slug]} token.
     *
     * @param areaTag the markup area tag (same vocabulary as entity references, e.g. {@code "threat"})
     * @param slug    the kebab-case entry slug
     * @return the content to render, or empty when the area tag is unrecognized, the slug does not
     *     resolve to any entry, or the entry has no product assignment (fail-closed, ADR-019)
     */
    Optional<BlockContent> resolve(String areaTag, String slug);

    /**
     * One labeled scalar value in an entity info card.
     *
     * @param label    display label
     * @param rawValue raw, uncensored value; markup fields may contain conditional blocks, entity references, raw HTML, and game tokens
     * @param isMarkup when {@code true}, {@code rawValue} is rendered through the markup sub-pipeline before display; otherwise shown as plain text
     */
    record Field(String label, String rawValue, boolean isMarkup) {
    }

    /**
     * The resolved content for one {@code [BLOCK:area:slug]} token.
     *
     * @param title                 entry display name
     * @param detailPath            link target for the entry's full detail page
     * @param fields                attribute rows to render (empty when {@code proseRawMarkup} is used)
     * @param proseRawMarkup        raw descriptive text to render when no attribute fields apply ({@code null} when {@code fields} is non-empty)
     * @param locked                {@code true} when the caller owns none of the entry's products; renders a purchase teaser instead
     * @param requiredProductLabels human-readable required product names for the locked teaser
     */
    record BlockContent(
            String title,
            String detailPath,
            List<Field> fields,
            String proseRawMarkup,
            boolean locked,
            List<String> requiredProductLabels) {

        public BlockContent {
            fields = fields == null ? List.of() : List.copyOf(fields);
            requiredProductLabels = requiredProductLabels == null ? List.of() : List.copyOf(requiredProductLabels);
        }

        /**
         * Creates a locked purchase-teaser content.
         *
         * @param title                 entry display name
         * @param detailPath            link target for the entry's full detail/teaser page
         * @param requiredProductLabels human-readable required product names
         * @return the locked content
         */
        public static BlockContent locked(
                final String title, final String detailPath, final List<String> requiredProductLabels) {
            return new BlockContent(title, detailPath, List.of(), null, true, requiredProductLabels);
        }

        /**
         * Creates an accessible content showing attribute rows.
         *
         * @param title      entry display name
         * @param detailPath link target for the entry's full detail page
         * @param fields     the attribute rows
         * @return the accessible, field-based content
         */
        public static BlockContent withFields(
                final String title, final String detailPath, final List<Field> fields) {
            return new BlockContent(title, detailPath, fields, null, false, List.of());
        }

        /**
         * Creates an accessible content showing descriptive prose instead of attribute rows.
         *
         * @param title          entry display name
         * @param detailPath     link target for the entry's full detail page
         * @param proseRawMarkup the raw descriptive text
         * @return the accessible, prose-based content
         */
        public static BlockContent withProse(
                final String title, final String detailPath, final String proseRawMarkup) {
            return new BlockContent(title, detailPath, List.of(), proseRawMarkup, false, List.of());
        }
    }
}
