/*
 * Copyright (c) 2026 Roland T. Lichti
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package de.paladinsinn.torg.core.content.paging;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The values of the shared pager: the window of page numbers and the links that a first or last page does not have. */
class PagerLinksTest {
    private static PagerLinks pager(final int current, final int pages) {
        return PagerLinks.of(current, pages, number -> "p" + number);
    }

    @Test
    void aPageInTheMiddleLinksItsNeighboursAndBothEnds() {
        PagerLinks middle = pager(5, 9);

        assertThat(middle).isEqualTo(new PagerLinks(5, 9, "p1", "p4", "p6", "p9",
                Map.of(3, "p3", 4, "p4", 5, "p5", 6, "p6", 7, "p7")));
        assertThat(middle.links().keySet()).containsExactly(3, 4, 5, 6, 7);
        assertThatThrownBy(() -> middle.links().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theFirstAndTheLastPageHaveNoLinksBeyondTheEnd() {
        assertThat(pager(1, 2)).isEqualTo(new PagerLinks(1, 2, null, null, "p2", "p2", Map.of(1, "p1", 2, "p2")));
        assertThat(pager(2, 2)).isEqualTo(new PagerLinks(2, 2, "p1", "p1", null, null, Map.of(1, "p1", 2, "p2")));
    }

    @Test
    void anEmptyListHasOnePage() {
        assertThat(pager(1, 0)).isEqualTo(new PagerLinks(1, 1, null, null, null, null, Map.of(1, "p1")));
    }
}
