/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.out.EntryTagPort;
import de.paladinsinn.torg.codex.domain.catalog.TagPaths;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseQuery;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.PublicationSelection;
import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.ResolvedEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.PublicationContentCount;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.PublicationFilter;
import de.paladinsinn.torg.codex.application.port.in.CatalogFilterCriteria.SortDirection;
import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.domain.access.EntryAccess;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.CatalogCategoryRegistry;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.catalog.ColumnDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.DetailSectionDescriptor.EmbeddedReferences;
import de.paladinsinn.torg.codex.domain.catalog.FilterFacetDescriptor;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.core.domain.rules.ClearanceLevel;
import de.paladinsinn.torg.codex.domain.model.Cosm;
import de.paladinsinn.torg.codex.domain.model.Perk;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.ReferencesEntries;
import de.paladinsinn.torg.codex.domain.model.Tag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Framework-free implementation of {@link CatalogBrowseQuery} serving all 17 catalog areas
 * uniformly over their existing restricted and public driving ports (FR-016, D5). The members of a list
 * ({@link #browseMembers(CatalogArea, String, CatalogFilterCriteria)}) are read through the same sources
 * (ADR-019).
 */
public final class CatalogBrowseService implements CatalogBrowseQuery {

    /** Deckless default for callers that predate ADR-032 and construct this service directly. */
    static final DeckCatalogQuery NO_DECKS = new DeckCatalogQuery() {
        @Override
        public List<de.paladinsinn.torg.codex.domain.deck.Deck> listDecks() {
            return List.of();
        }

        @Override
        public List<de.paladinsinn.torg.codex.domain.deck.Deck> peekDecks() {
            return List.of();
        }

        @Override
        public DeckAccess findByIdentifier(final String slugOrId) {
            return new DeckAccess.Absent();
        }

        @Override
        public List<de.paladinsinn.torg.codex.application.port.in.PublicationDeckContribution> contributionsOf(
                final String publicationCodexId) {
            return List.of();
        }
    };

    private final Map<CatalogArea, AreaSource> sources;
    private final CatalogUsageObserver usageObserver;
    private final DeckCatalogQuery deckCatalogQuery;
    private final EntryTagPort entryTags;

    // Explicit constructor: it supplies an empty deck query as default, which Lombok cannot express.
    public CatalogBrowseService(
            final List<AreaSource> areaSources,
            final CatalogUsageObserver usageObserver) {
        this(areaSources, usageObserver, NO_DECKS);
    }

    // Explicit constructor: it supplies no entry tags as default, which Lombok cannot express.
    public CatalogBrowseService(
            final List<AreaSource> areaSources,
            final CatalogUsageObserver usageObserver,
            final DeckCatalogQuery deckCatalogQuery) {
        this(areaSources, usageObserver, deckCatalogQuery, EntryTagPort.NONE);
    }

    /**
     * <p>Explicit constructor: it indexes the area sources by area, which Lombok cannot express.
     *
     * @param areaSources      the readable areas
     * @param usageObserver    usage telemetry
     * @param deckCatalogQuery card decks (ADR-032)
     * @param entryTags        tag assignments of the entries (ADR-035)
     */
    public CatalogBrowseService(
            final List<AreaSource> areaSources,
            final CatalogUsageObserver usageObserver,
            final DeckCatalogQuery deckCatalogQuery,
            final EntryTagPort entryTags) {
        this.entryTags = Objects.requireNonNull(entryTags, "entryTags must not be null");
        Objects.requireNonNull(areaSources, "areaSources must not be null");
        this.usageObserver = Objects.requireNonNull(usageObserver, "usageObserver must not be null");
        this.deckCatalogQuery = Objects.requireNonNull(deckCatalogQuery, "deckCatalogQuery must not be null");
        Map<CatalogArea, AreaSource> map = new EnumMap<>(CatalogArea.class);
        for (AreaSource source : areaSources) {
            map.put(source.area(), source);
        }
        this.sources = Map.copyOf(map);
    }

    /**
     * Typed adapter wrapping either a {@link RestrictedCatalogQuery} (for product-bound areas) or
     * a concrete {@link CatalogQuery} (for Publication and Tag, complying with ArchUnit A2).
     */
    public interface AreaSource {

        CatalogArea area();

        List<? extends CatalogEntry> findAllWithUsage();

        List<? extends CatalogEntry> peekAll();

        RawLookupResult findByIdentifier(String slugOrId);

        static <P extends ProductBoundEntry> AreaSource restricted(
                final CatalogArea area, final RestrictedCatalogQuery<P> query) {
            return new AreaSource() {
                @Override
                public CatalogArea area() {
                    return area;
                }

                @Override
                public List<? extends CatalogEntry> findAllWithUsage() {
                    return query.findAll();
                }

                @Override
                public List<? extends CatalogEntry> peekAll() {
                    return query.peekAll();
                }

                @Override
                public RawLookupResult findByIdentifier(final String slugOrId) {
                    return switch (query.findByIdentifier(slugOrId)) {
                        case EntryAccess.Granted<P> g -> new RawLookupResult.GrantedProduct(g.entry());
                        case EntryAccess.Teaser<P> t -> new RawLookupResult.Teaser(t);
                        case EntryAccess.Absent<P> ignored -> new RawLookupResult.NotFound();
                    };
                }
            };
        }

        static AreaSource publications(final CatalogQuery<Publication> query) {
            return publicSource(CatalogArea.PUBLICATION, query::findAll, query::peekAll, query::findByIdentifier);
        }

        static AreaSource tags(final CatalogQuery<Tag> query) {
            return publicSource(CatalogArea.TAG, query::findAll, query::peekAll, query::findByIdentifier);
        }

        /**
         * Deck area source: ownership-gated like the product-bound areas, but through
         * {@link DeckCatalogQuery} rather than {@link RestrictedCatalogQuery}, since a deck is not a
         * {@code ProductBoundEntry} (ADR-032). {@link CatalogArea#DECK}'s {@code isProductBound()} is
         * {@code false}, so this factory -- not {@link #restricted} -- is the only correct way to wire it;
         * {@link de.paladinsinn.torg.codex.architecture.CatalogDrmArchitectureTest} pins that the area is
         * never served through {@link #publicSource}/{@link CatalogQuery} either.
         */
        static AreaSource decks(final DeckCatalogQuery query) {
            return new AreaSource() {
                @Override
                public CatalogArea area() {
                    return CatalogArea.DECK;
                }

                @Override
                public List<? extends CatalogEntry> findAllWithUsage() {
                    return query.listDecks();
                }

                @Override
                public List<? extends CatalogEntry> peekAll() {
                    return query.peekDecks();
                }

                @Override
                public RawLookupResult findByIdentifier(final String slugOrId) {
                    return switch (query.findByIdentifier(slugOrId)) {
                        case DeckAccess.Granted g -> new RawLookupResult.PublicEntry(g.ownedView());
                        case DeckAccess.Teaser t ->
                                new RawLookupResult.ReferenceTeaser(t.deck().id(), t.deck().name(), t.requiredProducts());
                        case DeckAccess.Absent ignored -> new RawLookupResult.NotFound();
                    };
                }
            };
        }

        private static <R extends CatalogEntry> AreaSource publicSource(
                final CatalogArea area,
                final java.util.function.Supplier<List<R>> findAll,
                final java.util.function.Supplier<List<R>> peekAll,
                final Function<String, Optional<R>> findByIdentifier) {
            return new AreaSource() {
                @Override
                public CatalogArea area() {
                    return area;
                }

                @Override
                public List<? extends CatalogEntry> findAllWithUsage() {
                    return findAll.get();
                }

                @Override
                public List<? extends CatalogEntry> peekAll() {
                    return peekAll.get();
                }

                @Override
                public RawLookupResult findByIdentifier(final String slugOrId) {
                    return findByIdentifier.apply(slugOrId)
                            .<RawLookupResult>map(RawLookupResult.PublicEntry::new)
                            .orElseGet(RawLookupResult.NotFound::new);
                }
            };
        }
    }

    /**
     * Raw single-entry lookup result before view-level reference enrichment.
     */
    public sealed interface RawLookupResult
            permits RawLookupResult.GrantedProduct,
                    RawLookupResult.PublicEntry,
                    RawLookupResult.Teaser,
                    RawLookupResult.ReferenceTeaser,
                    RawLookupResult.NotFound {

        record GrantedProduct(ProductBoundEntry entry) implements RawLookupResult {
        }

        record PublicEntry(CatalogEntry entry) implements RawLookupResult {
        }

        record Teaser(EntryAccess.Teaser<?> teaser) implements RawLookupResult {
        }

        /**
         * A reference-shaped (non-{@code ProductBoundEntry}) entry teaser, e.g. an unowned deck (ADR-032).
         *
         * @param id               entry id
         * @param name             entry display name
         * @param requiredProducts sorted source publications that would unlock the entry
         */
        record ReferenceTeaser(UUID id, String name, java.util.SortedSet<String> requiredProducts)
                implements RawLookupResult {
        }

        record NotFound() implements RawLookupResult {
        }
    }

    Map<CatalogArea, AreaSource> sources() {
        return sources;
    }

    @Override
    public CatalogBrowseResult browse(final CatalogArea area, final CatalogFilterCriteria rawCriteria) {
        CatalogFilterCriteria criteria = rawCriteria == null ? CatalogFilterCriteria.empty() : rawCriteria;
        return browseInternal(area, criteria, true, null);
    }

    @Override
    public Optional<CatalogBrowseResult> browseMembers(
            final CatalogArea listArea, final String listKey, final CatalogFilterCriteria rawCriteria) {
        CatalogArea memberArea = listArea.memberArea().orElseThrow(
                () -> new IllegalArgumentException("Catalog area " + listArea + " has no member area"));
        // Every list area groups its members by its own dimension (CatalogArea#memberArea()).
        GroupingDimension dimension = listArea.selfGroupingDimension().orElseThrow();
        CatalogFilterCriteria criteria = withoutGrouping(
                rawCriteria == null ? CatalogFilterCriteria.empty() : rawCriteria, dimension);
        return memberKey(listArea, listKey)
                .map(key -> browseInternal(memberArea, criteria, false, new MemberScope(dimension, key)));
    }

    /**
     * The members of one list: the entries of the member area whose keys in {@code dimension} contain {@code key}.
     *
     * @param dimension the grouping dimension of the list area
     * @param key       the grouping key of the list in that dimension
     */
    private record MemberScope(GroupingDimension dimension, String key) {
    }

    /**
     * Resolves a list among the lists the caller may read, without recording usage, and returns its grouping key.
     *
     * <p>Spell, miracle, and power lists match their members by the canonical slug of the list among the readable
     * lists, like the list facet of the member area. Perks name their group in a free-text field, so a perk group
     * matches its members by its normalised slug; a canonical slug with a suffix for a duplicate group slug would
     * match no perk.
     *
     * @param listArea the list area
     * @param listKey  canonical slug, slug, or UUID of the list
     * @return the grouping key of the list, or {@link Optional#empty()} when the caller may read no such list
     */
    private Optional<String> memberKey(final CatalogArea listArea, final String listKey) {
        List<? extends CatalogEntry> lists = requireSource(listArea).peekAll();
        Map<UUID, String> canonicalSlugs = CatalogSlugs.resolveCanonicalSlugs(
                lists, CatalogEntry::id, CatalogEntry::slug);
        Optional<UUID> id = CatalogSlugs.tryParseUuid(listKey);
        String slug = CatalogSlugs.normalize(listKey);
        return lists.stream()
                .filter(list -> id.map(list.id()::equals)
                        .orElseGet(() -> slug.equals(canonicalSlugs.get(list.id()))))
                .findFirst()
                .map(list -> listArea == CatalogArea.PERK_GROUP
                        ? CatalogSlugs.normalize(list.slug())
                        : canonicalSlugs.get(list.id()));
    }

    private static CatalogFilterCriteria withoutGrouping(
            final CatalogFilterCriteria criteria, final GroupingDimension dimension) {
        Map<GroupingDimension, Set<String>> groupings = new EnumMap<>(GroupingDimension.class);
        groupings.putAll(criteria.groupings());
        groupings.remove(dimension);
        return new CatalogFilterCriteria(criteria.query(), criteria.cosms(), groupings, criteria.sortKey(),
                criteria.direction(), criteria.publication(), criteria.tags());
    }

    /**
     * Browses an area, or the members of one list of it.
     *
     * @param area        the browsed area
     * @param criteria    the criteria; for members without the dimension of the list
     * @param recordUsage whether to record the category access and the valid cosm and grouping filters
     * @param members     the list whose members are browsed, or {@code null} to browse the whole area
     * @return the browse result
     */
    private CatalogBrowseResult browseInternal(
            final CatalogArea area,
            final CatalogFilterCriteria criteria,
            final boolean recordUsage,
            final MemberScope members) {
        AreaSource source = requireSource(area);
        CatalogCategoryDescriptor<? extends CatalogEntry> descriptor = CatalogCategoryRegistry.forArea(area);

        // browse triggers categoryAccessed(area) exactly once via the underlying query.findAll().
        List<? extends CatalogEntry> accessible = recordUsage ? source.findAllWithUsage() : source.peekAll();
        // Canonical slugs over the whole readable area, so the links match the detail pages of the area.
        Map<UUID, String> canonicalSlugs = CatalogSlugs.resolveCanonicalSlugs(
                accessible, CatalogEntry::id, CatalogEntry::slug);

        Map<GroupingDimension, FacetContext> facetContexts = buildFacetContexts(descriptor, accessible, criteria);
        List<? extends CatalogEntry> entries = members == null
                ? accessible
                : membersOf(accessible, facetContexts.get(members.dimension()), members.key());

        Map<String, String> knownCosms = buildKnownCosmLabels(entries);
        List<FacetOption> cosmOptions = buildCosmFacetOptions(descriptor, knownCosms, criteria.cosms());
        Map<GroupingDimension, List<FacetOption>> availableFacets = new EnumMap<>(GroupingDimension.class);
        facetContexts.forEach((dim, ctx) -> availableFacets.put(dim, ctx.options()));
        if (members != null) {
            cosmOptions = usedCosmOptions(cosmOptions, entries);
            availableFacets.remove(members.dimension());
            availableFacets.replaceAll((dim, options) -> usedFacetOptions(options, facetContexts.get(dim), entries));
        }

        if (recordUsage) {
            recordFilterUsage(criteria, knownCosms, facetContexts);
        }

        ResolvedPublicationFilter pubFilter = resolvePublicationFilter(area, criteria.publication());
        List<? extends CatalogEntry> scopedEntries;
        int totalAccessible;
        if (pubFilter.selection() instanceof PublicationSelection.Unavailable) {
            scopedEntries = List.of();
            totalAccessible = 0;
        } else if (pubFilter.selection() instanceof PublicationSelection.Selected) {
            List<CatalogEntry> matched = new ArrayList<>();
            Set<UUID> seen = new HashSet<>();
            for (CatalogEntry entry : entries) {
                if (belongsToPublication(entry, pubFilter.assignmentKey()) && seen.add(entry.id())) {
                    matched.add(entry);
                }
            }
            scopedEntries = matched;
            totalAccessible = matched.size();
        } else {
            scopedEntries = entries;
            totalAccessible = entries.size();
        }

        TagIndex tags = tagIndex(area, entries);
        List<FacetOption> tagOptions = tags.options(criteria.tags());
        List<CatalogEntry> filtered = scopedEntries.stream()
                .filter(entry -> matchesCriteria(entry, descriptor, criteria, facetContexts))
                .filter(entry -> tags.matches(entry.id(), criteria.tags()))
                .map(CatalogEntry.class::cast)
                .toList();

        List<CatalogEntry> sorted = sortEntries(filtered, descriptor, criteria.sortKey(), criteria.direction());
        List<ResolvedEntry> resolved = sorted.stream()
                .map(entry -> new ResolvedEntry(entry, canonicalSlugs.getOrDefault(entry.id(), entry.slug())))
                .toList();

        return new CatalogBrowseResult(
                area,
                descriptor,
                resolved,
                totalAccessible,
                cosmOptions,
                Map.copyOf(availableFacets),
                criteria,
                pubFilter.selection(),
                tagOptions);
    }

    /** Records the requested cosm and grouping filters, but only for valid known catalog keys (Guarantee B2). */
    private void recordFilterUsage(
            final CatalogFilterCriteria criteria,
            final Map<String, String> knownCosms,
            final Map<GroupingDimension, FacetContext> facetContexts) {
        for (String requestedCosm : criteria.cosms()) {
            if (knownCosms.containsKey(requestedCosm)) {
                usageObserver.cosmAccessed(requestedCosm);
            }
        }
        criteria.groupings().forEach((dim, requestedValues) -> {
            FacetContext ctx = facetContexts.get(dim);
            if (ctx != null) {
                for (String val : requestedValues) {
                    if (ctx.validKeys().contains(val)) {
                        usageObserver.groupingAccessed(dim, val);
                    }
                }
            }
        });
    }

    /** The entries whose keys in the list dimension contain the key of the list, in their original order. */
    private static List<CatalogEntry> membersOf(
            final List<? extends CatalogEntry> accessible, final FacetContext listContext, final String key) {
        return accessible.stream()
                .filter(entry -> listContext.entryKeysExtractor().apply(entry).contains(key))
                .map(CatalogEntry.class::cast)
                .toList();
    }

    /** The cosm options that at least one of the entries belongs to. */
    private static List<FacetOption> usedCosmOptions(
            final List<FacetOption> options, final List<? extends CatalogEntry> entries) {
        Set<String> used = new HashSet<>();
        entries.forEach(entry -> used.addAll(entry.cosmSlugs()));
        return options.stream().filter(option -> used.contains(option.key())).toList();
    }

    /** The facet options that at least one of the entries carries. */
    private static List<FacetOption> usedFacetOptions(
            final List<FacetOption> options, final FacetContext context, final List<? extends CatalogEntry> entries) {
        Set<String> used = new HashSet<>();
        entries.forEach(entry -> used.addAll(context.entryKeysExtractor().apply(entry)));
        return options.stream().filter(option -> used.contains(option.key())).toList();
    }

    /** Whether entries of an area carry tags (ADR-035): every editable category except tags and publications. */
    static boolean taggable(final CatalogArea area) {
        return area != CatalogArea.TAG && area != CatalogArea.PUBLICATION && area != CatalogArea.DECK;
    }

    /**
     * The tags of a set of entries: their canonical slugs and paths, and the tags assigned to each entry.
     *
     * @param slugs   canonical slug per tag UUID
     * @param paths   path label per tag UUID
     * @param entries assigned tag UUIDs per entry UUID
     */
    private record TagIndex(Map<UUID, String> slugs, Map<UUID, String> paths, Map<UUID, Set<UUID>> entries) {
        /** Facet options of the tags assigned to at least one entry, sorted by path. */
        List<FacetOption> options(final Set<String> selected) {
            Set<UUID> used = new HashSet<>();
            entries.values().forEach(used::addAll);
            return used.stream().filter(slugs::containsKey)
                    .sorted(Comparator.comparing((UUID id) -> paths.get(id), String.CASE_INSENSITIVE_ORDER))
                    .map(id -> new FacetOption(slugs.get(id), paths.get(id), selected.contains(slugs.get(id))))
                    .toList();
        }

        /** Whether the entry carries one of the selected tags; no selection matches every entry. */
        boolean matches(final UUID entry, final Set<String> selected) {
            return selected.isEmpty() || entries.getOrDefault(entry, Set.of()).stream()
                    .filter(slugs::containsKey).map(slugs::get).anyMatch(selected::contains);
        }

        /** The tags of an entry, sorted by path. */
        List<CatalogDetailResult.TagRef> of(final UUID entry) {
            return entries.getOrDefault(entry, Set.of()).stream().filter(slugs::containsKey)
                    .sorted(Comparator.comparing((UUID id) -> paths.get(id), String.CASE_INSENSITIVE_ORDER))
                    .map(id -> new CatalogDetailResult.TagRef(slugs.get(id), paths.get(id))).toList();
        }
    }

    private TagIndex tagIndex(final CatalogArea area, final List<? extends CatalogEntry> entries) {
        AreaSource tagSource = sources.get(CatalogArea.TAG);
        if (!taggable(area) || tagSource == null || entries.isEmpty()) {
            return new TagIndex(Map.of(), Map.of(), Map.of());
        }
        List<Tag> all = tagSource.peekAll().stream().filter(Tag.class::isInstance).map(Tag.class::cast).toList();
        return new TagIndex(CatalogSlugs.resolveCanonicalSlugs(all, CatalogEntry::id, CatalogEntry::slug),
                TagPaths.paths(all), entryTags.tagsOf(area, entries.stream().map(CatalogEntry::id).toList()));
    }

    private record ResolvedPublicationFilter(PublicationSelection selection, String assignmentKey) {
    }

    private ResolvedPublicationFilter resolvePublicationFilter(
            final CatalogArea area,
            final PublicationFilter filter) {
        if (!area.isProductBound() || filter instanceof PublicationFilter.None) {
            return new ResolvedPublicationFilter(new PublicationSelection.None(), null);
        }
        if (filter instanceof PublicationFilter.Invalid) {
            return new ResolvedPublicationFilter(new PublicationSelection.Unavailable(), null);
        }
        UUID publicationId = ((PublicationFilter.ByUuid) filter).publicationId();
        AreaSource pubSource = sources.get(CatalogArea.PUBLICATION);
        if (pubSource != null) {
            for (CatalogEntry entry : pubSource.peekAll()) {
                if (entry instanceof Publication pub && publicationId.equals(pub.id())) {
                    return new ResolvedPublicationFilter(
                            new PublicationSelection.Selected(pub.id(), pub.name()),
                            pub.codexId());
                }
            }
        }
        return new ResolvedPublicationFilter(new PublicationSelection.Unavailable(), null);
    }

    @Override
    public CatalogDetailResult findDetail(final CatalogArea area, final String slugOrId) {
        AreaSource source = requireSource(area);
        CatalogCategoryDescriptor<? extends CatalogEntry> descriptor = CatalogCategoryRegistry.forArea(area);
        RawLookupResult lookup = source.findByIdentifier(slugOrId);

        return switch (lookup) {
            case RawLookupResult.GrantedProduct gp -> {
                ProductBoundEntry entry = gp.entry();
                String canonicalSlug = resolveSingleCanonicalSlug(source, entry);
                Map<String, String> cosmLabels = buildKnownCosmLabels(List.of(entry));
                Map<String, List<LinkedEntryRef>> embedded = resolveEmbeddedReferences(descriptor, entry);
                List<Publication> pubs = resolvePublications(entry.productCodexIds());
                yield new CatalogDetailResult.GrantedProductEntry(
                        area, descriptor, entry, canonicalSlug, cosmLabels, embedded, pubs,
                        tagIndex(area, List.of(entry)).of(entry.id()));
            }
            case RawLookupResult.PublicEntry pe -> {
                CatalogEntry entry = pe.entry();
                String canonicalSlug = resolveSingleCanonicalSlug(source, entry);
                Map<String, String> cosmLabels = buildKnownCosmLabels(List.of(entry));
                Map<String, List<LinkedEntryRef>> embedded = resolveEmbeddedReferences(descriptor, entry);
                List<PublicationContentCount> contentCounts = entry instanceof Publication publication
                        ? countPublicationContent(publication)
                        : List.of();
                List<de.paladinsinn.torg.codex.application.port.in.PublicationDeckContribution> deckContributions =
                        entry instanceof Publication publication && publication.codexId() != null
                                ? deckCatalogQuery.contributionsOf(publication.codexId())
                                : List.of();
                yield new CatalogDetailResult.PublicReferenceEntry(
                        area, descriptor, entry, canonicalSlug, embedded, contentCounts, cosmLabels, deckContributions,
                        tagIndex(area, List.of(entry)).of(entry.id()));
            }
            case RawLookupResult.Teaser t -> {
                Map<String, Publication> pubsByCodexId = publicationsByCodexId();
                List<RequiredProductRef> required = t.teaser().requiredProducts().stream()
                        .map(codexId -> new RequiredProductRef(
                                codexId, Optional.ofNullable(pubsByCodexId.get(codexId))))
                        .toList();
                yield new CatalogDetailResult.RestrictedTeaser(area, t.teaser(), required);
            }
            case RawLookupResult.ReferenceTeaser rt -> {
                Map<String, Publication> pubsByCodexId = publicationsByCodexId();
                List<RequiredProductRef> required = rt.requiredProducts().stream()
                        .map(codexId -> new RequiredProductRef(
                                codexId, Optional.ofNullable(pubsByCodexId.get(codexId))))
                        .toList();
                yield new CatalogDetailResult.ReferenceTeaser(area, rt.id(), rt.name(), required);
            }
            case RawLookupResult.NotFound ignored -> new CatalogDetailResult.Absent(area);
        };
    }

    private record FacetContext(
            List<FacetOption> options,
            Set<String> validKeys,
            Function<CatalogEntry, Set<String>> entryKeysExtractor) {
    }

    private AreaSource requireSource(final CatalogArea area) {
        AreaSource source = sources.get(area);
        if (source == null) {
            throw new IllegalStateException("No AreaSource wired for " + area);
        }
        return source;
    }

    static boolean belongsToPublication(final CatalogEntry entry, final String assignmentKey) {
        if (assignmentKey == null || assignmentKey.isBlank()) {
            return false;
        }
        return entry.productCodexIds().contains(assignmentKey);
    }

    private List<PublicationContentCount> countPublicationContent(final Publication publication) {
        String assignmentKey = publication.codexId();
        boolean usableKey = assignmentKey != null && !assignmentKey.isBlank();
        List<PublicationContentCount> counts = new ArrayList<>();
        for (CatalogArea area : CatalogArea.values()) {
            if (!area.isProductBound()) {
                continue;
            }
            if (!usableKey) {
                counts.add(new PublicationContentCount(area, 0));
                continue;
            }
            AreaSource areaSource = sources.get(area);
            if (areaSource == null) {
                counts.add(new PublicationContentCount(area, 0));
                continue;
            }
            Set<UUID> distinctIds = new HashSet<>();
            for (CatalogEntry candidate : areaSource.peekAll()) {
                if (belongsToPublication(candidate, assignmentKey)) {
                    distinctIds.add(candidate.id());
                }
            }
            counts.add(new PublicationContentCount(area, distinctIds.size()));
        }
        return List.copyOf(counts);
    }

    private String resolveSingleCanonicalSlug(final AreaSource source, final CatalogEntry entry) {
        List<? extends CatalogEntry> peers = source.peekAll();
        Map<UUID, String> slugs = CatalogSlugs.resolveCanonicalSlugs(peers, CatalogEntry::id, CatalogEntry::slug);
        return slugs.getOrDefault(entry.id(), entry.slug());
    }

    private Map<String, String> buildKnownCosmLabels(final List<? extends CatalogEntry> currentEntries) {
        Map<String, String> labels = new LinkedHashMap<>();
        AreaSource cosmSource = sources.get(CatalogArea.COSM);
        if (cosmSource != null) {
            for (CatalogEntry entry : cosmSource.peekAll()) {
                if (entry instanceof Cosm cosm && cosm.slug() != null) {
                    labels.put(CatalogSlugs.normalize(cosm.slug()), cosm.name());
                }
            }
        }
        for (CatalogEntry entry : currentEntries) {
            for (String cosmSlug : entry.cosmSlugs()) {
                labels.computeIfAbsent(cosmSlug, EntityType::toDisplayName);
            }
        }
        return Map.copyOf(labels);
    }

    private List<FacetOption> buildCosmFacetOptions(
            final CatalogCategoryDescriptor<? extends CatalogEntry> descriptor,
            final Map<String, String> knownCosms,
            final Set<String> selectedCosms) {
        boolean hasCosmFacet = descriptor.facets().stream().anyMatch(FilterFacetDescriptor::cosmFacet);
        if (!hasCosmFacet) {
            return List.of();
        }
        return knownCosms.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .map(e -> new FacetOption(e.getKey(), e.getValue(), selectedCosms.contains(e.getKey())))
                .toList();
    }

    @SuppressWarnings("unchecked")
    private Map<GroupingDimension, FacetContext> buildFacetContexts(
            final CatalogCategoryDescriptor<? extends CatalogEntry> rawDescriptor,
            final List<? extends CatalogEntry> accessible,
            final CatalogFilterCriteria criteria) {
        CatalogCategoryDescriptor<CatalogEntry> descriptor = (CatalogCategoryDescriptor<CatalogEntry>) rawDescriptor;
        Map<GroupingDimension, FacetContext> contexts = new EnumMap<>(GroupingDimension.class);

        for (FilterFacetDescriptor facet : descriptor.facets()) {
            if (facet.cosmFacet()) {
                continue;
            }
            GroupingDimension dim = facet.dimension();
            Set<String> active = criteria.groupings().getOrDefault(dim, Set.of());
            contexts.put(dim, createFacetContext(descriptor, accessible, dim, active));
        }
        return contexts;
    }

    private FacetContext createFacetContext(
            final CatalogCategoryDescriptor<CatalogEntry> descriptor,
            final List<? extends CatalogEntry> accessible,
            final GroupingDimension dim,
            final Set<String> active) {
        return switch (dim) {
            case CLEARANCE -> {
                List<FacetOption> opts = new ArrayList<>();
                Set<String> valid = new LinkedHashSet<>();
                for (ClearanceLevel level : ClearanceLevel.values()) {
                    String key = level.getFullName();
                    valid.add(key);
                    opts.add(new FacetOption(key, level.getSymbol() + " (" + EntityType.toDisplayName(key) + ")",
                            active.contains(key)));
                }
                yield new FacetContext(List.copyOf(opts), Set.copyOf(valid),
                        e -> e.clearance().map(c -> Set.of(c.getFullName())).orElse(Set.of()));
            }
            case SPELL_LIST -> buildReverseListFacetContext(CatalogArea.SPELL_LIST, active);
            case MIRACLE_LIST -> buildReverseListFacetContext(CatalogArea.MIRACLE_LIST, active);
            case POWER_LIST -> buildReverseListFacetContext(CatalogArea.POWER_LIST, active);
            case RACE -> buildPerkRaceFacetContext(active);
            case PERK_GROUP -> buildPerkGroupFacetContext(descriptor, accessible, active);
            case ITEM_TYPE, VEHICLE_TYPE, TAG -> buildDirectFacetContext(descriptor, accessible, dim, active);
        };
    }

    private FacetContext buildReverseListFacetContext(final CatalogArea listArea, final Set<String> active) {
        AreaSource listSource = sources.get(listArea);
        if (listSource == null) {
            return new FacetContext(List.of(), Set.of(), e -> Set.of());
        }
        List<? extends CatalogEntry> lists = listSource.peekAll();
        Map<UUID, String> listSlugs = CatalogSlugs.resolveCanonicalSlugs(lists, CatalogEntry::id, CatalogEntry::slug);
        Map<UUID, Set<String>> memberIdToListSlugs = new HashMap<>();
        List<FacetOption> opts = new ArrayList<>();
        Set<String> valid = new LinkedHashSet<>();

        lists.stream()
                .sorted(Comparator.comparing(CatalogEntry::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(listEntry -> {
                    String slug = listSlugs.getOrDefault(listEntry.id(), listEntry.slug());
                    valid.add(slug);
                    opts.add(new FacetOption(slug, listEntry.name(), active.contains(slug)));
                    if (listEntry instanceof ReferencesEntries<?> ref) {
                        for (UUID childId : ref.referencedEntries()) {
                            memberIdToListSlugs.computeIfAbsent(childId, k -> new LinkedHashSet<>()).add(slug);
                        }
                    }
                });
        return new FacetContext(List.copyOf(opts), Set.copyOf(valid),
                entry -> memberIdToListSlugs.getOrDefault(entry.id(), Set.of()));
    }

    private FacetContext buildPerkRaceFacetContext(final Set<String> active) {
        AreaSource raceSource = sources.get(CatalogArea.RACE);
        if (raceSource == null) {
            return new FacetContext(List.of(), Set.of(), e -> Set.of());
        }
        List<? extends CatalogEntry> races = raceSource.peekAll();
        Map<UUID, String> raceSlugs = CatalogSlugs.resolveCanonicalSlugs(races, CatalogEntry::id, CatalogEntry::slug);
        List<FacetOption> opts = new ArrayList<>();
        Set<String> valid = new LinkedHashSet<>();

        races.stream()
                .sorted(Comparator.comparing(CatalogEntry::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(race -> {
                    String slug = raceSlugs.getOrDefault(race.id(), race.slug());
                    valid.add(slug);
                    opts.add(new FacetOption(slug, race.name(), active.contains(slug)));
                });

        return new FacetContext(List.copyOf(opts), Set.copyOf(valid), entry -> {
            // The RACE facet is registered on the PERK descriptor only.
            Perk perk = (Perk) entry;
            if (perk.prerequisites() == null || perk.prerequisites().isBlank()) {
                return Set.of();
            }
            String normalizedPrereq = "-" + CatalogSlugs.normalize(perk.prerequisites()) + "-";
            Set<String> matched = new LinkedHashSet<>();
            for (String raceSlug : valid) {
                if (normalizedPrereq.contains("-" + raceSlug + "-")) {
                    matched.add(raceSlug);
                }
            }
            return matched.isEmpty() ? Set.of() : Set.copyOf(matched);
        });
    }

    private FacetContext buildPerkGroupFacetContext(
            final CatalogCategoryDescriptor<CatalogEntry> descriptor,
            final List<? extends CatalogEntry> accessible,
            final Set<String> active) {
        Map<String, String> keyToLabel = new LinkedHashMap<>();
        AreaSource groupSource = sources.get(CatalogArea.PERK_GROUP);
        if (groupSource != null) {
            List<? extends CatalogEntry> groups = groupSource.peekAll();
            Map<UUID, String> slugs = CatalogSlugs.resolveCanonicalSlugs(groups, CatalogEntry::id, CatalogEntry::slug);
            for (CatalogEntry group : groups) {
                keyToLabel.put(slugs.getOrDefault(group.id(), group.slug()), group.name());
            }
        }
        for (CatalogEntry entry : accessible) {
            for (String key : descriptor.extractDirectGroupingKeys(entry, GroupingDimension.PERK_GROUP)) {
                keyToLabel.computeIfAbsent(key, EntityType::toDisplayName);
            }
        }
        List<FacetOption> opts = keyToLabel.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .map(e -> new FacetOption(e.getKey(), e.getValue(), active.contains(e.getKey())))
                .toList();
        return new FacetContext(opts, Set.copyOf(keyToLabel.keySet()),
                e -> descriptor.extractDirectGroupingKeys(e, GroupingDimension.PERK_GROUP));
    }

    private FacetContext buildDirectFacetContext(
            final CatalogCategoryDescriptor<CatalogEntry> descriptor,
            final List<? extends CatalogEntry> accessible,
            final GroupingDimension dim,
            final Set<String> active) {
        Map<String, String> keyToLabel = new LinkedHashMap<>();
        for (CatalogEntry entry : accessible) {
            for (String key : descriptor.extractDirectGroupingKeys(entry, dim)) {
                keyToLabel.computeIfAbsent(key, EntityType::toDisplayName);
            }
        }
        List<FacetOption> opts = keyToLabel.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(String.CASE_INSENSITIVE_ORDER))
                .map(e -> new FacetOption(e.getKey(), e.getValue(), active.contains(e.getKey())))
                .toList();
        return new FacetContext(opts, Set.copyOf(keyToLabel.keySet()),
                e -> descriptor.extractDirectGroupingKeys(e, dim));
    }

    @SuppressWarnings("unchecked")
    private boolean matchesCriteria(
            final CatalogEntry entry,
            final CatalogCategoryDescriptor<? extends CatalogEntry> rawDescriptor,
            final CatalogFilterCriteria criteria,
            final Map<GroupingDimension, FacetContext> facetContexts) {
        if (!criteria.query().isEmpty()) {
            String lowerName = entry.name() == null ? "" : entry.name().toLowerCase(Locale.ROOT);
            if (!lowerName.contains(criteria.query().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        if (!criteria.cosms().isEmpty()) {
            boolean anyCosm = entry.cosmSlugs().stream().anyMatch(criteria.cosms()::contains);
            if (!anyCosm) {
                return false;
            }
        }
        CatalogCategoryDescriptor<CatalogEntry> descriptor = (CatalogCategoryDescriptor<CatalogEntry>) rawDescriptor;
        for (Map.Entry<GroupingDimension, Set<String>> requested : criteria.groupings().entrySet()) {
            GroupingDimension dim = requested.getKey();
            // CatalogFilterCriteria drops empty grouping value sets, so targetValues is never empty.
            Set<String> targetValues = requested.getValue();
            FacetContext ctx = facetContexts.get(dim);
            Set<String> entryValues = ctx != null
                    ? ctx.entryKeysExtractor().apply(entry)
                    : descriptor.extractDirectGroupingKeys(entry, dim);
            boolean matched = entryValues.stream().anyMatch(targetValues::contains);
            if (!matched) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private List<CatalogEntry> sortEntries(
            final List<CatalogEntry> entries,
            final CatalogCategoryDescriptor<? extends CatalogEntry> rawDescriptor,
            final String sortKey,
            final SortDirection direction) {
        CatalogCategoryDescriptor<CatalogEntry> descriptor = (CatalogCategoryDescriptor<CatalogEntry>) rawDescriptor;
        ColumnDescriptor<CatalogEntry> sortColumn = descriptor.columns().stream()
                .filter(ColumnDescriptor::sortable)
                .filter(col -> col.key().equalsIgnoreCase(sortKey))
                .findFirst()
                .orElseGet(() -> descriptor.columns().getFirst());

        Comparator<CatalogEntry> comparator = Comparator
                .comparing((CatalogEntry e) -> nullSafeSortValue(sortColumn.textExtractor().apply(e)),
                        CatalogBrowseService::compareNatural)
                .thenComparing(e -> e.name() == null ? "" : e.name(), String.CASE_INSENSITIVE_ORDER);

        if (direction == SortDirection.DESC) {
            comparator = comparator.reversed();
        }
        return entries.stream().sorted(comparator).toList();
    }

    private static String nullSafeSortValue(final String value) {
        return value == null ? "" : value.trim();
    }

    private static int compareNatural(final String a, final String b) {
        if (a.isEmpty() && b.isEmpty()) {
            return 0;
        }
        if (a.isEmpty()) {
            return 1;
        }
        if (b.isEmpty()) {
            return -1;
        }
        return a.compareToIgnoreCase(b);
    }

    @SuppressWarnings("unchecked")
    private Map<String, List<LinkedEntryRef>> resolveEmbeddedReferences(
            final CatalogCategoryDescriptor<? extends CatalogEntry> rawDescriptor,
            final CatalogEntry entry) {
        if (rawDescriptor.area() == CatalogArea.PERK_GROUP) {
            List<LinkedEntryRef> perks = resolvePerkGroupMembers(entry);
            return perks.isEmpty() ? Map.of() : Map.of("Perks", perks);
        }
        CatalogCategoryDescriptor<CatalogEntry> descriptor = (CatalogCategoryDescriptor<CatalogEntry>) rawDescriptor;
        Map<String, List<LinkedEntryRef>> result = new LinkedHashMap<>();
        for (DetailSectionDescriptor<CatalogEntry> section : descriptor.detailSections()) {
            if (section instanceof EmbeddedReferences<CatalogEntry> embedded) {
                List<UUID> targetIds = embedded.idsExtractor().apply(entry);
                if (targetIds.isEmpty()) {
                    continue;
                }
                AreaSource targetSource = sources.get(embedded.targetArea());
                if (targetSource == null) {
                    continue;
                }
                List<? extends CatalogEntry> accessibleTargets = targetSource.peekAll();
                Map<UUID, String> targetSlugs = CatalogSlugs.resolveCanonicalSlugs(
                        accessibleTargets, CatalogEntry::id, CatalogEntry::slug);
                Map<UUID, CatalogEntry> byId = new HashMap<>();
                for (CatalogEntry candidate : accessibleTargets) {
                    byId.put(candidate.id(), candidate);
                }
                List<LinkedEntryRef> refs = new ArrayList<>();
                for (UUID targetId : targetIds) {
                    CatalogEntry resolved = byId.get(targetId);
                    if (resolved != null) {
                        refs.add(new LinkedEntryRef(
                                resolved.id(),
                                resolved.name(),
                                targetSlugs.getOrDefault(resolved.id(), resolved.slug()),
                                embedded.targetArea()));
                    }
                }
                if (!refs.isEmpty()) {
                    result.put(embedded.title(), List.copyOf(refs));
                }
            }
        }
        return Map.copyOf(result);
    }

    private List<LinkedEntryRef> resolvePerkGroupMembers(final CatalogEntry group) {
        List<? extends CatalogEntry> accessible = requireSource(CatalogArea.PERK).peekAll();
        Map<UUID, String> slugs = CatalogSlugs.resolveCanonicalSlugs(
                accessible, CatalogEntry::id, CatalogEntry::slug);
        CatalogCategoryDescriptor<Perk> descriptor = CatalogCategoryRegistry.forArea(CatalogArea.PERK, Perk.class);
        return accessible.stream()
                .filter(Perk.class::isInstance)
                .map(Perk.class::cast)
                .filter(perk -> descriptor.extractDirectGroupingKeys(perk, GroupingDimension.PERK_GROUP)
                        .contains(group.slug()))
                .sorted(Comparator.comparing(Perk::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Perk::id))
                .map(perk -> new LinkedEntryRef(perk.id(), perk.name(), slugs.get(perk.id()), CatalogArea.PERK))
                .toList();
    }

    private Map<String, Publication> publicationsByCodexId() {
        AreaSource pubSource = sources.get(CatalogArea.PUBLICATION);
        if (pubSource == null) {
            return Map.of();
        }
        Map<String, Publication> byCodexId = new LinkedHashMap<>();
        for (CatalogEntry entry : pubSource.peekAll()) {
            if (entry instanceof Publication pub && pub.codexId() != null) {
                byCodexId.put(pub.codexId(), pub);
            }
        }
        return byCodexId;
    }

    private List<Publication> resolvePublications(final Set<String> codexIds) {
        if (codexIds.isEmpty()) {
            return List.of();
        }
        Map<String, Publication> byCodexId = publicationsByCodexId();
        return codexIds.stream()
                .sorted()
                .map(byCodexId::get)
                .filter(Objects::nonNull)
                .toList();
    }
}
