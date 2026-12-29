/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.core.application.paging.PageSize;
import de.paladinsinn.torg.dcis.application.port.Page;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page-size selector in the paging of a list (ADR-054): the selector with the active size, the list state of the
 * form, the cut choice "all", and the links that carry the choice of an anonymous reader.
 */
class PagingSizesTest {
    private static final PageSizeChoice NOTHING = PageSizeChoice.NONE;

    private static PageSizeChoice chose(final String value, final boolean inUrl) {
        return new PageSizeChoice(new PageSize(value), inUrl);
    }

    @Test
    void aListOfMoreThanTenEntriesOffersTheSelector() {
        Paging paging = Paging.of(new Page<>(List.of(), 0, 25, 11), number -> "/x?page=" + number, NOTHING);

        assertThat(paging.offersSizes()).isTrue();
        assertThat(paging.pages()).isEqualTo(1);
        assertThat(paging.total()).isEqualTo(11);
    }

    @Test
    void aListOfTenEntriesOrFewerOffersNoChoice() {
        Paging paging = Paging.of(new Page<>(List.of(), 0, 25, 10), number -> "/x?page=" + number, NOTHING);

        assertThat(paging.offersSizes()).isFalse();
        assertThat(paging.sizes()).isNotNull();
    }

    @Test
    void theActiveSizeIsTheOneOfThePage() {
        assertThat(Paging.of(new Page<>(List.of(), 0, 50, 120), number -> "/x?page=" + number, chose("50", false))
                .sizes().size()).isEqualTo(new PageSize("50"));
        assertThat(Paging.of(new Page<>(List.of(), 0, 25, 120), number -> "/x?page=" + number, NOTHING)
                .sizes().size()).isEqualTo(PageSize.LIST);
        assertThat(Paging.of(new Page<>(List.of(), 0, 10, 120), number -> "/x?page=" + number, NOTHING)
                .sizes().size()).isEqualTo(PageSize.HISTORY);
    }

    @Test
    void aPageSizeOutsideTheSelectableValuesIsAFixedPageSize() {
        Paging paging = Paging.of(new Page<>(List.of(), 0, 12, 120), number -> "/x?page=" + number, NOTHING);

        assertThat(paging.sizes()).isNull();
        assertThat(paging.offersSizes()).isFalse();
    }

    @Test
    void theFormKeepsTheStateOfTheListAndLeavesOutPageAndSize() {
        Paging paging = Paging.of(new Page<>(List.of(), 1, 25, 120),
                number -> "/dcis/missions?q=Caf%C3%A9%20Noir&mine&view=tiles&size=10&page=" + number, NOTHING);

        assertThat(paging.sizeAction()).isEqualTo("/dcis/missions");
        // The selector leaves out a parameter without a value.
        assertThat(paging.sizes().state()).containsExactly(Map.entry("q", "Café Noir"), Map.entry("view", "tiles"));
    }

    @Test
    void aListWithoutQueryHasNoState() {
        Paging paging = Paging.of(new Page<>(List.of(), 0, 25, 120), number -> "/dcis/factions", NOTHING);

        assertThat(paging.sizeAction()).isEqualTo("/dcis/factions");
        assertThat(paging.sizes().state()).isEmpty();
    }

    @Test
    void theLinksCarryTheSizeOnlyIfTheRequestHadIt() {
        Paging carried = Paging.of(new Page<>(List.of(), 1, 50, 200), number -> "/x?q=a&page=" + number,
                chose("50", true));
        Paging kept = Paging.of(new Page<>(List.of(), 1, 50, 200), number -> "/x?q=a&page=" + number,
                chose("50", false));

        assertThat(carried.firstUrl()).isEqualTo("/x?q=a&page=1&size=50");
        assertThat(carried.previousUrl()).isEqualTo("/x?q=a&page=1&size=50");
        assertThat(carried.nextUrl()).isEqualTo("/x?q=a&page=3&size=50");
        assertThat(carried.lastUrl()).isEqualTo("/x?q=a&page=4&size=50");
        assertThat(carried.links()).containsEntry(2, "/x?q=a&page=2&size=50");
        assertThat(kept.nextUrl()).isEqualTo("/x?q=a&page=3");
        assertThat(carried.sizes().requested()).isTrue();
        assertThat(kept.sizes().requested()).isFalse();
        // The form of the selector never repeats the size: the select sends the new one.
        assertThat(carried.sizes().state()).containsExactly(Map.entry("q", "a"));
    }

    @Test
    void aLinkWithoutQueryGetsTheSizeAsFirstParameter() {
        assertThat(chose("25", true).carry("/x")).isEqualTo("/x?size=25");
        assertThat(chose("25", true).carry("/x?a=b")).isEqualTo("/x?a=b&size=25");
    }

    @Test
    void theChoiceAllIsCutOnlyIfTheListIsLonger() {
        Paging longer = Paging.of(new Page<>(List.of(), 0, PageSize.MAX_LIMIT, 501), number -> "/x?page=" + number,
                chose("all", false));
        Paging exact = Paging.of(new Page<>(List.of(), 0, PageSize.MAX_LIMIT, 500), number -> "/x?page=" + number,
                chose("all", false));

        assertThat(longer.sizes().isCut()).isTrue();
        assertThat(longer.sizes().size().isAll()).isTrue();
        assertThat(longer.pages()).isEqualTo(2);
        assertThat(exact.sizes().isCut()).isFalse();
    }

    @Test
    void theCountedFormSelectsLikeThePageForm() {
        Paging paging = Paging.of(2, 5, 90, 25, number -> "/h?page=" + number, chose("25", true));

        assertThat(paging.page()).isEqualTo(2);
        assertThat(paging.total()).isEqualTo(90);
        assertThat(paging.nextUrl()).isEqualTo("/h?page=3&size=25");
        assertThat(paging.sizes().size()).isEqualTo(PageSize.LIST);
    }

    @Test
    void theStateOfAUrlHasNoPageNorSize() {
        assertThat(Paging.state("/h?a=1&page=3&size=50&b")).containsExactly(Map.entry("a", "1"),
                new java.util.AbstractMap.SimpleEntry<>("b", null));
        assertThat(Paging.state("/h")).isEmpty();
    }

    @Test
    void theSizeOfTheChoiceFallsBackToTheDefault() {
        assertThat(NOTHING.size(PageSize.HISTORY)).isEqualTo(PageSize.HISTORY);
        assertThat(chose("100", false).size(PageSize.HISTORY)).isEqualTo(new PageSize("100"));
        assertThat(NOTHING.carry("/x")).isEqualTo("/x");
        assertThat(new PageSizeChoice(null, true).carry("/x")).isEqualTo("/x");
    }
}
