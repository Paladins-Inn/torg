/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */
package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.domain.catalog.CatalogArea;
import de.paladinsinn.torg.codex.web.codex.model.DetailViewModel.DetailHeader;
import de.paladinsinn.torg.codex.web.notification.SyncIndicator;
import de.paladinsinn.torg.codex.web.notification.ToastRegionViewModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Defaults of the reader view models: missing values become empty values.
 */
class ReaderViewModelDefaultsTest {

    private static final NavContextViewModel NAV = NavContextViewModel.create(CatalogArea.SPELL, true);

    @Test
    void sanitizedHtmlTreatsAMissingFragmentAsEmpty() {
        SanitizedHtml missing = new SanitizedHtml(null);

        assertThat(missing.html()).isEmpty();
        assertThat(missing.isEmpty()).isTrue();
        assertThat(new SanitizedHtml("<p>x</p>").isEmpty()).isFalse();
    }

    @Test
    void navigationReplacesAMissingToastRegionWithAnEmptyOne() {
        ToastRegionViewModel region = new ToastRegionViewModel(List.of(), "/stream", "/ack", SyncIndicator.NONE);

        assertThat(NAV.withToastRegion(region).toastRegion()).isEqualTo(region);
        assertThat(NAV.withToastRegion(region).withToastRegion(null).toastRegion())
                .isEqualTo(ToastRegionViewModel.empty());
    }

    @Test
    void detailPageNormalisesMissingTagsGalleriesAndDeckGroupsToEmptyLists() {
        DetailViewModel detail = new DetailViewModel(NAV, CatalogArea.SPELL,
                new DetailHeader("Fireball", "/spells/fireball", null, null, List.of()),
                List.of(), List.of(), Map.of(), List.of(), List.of(), null, List.of(), List.of(), null);

        assertThat(detail.tags()).isEmpty();
        assertThat(detail.withGallerySections(null).gallerySections()).isEmpty();
        assertThat(detail.withDeckGroups(null).deckGroups()).isEmpty();
        assertThat(detail.withTags(null).tags()).isEmpty();
    }

    @Test
    void tableNormalisesMissingPublicationTilesToAnEmptyList() {
        TableViewModel table = new TableViewModel(NAV, CatalogArea.PUBLICATION, null, List.of(), List.of(), 0, 0,
                null, null);

        assertThat(table.publicationCards()).isEmpty();
        assertThat(table.publicationFilter()).isNull();
    }

    @Test
    void cosmBadgeFallsBackToTheDisplayNameOfTheSlugForMissingOrBlankLabels() {
        CosmBadgeViewModel explicit = CosmBadgeViewModel.of("Living-Land", "The Living Land");
        CosmBadgeViewModel missing = CosmBadgeViewModel.of("living-land", null);
        CosmBadgeViewModel blank = CosmBadgeViewModel.of("living-land", "  ");
        CosmBadgeViewModel unthemed = CosmBadgeViewModel.of("marketplace", null);

        assertThat(explicit.label()).isEqualTo("The Living Land");
        assertThat(explicit.slug()).isEqualTo("living-land");
        assertThat(missing.label()).isEqualTo("Living Land");
        assertThat(blank.label()).isEqualTo("Living Land");
        assertThat(missing.cssClass()).isEqualTo("badge badge-cosm badge-cosm-living-land");
        assertThat(unthemed.cssClass()).isEqualTo("badge badge-cosm badge-cosm-unknown");
    }
}
