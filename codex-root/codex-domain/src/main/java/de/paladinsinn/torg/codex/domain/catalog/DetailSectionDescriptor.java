/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.domain.catalog;

import de.paladinsinn.torg.codex.domain.model.CatalogEntry;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Ordered section descriptor driving generic single-element detail rendering across all 18 catalog
 * areas without per-category templates (FR-007, FR-016).
 *
 * @param <E> the catalog entry type
 */
public sealed interface DetailSectionDescriptor<E extends CatalogEntry>
        permits DetailSectionDescriptor.Attributes,
                DetailSectionDescriptor.Prose,
                DetailSectionDescriptor.ProseMap,
                DetailSectionDescriptor.EmbeddedReferences,
                DetailSectionDescriptor.ImageGallery {

    String title();

    /**
     * Labeled scalar attribute inside an {@link Attributes} section.
     *
     * @param label           display label
     * @param valueExtractor  raw or formatted string extractor (empty/null values are skipped)
     * @param renderAsMarkup  when {@code true}, value passes through {@code Censor} before rendering
     * @param renderAsLink    when {@code true}, the plain value is an absolute external URL rendered as a link
     * @param <E>             the catalog entry type
     */
    record AttributeField<E extends CatalogEntry>(
            String label,
            Function<E, String> valueExtractor,
            boolean renderAsMarkup,
            boolean renderAsLink) {

        public static <E extends CatalogEntry> AttributeField<E> plain(
                final String label, final Function<E, String> extractor) {
            return new AttributeField<>(label, extractor, false, false);
        }

        public static <E extends CatalogEntry> AttributeField<E> markup(
                final String label, final Function<E, String> extractor) {
            return new AttributeField<>(label, extractor, true, false);
        }

        /**
         * Creates a field whose plain value is an absolute external URL, rendered as a link on detail pages.
         *
         * @param label     display label
         * @param extractor extractor of the URL (empty/null values are skipped)
         * @param <E>       the catalog entry type
         * @return the link field
         */
        public static <E extends CatalogEntry> AttributeField<E> link(
                final String label, final Function<E, String> extractor) {
            return new AttributeField<>(label, extractor, false, true);
        }
    }

    /**
     * Key-value attribute/statistics card section.
     *
     * @param title  section heading
     * @param fields ordered attribute extractors
     * @param <E>    the catalog entry type
     */
    record Attributes<E extends CatalogEntry>(
            String title,
            List<AttributeField<E>> fields) implements DetailSectionDescriptor<E> {
    }

    /**
     * Rich-text prose section whose raw Torg markup is censored and rendered via {@code Censor}.
     *
     * @param title              section heading (empty string for primary body prose)
     * @param rawMarkupExtractor raw Torg markup extractor
     * @param <E>                the catalog entry type
     */
    record Prose<E extends CatalogEntry>(
            String title,
            Function<E, String> rawMarkupExtractor) implements DetailSectionDescriptor<E> {
    }

    /**
     * Named map of rich-text prose entries (such as Threat special abilities).
     *
     * @param title                 section heading
     * @param rawMarkupMapExtractor ordered map extractor (ability name -> raw markup)
     * @param <E>                   the catalog entry type
     */
    record ProseMap<E extends CatalogEntry>(
            String title,
            Function<E, Map<String, String>> rawMarkupMapExtractor) implements DetailSectionDescriptor<E> {
    }

    /**
     * Navigable list of referenced catalog entries (such as spells in a spell list or weaponry items).
     *
     * @param title        section heading
     * @param targetArea   referenced catalog area
     * @param idsExtractor referenced UUID list extractor
     * @param <E>          the catalog entry type
     */
    record EmbeddedReferences<E extends CatalogEntry>(
            String title,
            CatalogArea targetArea,
            Function<E, List<UUID>> idsExtractor) implements DetailSectionDescriptor<E> {
    }

    /**
     * One image shown inside an {@link ImageGallery} section.
     *
     * @param url          the image URL (already ownership-gated by the time it is extracted)
     * @param caption      short label shown under the image and used as its alternative text
     * @param sourceLabel  human-readable origin of the image (e.g. a source publication's name)
     */
    record GalleryImage(String url, String caption, String sourceLabel) {
    }

    /**
     * Ordered image gallery section (e.g. a card deck's owned cards). Unlike every other section,
     * the extractor is expected to already reflect the caller's effective access -- no further
     * censoring is applied to the extracted images.
     *
     * @param title           section heading
     * @param imagesExtractor ordered, already-access-filtered image extractor
     * @param <E>             the catalog entry type
     */
    record ImageGallery<E extends CatalogEntry>(
            String title,
            Function<E, List<GalleryImage>> imagesExtractor) implements DetailSectionDescriptor<E> {
    }
}
