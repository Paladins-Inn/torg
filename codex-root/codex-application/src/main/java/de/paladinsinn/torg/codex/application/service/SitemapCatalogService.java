/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.SitemapCatalogQuery;
import de.paladinsinn.torg.codex.domain.access.AccessDecision;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.CatalogSlugs;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.CatalogEntry;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Tag;
import lombok.extern.slf4j.Slf4j;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The reader pages of the sitemap (ADR-069), anonymous by construction. The service has no port of the caller: it
 * decides every entry again with {@link CatalogAccessPolicy} or {@link DeckAccessPolicy} for
 * {@link OwnedProducts#anonymous()}, so even a query bound to a signed-in caller cannot add a gated entry. The
 * composition root passes queries that see the free tier only and record no usage. Teasers and unassigned entries
 * never appear (ADR-019).
 */
@Slf4j
public class SitemapCatalogService implements SitemapCatalogQuery {
    private static final OwnedProducts ANONYMOUS = OwnedProducts.anonymous();

    private final Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> areas;
    private final CatalogQuery<Publication> publications;
    private final CatalogQuery<Tag> tags;
    private final DeckCatalogQuery decks;
    private final CatalogAccessPolicy policy;
    private final DeckAccessPolicy deckPolicy;

    /**
     * @param areas        the queries of all 15 product-bound areas, bound to the free tier.
     * @param publications the publications.
     * @param tags         the tags.
     * @param decks        the decks, bound to the free tier.
     * @param policy       the access rule of the product-bound areas.
     * @param deckPolicy   the access rule of the decks.
     */
    public SitemapCatalogService(
            final Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> areas,
            final CatalogQuery<Publication> publications, final CatalogQuery<Tag> tags, final DeckCatalogQuery decks,
            final CatalogAccessPolicy policy, final DeckAccessPolicy deckPolicy) {
        Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> copy = new EnumMap<>(EntityType.class);
        copy.putAll(Objects.requireNonNull(areas, "areas"));
        Set<EntityType> missing = EnumSet.allOf(EntityType.class);
        missing.removeAll(copy.keySet());
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("The sitemap needs a query of every product-bound area: " + missing);
        }
        this.areas = copy;
        this.publications = Objects.requireNonNull(publications, "publications");
        this.tags = Objects.requireNonNull(tags, "tags");
        this.decks = Objects.requireNonNull(decks, "decks");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.deckPolicy = Objects.requireNonNull(deckPolicy, "deckPolicy");
    }

    @Override
    public List<String> publicPaths() {
        Set<String> paths = new LinkedHashSet<>();
        paths.add("/");
        for (CatalogArea area : CatalogArea.values()) {
            paths.add(area.canonicalPath());
            switch (area) {
                case PUBLICATION -> addAll(area, publications.peekAll(), paths);
                case TAG -> addAll(area, tags.peekAll(), paths);
                case DECK -> addDecks(paths);
                default -> addGranted(area, areas.get(area.productBoundType().orElseThrow()), paths);
            }
        }
        log.debug("Listed the reader pages of the sitemap. pages={}", paths.size());
        return List.copyOf(paths);
    }

    private <T extends ProductBoundEntry> void addGranted(
            final CatalogArea area, final RestrictedCatalogQuery<T> query, final Set<String> paths) {
        for (RestrictedCatalogQuery.Canonical<T> canonical : query.peekAllCanonical()) {
            if (policy.decide(canonical.entry(), ANONYMOUS) == AccessDecision.GRANTED) {
                paths.add(area.detailPath(canonical.slug()));
            }
        }
    }

    private static <T extends CatalogEntry> void addAll(
            final CatalogArea area, final List<T> entries, final Set<String> paths) {
        Map<UUID, String> slugs = CatalogSlugs.resolveCanonicalSlugs(entries, CatalogEntry::id, CatalogEntry::slug);
        entries.forEach(entry -> paths.add(area.detailPath(slugs.get(entry.id()))));
    }

    private void addDecks(final Set<String> paths) {
        for (Deck deck : decks.peekDecks()) {
            if (deckPolicy.decide(deck, ANONYMOUS) instanceof DeckAccess.Granted) {
                paths.add(CatalogArea.DECK.detailPath(deck.slug()));
            }
        }
    }
}
