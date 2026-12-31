/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.EditorialPermissionsPort;
import de.paladinsinn.torg.codex.domain.access.AccessDecision;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.ReferencesEntries;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Framework-independent implementation of the restricted catalog reading use case (ADR-019).
 *
 * <p>Applies the {@link CatalogAccessPolicy} to every entry loaded from persistence with the
 * caller's effective ownership, resolved once per invocation. Entries without products are
 * reported to the {@link CatalogAccessObserver} and treated as absent. Areas embedding references
 * to other entries filter them with a {@link ReferencedEntryResolver} using the same ownership.
 * Usage events are reported to {@link CatalogUsageObserver} (FR-017).
 *
 * @param <T> the product-bound entry type
 */
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class RestrictedCatalogQueryService<T extends ProductBoundEntry> implements RestrictedCatalogQuery<T> {

    private final EntityType area;
    private final CatalogPersistencePort<T> persistence;
    private final CallerProductsPort callerProducts;
    private final CatalogAccessObserver observer;
    private final CatalogAccessPolicy policy;
    private final ReferenceFilter<T> references;
    private final CatalogUsageObserver usageObserver;
    private final EditorialPermissionsPort editorialPermissions;

    private static final EditorialPermissionsPort NO_EDITORIAL_ACCESS = () -> EditorialScope.Grants.NONE;
    private static final int MAX_EDITORIAL_PAGE_SIZE = 100;

    /**
     * The two independent authorization mechanisms at the composition boundary.
     * @param reader effective reader ownership
     * @param editorial effective editorial permissions
     */
    public record AccessPorts(CallerProductsPort reader, EditorialPermissionsPort editorial) {
        public AccessPorts {
            Objects.requireNonNull(reader);
            Objects.requireNonNull(editorial);
        }
    }

    // Explicit constructor: it supplies a no-op usage observer as default, which Lombok cannot express.
    public RestrictedCatalogQueryService(
            final EntityType area,
            final CatalogPersistencePort<T> persistence,
            final CallerProductsPort callerProducts,
            final CatalogAccessObserver observer,
            final CatalogAccessPolicy policy) {
        this(area, persistence, callerProducts, observer, policy, CatalogUsageObserver.NO_OP);
    }

    // Explicit constructor: it supplies no editorial access as default, which Lombok cannot express.
    public RestrictedCatalogQueryService(
            final EntityType area,
            final CatalogPersistencePort<T> persistence,
            final CallerProductsPort callerProducts,
            final CatalogAccessObserver observer,
            final CatalogAccessPolicy policy,
            final CatalogUsageObserver usageObserver) {
        this(area, persistence, callerProducts, observer, policy, usageObserver, NO_EDITORIAL_ACCESS);
    }

    // Explicit constructor: it supplies an unfiltered reference filter as default, which Lombok cannot express.
    public RestrictedCatalogQueryService(
            EntityType area, CatalogPersistencePort<T> persistence, CallerProductsPort callerProducts,
            CatalogAccessObserver observer, CatalogAccessPolicy policy, CatalogUsageObserver usageObserver,
            EditorialPermissionsPort editorialPermissions) {
        this(area, persistence, callerProducts, observer, policy, (entries, owned) -> entries,
                Objects.requireNonNull(usageObserver), Objects.requireNonNull(editorialPermissions));
    }

    public static <L extends ProductBoundEntry & ReferencesEntries<L>> RestrictedCatalogQueryService<L> withReferences(
            final EntityType area,
            final CatalogPersistencePort<L> persistence,
            final CallerProductsPort callerProducts,
            final CatalogAccessObserver observer,
            final CatalogAccessPolicy policy,
            final ReferencedEntryResolver<L> resolver) {
        return withReferences(area, persistence, callerProducts, observer, policy, resolver, CatalogUsageObserver.NO_OP);
    }

    public static <L extends ProductBoundEntry & ReferencesEntries<L>> RestrictedCatalogQueryService<L> withReferences(
            final EntityType area,
            final CatalogPersistencePort<L> persistence,
            final CallerProductsPort callerProducts,
            final CatalogAccessObserver observer,
            final CatalogAccessPolicy policy,
            final ReferencedEntryResolver<L> resolver,
            final CatalogUsageObserver usageObserver) {
        return new RestrictedCatalogQueryService<>(
                area, persistence, Objects.requireNonNull(callerProducts), observer, policy, resolver::filter,
                Objects.requireNonNull(usageObserver), NO_EDITORIAL_ACCESS);
    }

    public static <L extends ProductBoundEntry & ReferencesEntries<L>> RestrictedCatalogQueryService<L> withReferences(
            EntityType area, CatalogPersistencePort<L> persistence, AccessPorts access,
            CatalogAccessObserver observer, CatalogAccessPolicy policy, ReferencedEntryResolver<L> resolver,
            CatalogUsageObserver usageObserver) {
        return new RestrictedCatalogQueryService<>(
                area, persistence, access.reader(), observer, policy, resolver::filter,
                Objects.requireNonNull(usageObserver), access.editorial());
    }

    @Override
    public EditorialPage editorialSearch(String search, int offset, int limit) {
        var grants = editorialPermissions.current();
        if (offset < 0 || limit < 1 || limit > MAX_EDITORIAL_PAGE_SIZE) {
            throw new IllegalArgumentException("Invalid editorial page");
        }
        if (!grants.chief() && grants.publicationIds().isEmpty()) {
            return new EditorialPage(List.of(), null);
        }
        String query = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
        List<EditorialSummary> hits = persistence.findAll().stream()
                .filter(grants::allows)
                .filter(entry -> entry.name().toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparing(ProductBoundEntry::name).thenComparing(ProductBoundEntry::id))
                .skip(offset).limit(limit + 1L)
                .map(entry -> new EditorialSummary(entry.id(), entry.name())).toList();
        return hits.size() > limit
                ? new EditorialPage(hits.subList(0, limit), offset + limit)
                : new EditorialPage(hits, null);
    }

    @Override
    public Optional<EditorialDetail<T>> editorialDetail(UUID id) {
        var grants = editorialPermissions.current();
        if (!grants.chief() && grants.publicationIds().isEmpty()) {
            return Optional.empty();
        }
        return persistence.findById(id).filter(grants::allows).map(EditorialDetail::new);
    }

    @Override
    public List<T> findAll() {
        usageObserver.categoryAccessed(catalogArea());
        return peekAll();
    }

    @Override
    public List<T> peekAll() {
        return granted(persistence.findAll(), callerProducts.current());
    }

    @Override
    public List<Canonical<T>> peekAllCanonical() {
        List<T> all = persistence.findAll();
        Map<UUID, String> canonicalSlugs = CatalogSlugs.resolveCanonicalSlugs(
                all, ProductBoundEntry::id, CatalogEntry::slug);
        return granted(all, callerProducts.current()).stream()
                .map(entry -> new Canonical<>(entry, canonicalSlugs.get(entry.id())))
                .toList();
    }

    @Override
    public List<T> findByCosm(final String cosm) {
        CatalogArea currentArea = catalogArea();
        usageObserver.categoryAccessed(currentArea);
        List<T> candidates = persistence.findByCosm(cosm);
        String normalizedCosm = CatalogSlugs.normalize(cosm);
        if (!normalizedCosm.isEmpty() && !candidates.isEmpty()) {
            usageObserver.cosmAccessed(normalizedCosm);
        }
        return granted(candidates, callerProducts.current());
    }

    @Override
    public EntryAccess<T> findById(final UUID id) {
        final OwnedProducts owned = callerProducts.current();
        Optional<T> found = persistence.findById(id);
        if (found.isEmpty()) {
            usageObserver.detailNotFound(catalogArea());
            return EntryAccess.absent();
        }
        T entry = found.get();
        return access(entry, owned, entry.slug());
    }

    @Override
    public EntryAccess<T> findByIdentifier(final String slugOrId) {
        Optional<UUID> parsedId = CatalogSlugs.tryParseUuid(slugOrId);
        if (parsedId.isPresent()) {
            return findById(parsedId.get());
        }
        String targetSlug = CatalogSlugs.normalize(slugOrId);
        if (targetSlug.isEmpty()) {
            usageObserver.detailNotFound(catalogArea());
            return EntryAccess.absent();
        }
        final OwnedProducts owned = callerProducts.current();
        List<T> all = persistence.findAll();
        Map<UUID, String> canonicalSlugs = CatalogSlugs.resolveCanonicalSlugs(
                all, ProductBoundEntry::id, CatalogEntry::slug);
        for (T candidate : all) {
            String canonical = canonicalSlugs.get(candidate.id());
            if (targetSlug.equals(canonical)) {
                return access(candidate, owned, canonical);
            }
        }
        usageObserver.detailNotFound(catalogArea());
        return EntryAccess.absent();
    }

    private CatalogArea catalogArea() {
        return CatalogArea.fromEntityType(area);
    }

    private List<T> granted(final List<T> candidates, final OwnedProducts owned) {
        final List<T> granted = candidates.stream()
                .filter(entry -> decide(entry, owned) == AccessDecision.GRANTED)
                .toList();
        return granted.isEmpty() ? granted : references.apply(granted, owned);
    }

    private EntryAccess<T> access(final T entry, final OwnedProducts owned, final String canonicalSlug) {
        CatalogArea currentArea = catalogArea();
        String effectiveSlug = canonicalSlug == null || canonicalSlug.isEmpty()
                ? entry.id().toString()
                : canonicalSlug;
        return switch (decide(entry, owned)) {
            case GRANTED -> {
                usageObserver.detailAccessed(currentArea, effectiveSlug, DetailAccessOutcome.DRM_GRANTED);
                if (currentArea == CatalogArea.COSM) {
                    usageObserver.cosmAccessed(effectiveSlug);
                }
                currentArea.selfGroupingDimension()
                        .ifPresent(dim -> usageObserver.groupingAccessed(dim, effectiveSlug));
                yield EntryAccess.granted(references.apply(List.of(entry), owned).getFirst());
            }
            case TEASER -> {
                usageObserver.detailAccessed(currentArea, effectiveSlug, DetailAccessOutcome.TEASER);
                yield EntryAccess.teaserOf(entry);
            }
            case UNASSIGNED -> {
                usageObserver.detailNotFound(currentArea);
                yield EntryAccess.absent();
            }
        };
    }

    private AccessDecision decide(final T entry, final OwnedProducts owned) {
        final AccessDecision decision = policy.decide(entry, owned);
        if (decision == AccessDecision.UNASSIGNED) {
            observer.entryWithoutProducts(area, entry.id(), entry.name());
        }
        return decision;
    }

    /**
     * Filters embedded references of granted entries with the caller's ownership.
     *
     * @param <T> the entry type
     */
    @FunctionalInterface
    private interface ReferenceFilter<T> {

        List<T> apply(List<T> entries, OwnedProducts owned);
    }
}
