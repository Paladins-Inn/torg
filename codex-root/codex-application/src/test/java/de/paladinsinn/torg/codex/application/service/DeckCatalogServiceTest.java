/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadResult;
import de.paladinsinn.torg.codex.application.port.in.PublicationDeckContribution;
import de.paladinsinn.torg.codex.application.port.out.CallerProductsPort;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.DeckAssetPort;
import de.paladinsinn.torg.codex.application.port.out.DeckPersistencePort;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class DeckCatalogServiceTest {

    private final UUID deckId = UUID.fromString("12345678-1234-1234-1234-1234567890ab");

    private Deck threePublicationDeck() {
        return new Deck(deckId, "aysle-cosm", "Aysle - Cosm Deck", DeckType.COSM, "aysle", "Aysle", 20, List.of(
                new DeckCard("01", "deck-core", 1),
                new DeckCard("02", "deck-core", 2),
                new DeckCard("11", "deck-aysle", 11),
                new DeckCard("IE-AY01", "infiniverse-jay-rutley-booster-aysle", 21)));
    }

    private DeckPersistencePort persistenceOf(final Deck... decks) {
        return new DeckPersistencePort() {
            @Override
            public List<Deck> findAll() {
                return List.of(decks);
            }

            @Override
            public Optional<Deck> findById(final UUID id) {
                return List.of(decks).stream().filter(d -> d.id().equals(id)).findFirst();
            }

            @Override
            public Optional<Deck> findBySlug(final String slug) {
                return List.of(decks).stream().filter(d -> d.slug().equals(slug)).findFirst();
            }
        };
    }

    private static final DeckAssetPort EXISTING_ASSETS = new DeckAssetPort() {
        @Override
        public boolean exists(final String classpathPath) {
            return true;
        }

        @Override
        public Optional<byte[]> read(final String classpathPath) {
            return Optional.of(new byte[]{1});
        }
    };

    private CallerProductsPort owning(final String... products) {
        OwnedProducts owned = OwnedProducts.of(Set.of(products));
        return () -> owned;
    }

    @Test
    void listDecksReturnsOnlyGrantedDecksFilteredToOwnedCards() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("deck-core"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        List<Deck> decks = service.listDecks();
        assertThat(decks).hasSize(1);
        assertThat(decks.getFirst().cards()).extracting(DeckCard::code).containsExactly("01", "02");
    }

    @Test
    void listDecksOmitsADeckTheCallerOwnsNoneOf() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("sourcebook-tharkold"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        assertThat(service.listDecks()).isEmpty();
    }

    @Test
    void listDecksRecordsCategoryUsageExactlyOncePerCallButPeekDecksDoesNot() {
        AtomicInteger categoryAccesses = new AtomicInteger();
        CatalogUsageObserver observer = countingObserver(categoryAccesses);
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("deck-core"),
                new DeckAccessPolicy(), observer);

        service.listDecks();
        assertThat(categoryAccesses.get()).isEqualTo(1);

        service.peekDecks();
        assertThat(categoryAccesses.get()).isEqualTo(1);
    }

    @Test
    void findByIdentifierResolvesByUuidAndBySlugIdentically() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("deck-core"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        assertThat(service.findByIdentifier(deckId.toString())).isInstanceOf(DeckAccess.Granted.class);
        assertThat(service.findByIdentifier("aysle-cosm")).isInstanceOf(DeckAccess.Granted.class);
    }

    @Test
    void findByIdentifierReturnsAbsentForAnUnknownSlug() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("deck-core"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        assertThat(service.findByIdentifier("no-such-deck")).isInstanceOf(DeckAccess.Absent.class);
    }

    @Test
    void contributionsOfCountsOnlyThatPublicationsCards() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning(),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        List<PublicationDeckContribution> contributions = service.contributionsOf("deck-core");
        assertThat(contributions).hasSize(1);
        assertThat(contributions.getFirst().cardCount()).isEqualTo(2);
        assertThat(contributions.getFirst().type()).isEqualTo(DeckType.COSM);

        assertThat(service.contributionsOf("sourcebook-tharkold")).isEmpty();
    }

    @Test
    void prepareReturnsAbsentForAnUnknownDeck() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(), EXISTING_ASSETS, owning("deck-core"), new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        assertThat(service.prepare("no-such-deck", DeckArchiveFormat.CARDS_WEBP))
                .isInstanceOf(DeckDownloadResult.Absent.class);
    }

    @Test
    void prepareDeniesADeckTheCallerOwnsNoneOf() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("sourcebook-tharkold"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        DeckDownloadResult result = service.prepare("aysle-cosm", DeckArchiveFormat.CARDS_WEBP);
        assertThat(result).isInstanceOfSatisfying(DeckDownloadResult.Denied.class,
                denied -> assertThat(denied.requiredProducts())
                        .containsExactly("deck-aysle", "deck-core", "infiniverse-jay-rutley-booster-aysle"));
    }

    @Test
    void prepareBuildsAPlanWithOnlyOwnedCardsAndOneBackPerOwnedPublication() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("deck-core", "deck-aysle"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        DeckDownloadResult result = service.prepare("aysle-cosm", DeckArchiveFormat.CARDS_WEBP);
        assertThat(result).isInstanceOfSatisfying(DeckDownloadResult.Ready.class, ready -> {
            var plan = ready.plan();
            assertThat(plan.downloadFileName()).isEqualTo("torg-codex-aysle-cosm-webp.zip");
            assertThat(plan.manifestEntryName()).isEqualTo("README.txt");
            assertThat(plan.entries()).extracting(e -> e.entryName())
                    .containsExactly("aysle-cosm/01.webp", "aysle-cosm/02.webp", "aysle-cosm/11.webp",
                            "aysle-cosm/back-deck-core.webp", "aysle-cosm/back-deck-aysle.webp");
        });
    }

    @Test
    void prepareBuildsAnSdfPlanWithImagesPrefixAndASingleBackEntry() {
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), EXISTING_ASSETS, owning("deck-core"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        DeckDownloadResult result = service.prepare("aysle-cosm", DeckArchiveFormat.FOUNDRY_SDF);
        assertThat(result).isInstanceOfSatisfying(DeckDownloadResult.Ready.class, ready -> {
            var plan = ready.plan();
            assertThat(plan.manifestEntryName()).isEqualTo("deck.yaml");
            assertThat(plan.entries()).extracting(e -> e.entryName())
                    .containsExactly("images/01.webp", "images/02.webp", "images/back.webp");
        });
    }

    @Test
    void deckUsageObserverIsInvokedOnlyOnceForAReadyResultAndNeverForDeniedOrAbsent() {
        AtomicInteger downloadsServed = new AtomicInteger();
        de.paladinsinn.torg.codex.application.port.out.DeckUsageObserver deckUsageObserver =
                (deckSlug, format) -> downloadsServed.incrementAndGet();

        DeckCatalogService owner = new DeckCatalogService(persistenceOf(threePublicationDeck()), EXISTING_ASSETS,
                owning("deck-core"), new DeckAccessPolicy(), CatalogUsageObserver.NO_OP, deckUsageObserver);
        owner.prepare("aysle-cosm", DeckArchiveFormat.CARDS_WEBP);
        assertThat(downloadsServed.get()).isEqualTo(1);

        DeckCatalogService stranger = new DeckCatalogService(persistenceOf(threePublicationDeck()), EXISTING_ASSETS,
                owning("sourcebook-tharkold"), new DeckAccessPolicy(), CatalogUsageObserver.NO_OP, deckUsageObserver);
        stranger.prepare("aysle-cosm", DeckArchiveFormat.CARDS_WEBP);
        assertThat(downloadsServed.get()).isEqualTo(1);

        DeckCatalogService emptyCatalog = new DeckCatalogService(persistenceOf(), EXISTING_ASSETS,
                owning("deck-core"), new DeckAccessPolicy(), CatalogUsageObserver.NO_OP, deckUsageObserver);
        emptyCatalog.prepare("no-such-deck", DeckArchiveFormat.CARDS_WEBP);
        assertThat(downloadsServed.get()).isEqualTo(1);
    }

    @Test
    void prepareFailsWhenAPlannedAssetIsMissing() {
        DeckAssetPort missing = new DeckAssetPort() {
            @Override
            public boolean exists(final String classpathPath) {
                return false;
            }

            @Override
            public Optional<byte[]> read(final String classpathPath) {
                return Optional.empty();
            }
        };
        DeckCatalogService service = new DeckCatalogService(
                persistenceOf(threePublicationDeck()), missing, owning("deck-core"),
                new DeckAccessPolicy(), CatalogUsageObserver.NO_OP);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> service.prepare("aysle-cosm", DeckArchiveFormat.CARDS_WEBP))
                .isInstanceOf(IllegalStateException.class);
    }

    private CatalogUsageObserver countingObserver(final AtomicInteger categoryAccesses) {
        return new CatalogUsageObserver() {
            @Override
            public void categoryAccessed(final CatalogArea area) {
                categoryAccesses.incrementAndGet();
            }

            @Override
            public void cosmAccessed(final String cosmSlug) {
            }

            @Override
            public void groupingAccessed(
                    final de.paladinsinn.torg.codex.domain.catalog.GroupingDimension dimension, final String groupKey) {
            }

            @Override
            public void detailAccessed(
                    final CatalogArea area, final String entrySlug,
                    final de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome outcome) {
            }

            @Override
            public void detailNotFound(final CatalogArea area) {
            }
        };
    }
}
