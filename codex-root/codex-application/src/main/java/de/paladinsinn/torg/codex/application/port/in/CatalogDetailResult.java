/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Result of looking up a single entry's detail view across any of the 17 catalog areas.
 */
public sealed interface CatalogDetailResult
        permits CatalogDetailResult.GrantedProductEntry,
                CatalogDetailResult.PublicReferenceEntry,
                CatalogDetailResult.RestrictedTeaser,
                CatalogDetailResult.ReferenceTeaser,
                CatalogDetailResult.Absent {

    CatalogArea area();

    /**
     * Resolved accessible reference to another catalog entry (for embedded lists).
     *
     * @param id            referenced entry UUID
     * @param name          display name
     * @param canonicalSlug canonical slug within {@code targetArea}
     * @param targetArea    referenced catalog area
     */
    record LinkedEntryRef(UUID id, String name, String canonicalSlug, CatalogArea targetArea) {
        public String detailPath() {
            return targetArea.detailPath(canonicalSlug);
        }
    }

    /**
     * Required product reference for a purchase teaser, paired with publication metadata if known.
     *
     * @param codexId     required product codex id
     * @param publication matching {@link Publication}, if registered in the catalog
     */
    record RequiredProductRef(String codexId, Optional<Publication> publication) {
    }

    /**
     * Accessible product-bound entry detail.
     *
     * @param area               catalog area
     * @param descriptor         category metadata descriptor
     * @param entry              granted entry
     * @param canonicalSlug      canonical slug
     * @param cosmLabels         resolved cosm slug -> display name map
     * @param embeddedReferences section title -> resolved accessible linked entries
     * @param publications       resolved source publications
     * @param tags               the entry's tags, sorted by path (ADR-035)
     */
    record GrantedProductEntry(
            CatalogArea area,
            CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
            ProductBoundEntry entry,
            String canonicalSlug,
            Map<String, String> cosmLabels,
            Map<String, List<LinkedEntryRef>> embeddedReferences,
            List<Publication> publications,
            List<TagRef> tags) implements CatalogDetailResult {
        public GrantedProductEntry {
            tags = tags == null ? List.of() : List.copyOf(tags);
        }

        // Explicit constructor: this record overload supplies no tags as default.
        public GrantedProductEntry(
                final CatalogArea area,
                final CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
                final ProductBoundEntry entry,
                final String canonicalSlug,
                final Map<String, String> cosmLabels,
                final Map<String, List<LinkedEntryRef>> embeddedReferences,
                final List<Publication> publications) {
            this(area, descriptor, entry, canonicalSlug, cosmLabels, embeddedReferences, publications, List.of());
        }
    }

    /**
     * A tag of a readable entry (ADR-035).
     *
     * @param slug canonical tag slug, the value of the category list's tag filter
     * @param path label from the root tag, such as {@code Magic › Fire}
     */
    record TagRef(String slug, String path) {
    }

    /**
     * Distinct accessible entry count for one product-bound category on a publication detail page.
     *
     * @param area  product-bound catalog area
     * @param count non-negative distinct entry count
     */
    record PublicationContentCount(CatalogArea area, int count) {
        public PublicationContentCount {
            if (area == null || !area.isProductBound()) {
                throw new IllegalArgumentException("Publication content count area must be product-bound: " + area);
            }
            if (count < 0) {
                throw new IllegalArgumentException("Publication content count must be non-negative: " + count);
            }
        }
    }

    /**
     * Accessible public reference entry detail (Publication, Tag).
     *
     * @param area               catalog area
     * @param descriptor         category metadata descriptor
     * @param entry              reference entry
     * @param canonicalSlug      canonical slug
     * @param embeddedReferences section title -> resolved linked entries (e.g., parent tag)
     * @param contentCounts      ordered product-bound category counts for publication details (empty otherwise)
     * @param cosmLabels         resolved cosm slug -> display name map (e.g. a deck's cosm badge, ADR-032)
     * @param deckContributions  decks this publication contributes cards to, visible regardless of
     *                           ownership (publication details only, empty otherwise, ADR-032)
     * @param tags               the entry's tags, sorted by path (ADR-035)
     */
    record PublicReferenceEntry(
            CatalogArea area,
            CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
            CatalogEntry entry,
            String canonicalSlug,
            Map<String, List<LinkedEntryRef>> embeddedReferences,
            List<PublicationContentCount> contentCounts,
            Map<String, String> cosmLabels,
            List<PublicationDeckContribution> deckContributions,
            List<TagRef> tags) implements CatalogDetailResult {

        public PublicReferenceEntry {
            contentCounts = contentCounts == null ? List.of() : List.copyOf(contentCounts);
            cosmLabels = cosmLabels == null ? Map.of() : Map.copyOf(cosmLabels);
            deckContributions = deckContributions == null ? List.of() : List.copyOf(deckContributions);
            tags = tags == null ? List.of() : List.copyOf(tags);
        }

        // Explicit constructor: this record overload supplies no tags as default.
        public PublicReferenceEntry(
                final CatalogArea area,
                final CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
                final CatalogEntry entry,
                final String canonicalSlug,
                final Map<String, List<LinkedEntryRef>> embeddedReferences,
                final List<PublicationContentCount> contentCounts,
                final Map<String, String> cosmLabels,
                final List<PublicationDeckContribution> deckContributions) {
            this(area, descriptor, entry, canonicalSlug, embeddedReferences, contentCounts, cosmLabels,
                    deckContributions, List.of());
        }

        // Explicit constructor: this record overload supplies empty counts, labels, decks, and tags as defaults.
        public PublicReferenceEntry(
                final CatalogArea area,
                final CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
                final CatalogEntry entry,
                final String canonicalSlug,
                final Map<String, List<LinkedEntryRef>> embeddedReferences) {
            this(area, descriptor, entry, canonicalSlug, embeddedReferences, List.of(), Map.of(), List.of(), List.of());
        }

        // Explicit constructor: this record overload supplies empty labels, decks, and tags as defaults.
        public PublicReferenceEntry(
                final CatalogArea area,
                final CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
                final CatalogEntry entry,
                final String canonicalSlug,
                final Map<String, List<LinkedEntryRef>> embeddedReferences,
                final List<PublicationContentCount> contentCounts) {
            this(area, descriptor, entry, canonicalSlug, embeddedReferences, contentCounts, Map.of(), List.of(),
                    List.of());
        }
    }

    /**
     * Unowned product-bound entry purchase teaser.
     *
     * @param area             catalog area
     * @param teaser           domain teaser (id, name, type, requiredProducts)
     * @param requiredProducts resolved required products with optional publication metadata
     */
    record RestrictedTeaser(
            CatalogArea area,
            EntryAccess.Teaser<?> teaser,
            List<RequiredProductRef> requiredProducts) implements CatalogDetailResult {
    }

    /**
     * Unowned reference-shaped entry purchase teaser (ADR-032): the same shape as
     * {@link RestrictedTeaser}, but for an entry that is not a {@code ProductBoundEntry} and
     * therefore has no {@code EntityType} to carry (e.g. a card deck).
     *
     * @param area             catalog area
     * @param id               entry id
     * @param name             entry display name
     * @param requiredProducts resolved required products with optional publication metadata
     */
    record ReferenceTeaser(
            CatalogArea area,
            UUID id,
            String name,
            List<RequiredProductRef> requiredProducts) implements CatalogDetailResult {
    }

    /**
     * Entry does not exist or is unassigned (fail-closed).
     *
     * @param area catalog area
     */
    record Absent(CatalogArea area) implements CatalogDetailResult {
    }
}
