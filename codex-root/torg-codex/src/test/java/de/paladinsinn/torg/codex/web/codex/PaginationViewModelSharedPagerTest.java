/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.codex.web.codex;

import de.paladinsinn.torg.codex.web.codex.model.PaginationViewModel;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pagination bar hands its page numbers, state, and page sizes to the shared pager in JDK types (ADR-054).
 */
class PaginationViewModelSharedPagerTest {
    private final PaginationViewModel bar = new PaginationViewModel(101, 200, 300, 2, 3, "/p?page=1", "/p?page=1",
            "/p?page=3", "/p?page=3",
            List.of(new PaginationViewModel.PageLink(1, "/p?page=1", false),
                    new PaginationViewModel.PageLink(2, "/p?page=2", true),
                    new PaginationViewModel.PageLink(3, "/p?page=3", false)),
            "/p", List.of(new PaginationViewModel.QueryParam("q", "Perk")),
            List.of(new PaginationViewModel.SizeOption("100", "100", true),
                    new PaginationViewModel.SizeOption("all", "All", false)));

    @Test
    void thePageNumbersStateAndSizesKeepTheirOrder() {
        assertThat(bar.links()).containsExactly(Map.entry(1, "/p?page=1"), Map.entry(2, "/p?page=2"),
                Map.entry(3, "/p?page=3"));
        assertThat(bar.stateEntries()).containsExactly(Map.entry("q", "Perk"));
        assertThat(bar.sizes()).containsExactly(Map.entry("100", "100"), Map.entry("all", "All"));
        assertThat(bar.selectedSize()).isEqualTo("100");
    }

    @Test
    void withoutAMarkedSizeNoSizeIsSelected() {
        PaginationViewModel none = new PaginationViewModel(1, 1, 1, 1, 1, null, null, null, null, List.of(), "/p",
                List.of(), List.of(new PaginationViewModel.SizeOption("50", "50", false)));

        assertThat(none.selectedSize()).isNull();
        assertThat(none.links()).isEmpty();
    }
}
