/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Driving port for reading product-bound catalog entries with product-ownership DRM applied
 * (ADR-019). It is the only way inbound adapters read the 15 product-bound catalog areas.
 *
 * <p>Guarantees of every implementation:
 * <ul>
 *   <li>G1: the caller's effective ownership is resolved at most once per invocation;</li>
 *   <li>G2: every entry without products encountered during an invocation, top-level or
 *       referenced, is reported exactly once to the {@code CatalogAccessObserver};</li>
 *   <li>G3: {@link #findAll()}, {@link #peekAll()} and {@link #findByCosm(String)} return only granted entries;</li>
 *   <li>G4: {@link #findById(UUID)} and {@link #findByIdentifier(String)} return a teaser only for entries the caller does not own,
 *       and the absent result for both missing and unassigned entries;</li>
 *   <li>G5: embedded references of returned entries contain only granted ids, in their original
 *       order, resolved with one batched lookup per invocation;</li>
 *   <li>G6: implementations carry no Spring, JPA, Hibernate or Micrometer dependency;</li>
 *   <li>G7: {@link #peekAllCanonical()} returns the entries of {@link #peekAll()} with the canonical slugs that
 *       {@link #findByIdentifier(String)} resolves, computed over every entry of the area.</li>
 * </ul>
 *
 * @param <T> the product-bound entry type
 */
public interface RestrictedCatalogQuery<T extends ProductBoundEntry> {

    /**
     * An authorized search hit; no Markdown or related-record projections.
     * @param id stable record identity
     * @param name display name
     */
    record EditorialSummary(UUID id, String name) { }

    /**
     * @param items authorized summaries only
     * @param nextOffset absent (null) at the end of the visible results
     */
    record EditorialPage(List<EditorialSummary> items, Integer nextOffset) {
        public EditorialPage {
            items = List.copyOf(items);
        }
    }

    /**
     * Internal source for an authorized editorial operation, not a reader or HTTP DTO.
     * @param <E> catalog record type
     * @param source uncensored record; independently authorize related records before projecting them
     */
    record EditorialDetail<E extends ProductBoundEntry>(E source) { }

    /**
     * A readable entry with its canonical slug, the path segment of its detail page.
     * @param <E> catalog record type
     * @param entry the readable entry
     * @param slug its canonical slug
     */
    record Canonical<E extends ProductBoundEntry>(E entry, String slug) { }

    /** Searches by name after current editorial authorization; limit must be between 1 and 100. */
    EditorialPage editorialSearch(String search, int offset, int limit);

    /** Returns uncensored source only after authorization; missing and out-of-scope are identical. */
    Optional<EditorialDetail<T>> editorialDetail(UUID id);

    /**
     * Lists the entries the caller may read and records a category usage event.
     *
     * @return the accessible entries; never contains teasers
     */
    List<T> findAll();

    /**
     * Lists the entries the caller may read with identical DRM enforcement, without recording
     * a top-level category navigation event (used for overview counts and auxiliary facet lookups).
     *
     * @return the accessible entries; never contains teasers
     */
    default List<T> peekAll() {
        return findAll();
    }

    /**
     * Lists the entries the caller may read with their canonical slugs, without recording usage (ADR-069). The default
     * computes the slugs over the readable entries; the service computes them over every entry of the area, like
     * {@link #findByIdentifier(String)}, so that a link built from them always opens the detail page.
     *
     * @return the accessible entries with their canonical slugs; never contains teasers
     */
    default List<Canonical<T>> peekAllCanonical() {
        List<T> readable = peekAll();
        Map<UUID, String> slugs = CatalogSlugs.resolveCanonicalSlugs(readable, CatalogEntry::id, CatalogEntry::slug);
        return readable.stream().map(entry -> new Canonical<>(entry, slugs.get(entry.id()))).toList();
    }

    /**
     * Lists the entries of a cosm the caller may read.
     *
     * @param cosm the cosm slug
     * @return the accessible entries of the cosm; never contains teasers
     */
    List<T> findByCosm(String cosm);

    /**
     * Reads a single entry by UUID.
     *
     * @param id the entry id
     * @return the entry, its purchase teaser, or the absent result
     */
    EntryAccess<T> findById(UUID id);

    /**
     * Reads a single entry by canonical human-readable slug or UUID string.
     *
     * @param slugOrId canonical slug or UUID string
     * @return the entry, its purchase teaser, or the absent result
     */
    default EntryAccess<T> findByIdentifier(String slugOrId) {
        return CatalogSlugs.tryParseUuid(slugOrId)
                .map(this::findById)
                .orElseGet(EntryAccess::absent);
    }
}
