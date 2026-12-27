/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.cen.web;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The values of the shared pager (ADR-054). */
class PagingTest {
    @Test
    void aPageInTheMiddleHasAllLinksAndAWindowOfNumbers() {
        Paging paging = Paging.of(5, 9, number -> "?page=" + number);

        assertThat(paging.links().keySet()).containsExactly(3, 4, 5, 6, 7);
        assertThat(paging).extracting(Paging::firstUrl, Paging::previousUrl, Paging::nextUrl, Paging::lastUrl)
                .containsExactly("?page=1", "?page=4", "?page=6", "?page=9");
    }

    @Test
    void anEmptyListHasOnePageWithoutLinksToOtherPages() {
        Paging paging = Paging.of(1, 0, number -> "?page=" + number);

        assertThat(paging.pages()).isEqualTo(1);
        assertThat(paging.links()).containsOnlyKeys(1);
        assertThat(paging).extracting(Paging::firstUrl, Paging::previousUrl, Paging::nextUrl, Paging::lastUrl)
                .containsOnlyNulls();
    }
}
