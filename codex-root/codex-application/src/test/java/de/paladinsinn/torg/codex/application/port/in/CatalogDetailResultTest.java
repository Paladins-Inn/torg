/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.application.port.in;

import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.LinkedEntryRef;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.PublicReferenceEntry;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.PublicationContentCount;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.ReferenceTeaser;
import de.paladinsinn.torg.codex.application.port.in.CatalogDetailResult.RequiredProductRef;
import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifies the invariants and defaults of the {@link CatalogDetailResult} variants. */
class CatalogDetailResultTest {

    private static final int COUNT = 3;
    private static final int CARDS = 4;

    @Test
    void linkedEntriesPointToTheTargetAreaDetailPage() {
        var ref = new LinkedEntryRef(UUID.randomUUID(), "Fireball", "fireball", CatalogArea.SPELL);

        assertThat(ref.detailPath()).isEqualTo(CatalogArea.SPELL.detailPath("fireball"));
    }

    @Test
    void contentCountsRequireAProductBoundAreaAndANonNegativeCount() {
        assertThatThrownBy(() -> new PublicationContentCount(null, 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("product-bound");
        assertThatThrownBy(() -> new PublicationContentCount(CatalogArea.PUBLICATION, 1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("product-bound");
        assertThatThrownBy(() -> new PublicationContentCount(CatalogArea.PERK, -1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("non-negative");
        assertThat(new PublicationContentCount(CatalogArea.PERK, 0).count()).isZero();
    }

    @Test
    void publicReferencesDefaultMissingCollectionsToEmpty() {
        var entry = new PublicReferenceEntry(CatalogArea.PUBLICATION, null, null, "core", Map.of(), null, null,
                null);

        assertThat(entry.contentCounts()).isEmpty();
        assertThat(entry.cosmLabels()).isEmpty();
        assertThat(entry.deckContributions()).isEmpty();
    }

    @Test
    void publicReferencesCopyGivenCollections() {
        var counts = new ArrayList<>(List.of(new PublicationContentCount(CatalogArea.PERK, COUNT)));
        var labels = new HashMap<>(Map.of("orrorsh", "Orrorsh"));
        var decks = new ArrayList<>(List.of(new PublicationDeckContribution("drama", "Drama", null, CARDS)));

        var entry = new PublicReferenceEntry(CatalogArea.PUBLICATION, null, null, "core", Map.of(), counts, labels,
                decks);
        counts.clear();
        labels.clear();
        decks.clear();

        assertThat(entry.contentCounts()).hasSize(1);
        assertThat(entry.cosmLabels()).containsEntry("orrorsh", "Orrorsh");
        assertThat(entry.deckContributions()).hasSize(1);
    }

    @Test
    void shorterPublicReferenceConstructorsKeepCountsAndDefaultTheRest() {
        var counts = List.of(new PublicationContentCount(CatalogArea.PERK, COUNT));

        var withCounts = new PublicReferenceEntry(CatalogArea.PUBLICATION, null, null, "core", Map.of(), counts);
        var bare = new PublicReferenceEntry(CatalogArea.PUBLICATION, null, null, "core", Map.of());

        assertThat(withCounts.contentCounts()).isEqualTo(counts);
        assertThat(withCounts.cosmLabels()).isEmpty();
        assertThat(withCounts.deckContributions()).isEmpty();
        assertThat(bare.contentCounts()).isEmpty();
    }

    @Test
    void referenceTeasersListTheirRequiredProducts() {
        UUID id = UUID.randomUUID();
        var teaser = new ReferenceTeaser(CatalogArea.COSM, id, "Orrorsh",
                List.of(new RequiredProductRef("sourcebook-orrorsh", Optional.empty())));

        assertThat(teaser.area()).isEqualTo(CatalogArea.COSM);
        assertThat(teaser.id()).isEqualTo(id);
        assertThat(teaser.requiredProducts()).extracting(RequiredProductRef::codexId)
                .containsExactly("sourcebook-orrorsh");
    }
}
