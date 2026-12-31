/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.CatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.DeckCatalogQuery;
import de.paladinsinn.torg.codex.application.port.in.RestrictedCatalogQuery;
import de.paladinsinn.torg.codex.application.port.out.CatalogAccessObserver;
import de.paladinsinn.torg.codex.application.port.out.CatalogPersistencePort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.domain.access.CatalogAccessPolicy;
import de.paladinsinn.torg.codex.domain.access.EditorialScope;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import de.paladinsinn.torg.codex.domain.markup.EntityType;
import de.paladinsinn.torg.codex.domain.model.ProductBoundEntry;
import de.paladinsinn.torg.codex.domain.model.Publication;
import de.paladinsinn.torg.codex.domain.model.Spell;
import de.paladinsinn.torg.codex.domain.model.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The sitemap of the reader lists only what an anonymous reader may open (ADR-019, ADR-069): granted entries with the
 * canonical slug of their detail page, all publications and tags, the decks of the free tier, and no teaser, no
 * unassigned entry, and no gated deck, also if a query bound to a signed-in caller is passed.
 */
class SitemapCatalogServiceTest {
    private static final CatalogAccessPolicy POLICY = new CatalogAccessPolicy();
    private static final CatalogAccessObserver SILENT = (area, id, name) -> { };

    // The unassigned spell sorts first by its id and claims the base slug, like on the detail page.
    private final Spell orphan = spell("00000000-0000-4000-8000-000000000001", "Fireball", Set.of());
    private final Spell free = spell("10000000-0000-4000-8000-000000000002", "Fireball", Set.of("core-rulebook"));
    private final Spell gated = spell("20000000-0000-4000-8000-000000000003", "Aysle Charm",
            Set.of("sourcebook-aysle"));

    private final Publication core = new Publication(UUID.fromString("30000000-0000-4000-8000-000000000004"),
            "core-rulebook", "Core Rulebook", 1, null, Set.of());
    private final Tag magic = new Tag(UUID.fromString("40000000-0000-4000-8000-000000000005"), "Magic", null, null,
            null);
    private final Deck freeDeck = new Deck(UUID.fromString("50000000-0000-4000-8000-000000000006"), "drama",
            "Drama Deck", DeckType.COSM, "core-earth", "Core Earth", 1, List.of(new DeckCard("01", "core-rulebook", 1)));
    private final Deck gatedDeck = new Deck(UUID.fromString("60000000-0000-4000-8000-000000000007"), "aysle-cosm",
            "Aysle Deck", DeckType.COSM, "aysle", "Aysle", 1, List.of(new DeckCard("11", "sourcebook-aysle", 11)));

    private static Spell spell(final String id, final String name, final Set<String> products) {
        return new Spell(UUID.fromString(id), name, null, products, null, null, null, null, null, null, "text", null);
    }

    private static <T extends ProductBoundEntry> RestrictedCatalogQuery<T> query(
            final EntityType area, final OwnedProducts owned, final List<T> entries) {
        return new RestrictedCatalogQueryService<>(area, new ListPersistence<>(entries), () -> owned, SILENT, POLICY,
                CatalogUsageObserver.NO_OP, () -> EditorialScope.Grants.NONE);
    }

    private Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> areas(final OwnedProducts owned) {
        Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> areas = new EnumMap<>(EntityType.class);
        Arrays.stream(EntityType.values()).forEach(type -> areas.put(type, query(type, owned, List.<Spell>of())));
        areas.put(EntityType.SPELL, query(EntityType.SPELL, owned, List.of(orphan, free, gated)));
        return areas;
    }

    private SitemapCatalogService service(final OwnedProducts owned) {
        DeckCatalogQuery decks = mock(DeckCatalogQuery.class);
        // A deck query bound to a signed-in caller: the service must still leave the gated deck out.
        when(decks.peekDecks()).thenReturn(List.of(freeDeck, gatedDeck));
        return new SitemapCatalogService(areas(owned), publicData(core), publicData(magic), decks, POLICY,
                new DeckAccessPolicy());
    }

    @SuppressWarnings("unchecked")
    private static <T> CatalogQuery<T> publicData(final T entry) {
        CatalogQuery<T> query = mock(CatalogQuery.class);
        when(query.peekAll()).thenReturn(List.of(entry));
        return query;
    }

    @Test
    void theSitemapListsTheHomeEveryCategoryAndTheEntriesOfAnAnonymousReader() {
        List<String> paths = service(OwnedProducts.anonymous()).publicPaths();

        assertThat(paths.getFirst()).isEqualTo("/");
        assertThat(paths).containsAll(Arrays.stream(CatalogArea.values()).map(CatalogArea::canonicalPath).toList())
                .contains("/spells/fireball-10000000", "/publications/core-rulebook", "/tags/magic", "/decks/drama")
                .doesNotContain("/spells/fireball", "/spells/aysle-charm", "/decks/aysle-cosm")
                .doesNotHaveDuplicates();
    }

    @Test
    void aQueryOfASignedInOwnerAddsNothing() {
        OwnedProducts owner = OwnedProducts.of(Set.of("sourcebook-aysle"));

        assertThat(service(owner).publicPaths()).isEqualTo(service(OwnedProducts.anonymous()).publicPaths());
        assertThat(query(EntityType.SPELL, owner, List.of(gated)).peekAll())
                .as("the owner's own query would read the gated spell").containsExactly(gated);
    }

    @Test
    void everyProductBoundAreaNeedsAQuery() {
        Map<EntityType, RestrictedCatalogQuery<? extends ProductBoundEntry>> incomplete =
                areas(OwnedProducts.anonymous());
        incomplete.remove(EntityType.FACTION);
        CatalogQuery<Publication> publications = publicData(core);
        CatalogQuery<Tag> tags = publicData(magic);
        DeckCatalogQuery decks = mock(DeckCatalogQuery.class);
        DeckAccessPolicy deckPolicy = new DeckAccessPolicy();

        assertThatThrownBy(() -> new SitemapCatalogService(incomplete, publications, tags, decks, POLICY, deckPolicy))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("FACTION");
    }

    private record ListPersistence<T extends ProductBoundEntry>(List<T> entries) implements CatalogPersistencePort<T> {
        @Override
        public List<T> findAll() {
            return entries;
        }

        @Override
        public Optional<T> findById(final UUID id) {
            return entries.stream().filter(entry -> entry.id().equals(id)).findFirst();
        }

        @Override
        public List<T> findByCosm(final String cosm) {
            return List.of();
        }
    }
}
