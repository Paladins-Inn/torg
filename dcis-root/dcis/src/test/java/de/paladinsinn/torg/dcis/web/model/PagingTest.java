/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.dcis.web.model;

import de.paladinsinn.torg.dcis.application.port.Page;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The paging of a list built from a found page.
 */
class PagingTest {
    @Test
    void aMiddlePageLinksBothNeighbours() {
        Paging paging = Paging.of(new Page<>(List.of(), 1, 10, 25), number -> "/x?page=" + number);

        assertThat(paging).isEqualTo(new Paging(2, 3, 25, "/x?page=1", "/x?page=1", "/x?page=3", "/x?page=3",
                Map.of(1, "/x?page=1", 2, "/x?page=2", 3, "/x?page=3")));
    }

    @Test
    void aLongListShowsAWindowOfPageNumbersAroundTheCurrentPage() {
        Paging paging = Paging.of(5, 9, 90, number -> "p" + number);

        assertThat(paging.links().keySet()).containsExactly(3, 4, 5, 6, 7);
        assertThat(paging.firstUrl()).isEqualTo("p1");
        assertThat(paging.previousUrl()).isEqualTo("p4");
        assertThat(paging.nextUrl()).isEqualTo("p6");
        assertThat(paging.lastUrl()).isEqualTo("p9");
        assertThat(Paging.of(1, 9, 90, number -> "p" + number).links().keySet()).containsExactly(1, 2, 3);
        assertThat(Paging.of(9, 9, 90, number -> "p" + number).links().keySet()).containsExactly(7, 8, 9);
    }

    @Test
    void aMissingPageCountCountsAsOnePage() {
        Paging paging = Paging.of(1, 0, 0, number -> "p" + number);

        assertThat(paging.pages()).isEqualTo(1);
        assertThat(paging.links()).containsExactly(Map.entry(1, "p1"));
    }

    @Test
    void anEmptyListHasOnePageAndNoLinks() {
        Paging paging = Paging.of(new Page<>(List.of(), 0, 10, 0), number -> "/x?page=" + number);

        assertThat(paging).isEqualTo(new Paging(1, 1, 0, null, null, null, null, Map.of(1, "/x?page=1")));
    }
}
