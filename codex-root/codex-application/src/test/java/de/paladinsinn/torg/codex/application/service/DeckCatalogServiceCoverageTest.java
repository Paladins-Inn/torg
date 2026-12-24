/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */


package de.paladinsinn.torg.codex.application.service;

import de.paladinsinn.torg.codex.application.port.in.DeckArchiveFormat;
import de.paladinsinn.torg.codex.application.port.in.DeckDownloadResult;
import de.paladinsinn.torg.codex.application.port.out.CatalogUsageObserver;
import de.paladinsinn.torg.codex.application.port.out.GatedAssetPort;
import de.paladinsinn.torg.codex.application.port.out.DeckPersistencePort;
import de.paladinsinn.torg.codex.domain.access.OwnedProducts;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.domain.catalog.DetailAccessOutcome;
import de.paladinsinn.torg.codex.domain.deck.Deck;
import de.paladinsinn.torg.codex.domain.deck.DeckAccess;
import de.paladinsinn.torg.codex.domain.deck.DeckAccessPolicy;
import de.paladinsinn.torg.codex.domain.deck.DeckCard;
import de.paladinsinn.torg.codex.domain.deck.DeckType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static de.paladinsinn.torg.codex.application.service.ServiceCoverageFixtures.id;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Teaser and absent decks in detail and download lookups, unusable identifiers and JPEG archive naming.
 */
class DeckCatalogServiceCoverageTest {

    private final Deck gated = new Deck(id("deck:aysle"), "aysle-cosm", "Aysle", DeckType.COSM, "aysle", "Aysle", 1,
            List.of(new DeckCard("01", "deck-core", 1), new DeckCard("02", "deck-aysle", 2)));
    private final Deck empty = new Deck(id("deck:empty"), "empty", "Empty", DeckType.COSM, "aysle", "Aysle", 2,
            List.of());

    private final DeckPersistencePort persistence = mock(DeckPersistencePort.class);
    private final GatedAssetPort assets = mock(GatedAssetPort.class);
    private final CatalogUsageObserver usage = mock(CatalogUsageObserver.class);

    private DeckCatalogService service(final String... owned) {
        when(persistence.findBySlug("aysle-cosm")).thenReturn(Optional.of(gated));
        when(persistence.findBySlug("empty")).thenReturn(Optional.of(empty));
        when(assets.exists(anyString())).thenReturn(true);
        return new DeckCatalogService(persistence, assets, () -> OwnedProducts.of(Set.of(owned)),
                new DeckAccessPolicy(), usage);
    }

    @Test
    void anUnownedDeckIsATeaserRecordedAsSuch() {
        DeckAccess access = service().findByIdentifier("aysle-cosm");

        assertThat(access).isInstanceOfSatisfying(DeckAccess.Teaser.class,
                teaser -> assertThat(teaser.requiredProducts()).containsExactly("deck-aysle", "deck-core"));
        verify(usage).detailAccessed(CatalogArea.DECK, "aysle-cosm", DetailAccessOutcome.TEASER);
    }

    @Test
    void aDeckWithoutSourcePublicationsIsAbsentForDetailsAndDownloads() {
        DeckCatalogService service = service("deck-core");

        assertThat(service.findByIdentifier("empty")).isInstanceOf(DeckAccess.Absent.class);
        verify(usage).detailNotFound(CatalogArea.DECK);
        assertThat(service.prepare("empty", DeckArchiveFormat.CARDS_WEBP)).isInstanceOf(DeckDownloadResult.Absent.class);
    }

    @Test
    void anIdentifierWithoutSlugCharactersNeverReachesPersistence() {
        DeckCatalogService service = service("deck-core");

        assertThat(service.prepare("!!!", DeckArchiveFormat.CARDS_WEBP)).isInstanceOf(DeckDownloadResult.Absent.class);
        verify(persistence, never()).findBySlug("");
    }

    @Test
    void aJpegArchiveIsNamedAfterItsFormatAndHoldsOnlyOwnedCards() {
        DeckDownloadResult result = service("deck-core").prepare("aysle-cosm", DeckArchiveFormat.CARDS_JPG);

        assertThat(result).isInstanceOfSatisfying(DeckDownloadResult.Ready.class, ready -> {
            assertThat(ready.plan().downloadFileName()).isEqualTo("torg-codex-aysle-cosm-jpg.zip");
            assertThat(ready.plan().entries()).extracting(entry -> entry.entryName())
                    .containsExactly("aysle-cosm/01.jpg", "aysle-cosm/back-deck-core.jpg");
        });
    }
}
