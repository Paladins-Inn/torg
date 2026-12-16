/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex.model;

import de.paladinsinn.torg.codex.application.port.in.CatalogBrowseResult.FacetOption;
import de.paladinsinn.torg.codex.domain.catalog.GroupingDimension;
import de.paladinsinn.torg.codex.web.codex.model.FilterPanelViewModel.GroupingFacetGroup;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the count of active facet values and the facet presence of the catalog filter panel.
 */
class FilterPanelViewModelTest {

    private static final FacetOption SELECTED = new FacetOption("a", "A", true);
    private static final FacetOption UNSELECTED = new FacetOption("b", "B", false);
    private static final GroupingFacetGroup CLEARANCE = new GroupingFacetGroup(GroupingDimension.CLEARANCE,
            "clearance", "Clearance", List.of(SELECTED, UNSELECTED));

    @Test
    void derivesTheCountFromSelectedCosmGroupingAndTagOptions() {
        FilterPanelViewModel panel = new FilterPanelViewModel("/perks", "search text", List.of(SELECTED, UNSELECTED),
                List.of(CLEARANCE), "name", "asc", true, "publication", "/perks", List.of(SELECTED, SELECTED));

        assertThat(panel.activeFacetCount()).isEqualTo(4);
        assertThat(panel.hasFacets()).isTrue();
    }

    @Test
    void shortConstructorDerivesTheCountWithoutTags() {
        FilterPanelViewModel panel = new FilterPanelViewModel("/perks", "", List.of(UNSELECTED),
                List.of(CLEARANCE), "name", "asc", false);

        assertThat(panel.activeFacetCount()).isEqualTo(1);
        assertThat(panel.tags()).isEmpty();
    }

    @Test
    void countIgnoresMissingOptionLists() {
        GroupingFacetGroup withoutOptions = new GroupingFacetGroup(GroupingDimension.RACE, "race", "Race", null);

        assertThat(FilterPanelViewModel.countSelected(null, null, null)).isZero();
        assertThat(FilterPanelViewModel.countSelected(List.of(), List.of(withoutOptions), List.of())).isZero();
    }

    @Test
    void panelWithoutOptionsHasNoFacets() {
        assertThat(new FilterPanelViewModel("/articles", "", null, null, "name", "asc", false).hasFacets())
                .isFalse();
        assertThat(new FilterPanelViewModel("/articles", "", List.of(), List.of(), "name", "asc", false)
                .hasFacets()).isFalse();
    }

    @Test
    void eachKindOfOptionMakesFacetsAvailable() {
        assertThat(new FilterPanelViewModel("/perks", "", List.of(UNSELECTED), List.of(), "name", "asc", false)
                .hasFacets()).isTrue();
        assertThat(new FilterPanelViewModel("/perks", "", List.of(), List.of(CLEARANCE), "name", "asc", false)
                .hasFacets()).isTrue();
        assertThat(new FilterPanelViewModel("/perks", "", List.of(), List.of(), "name", "asc", false, null, null,
                List.of(UNSELECTED)).hasFacets()).isTrue();
    }

    @Test
    void canonicalConstructorKeepsTheGivenCount() {
        FilterPanelViewModel panel = new FilterPanelViewModel("/perks", "", List.of(), List.of(), "name", "asc",
                false, null, null, null, 7);

        assertThat(panel.activeFacetCount()).isEqualTo(7);
        assertThat(panel.tags()).isEmpty();
    }
}
